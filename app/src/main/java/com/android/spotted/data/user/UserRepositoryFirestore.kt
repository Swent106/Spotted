// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.user

import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.data.sync.writeAndWaitBriefly
import com.android.spotted.model.Location
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejectionReporter
import com.android.spotted.model.user.UserProfile
import com.android.spotted.model.user.UserRepository
import com.android.spotted.model.user.shortNameOf
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

class UserRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
) : UserRepository {
  private val users = firestore.collection(USERS_COLLECTION)
  private val publicProfiles = firestore.collection(PUBLIC_PROFILES_COLLECTION)

  override suspend fun getUser(uid: String): Result<UserProfile> = firestoreResult {
    withContext(Dispatchers.IO) { Tasks.await(users.document(uid).get()).toUserProfile(uid) }
  }

  override fun observeUser(uid: String): Flow<Result<UserProfile>> = callbackFlow {
    // Firestore calls the listener with the current profile, then after every change
    val registration =
        users.document(uid).addSnapshotListener(Dispatchers.Default.asExecutor()) { snapshot, error
          ->
          if (error != null) {
            trySend(Result.failure(error))
            close()
          } else if (snapshot != null) {
            trySend(runCatching { snapshot.toUserProfile(uid) })
          }
        }
    // Runs when the collector is cancelled, so the listener does not leak
    awaitClose { registration.remove() }
  }
      .conflate()

  private fun DocumentSnapshot.toUserProfile(uid: String): UserProfile {
    if (!exists()) {
      throw NoSuchElementException("User with uid $uid was not found")
    }
    val document =
        toObject(UserProfileDocument::class.java)
            ?: throw IllegalStateException("User document $uid could not be decoded")
    if (document.uid != id) {
      throw IllegalStateException("User document $id has a mismatched uid")
    }
    return document.toUserProfile()
  }

  override suspend fun getShortName(uid: String): Result<String?> = firestoreResult {
    withContext(Dispatchers.IO) {
      // A document that doesn't exist has no fields: null
      Tasks.await(publicProfiles.document(uid).get()).getString(SHORT_NAME_FIELD)
    }
  }

  /**
   * Saves the profile: an edit sends only the fields that differ from [loaded], or every field
   * without it. The short name others see is saved in the same batch, so both are saved or refused
   * together; an edit sends it only when it sends the name, or when the account has none yet (see
   * [nameMissingInPublic]), so a stale phone never brings back an old one. `createdAt` is never
   * changed: the vote rules read it to require an account at least 7 days old, and the Firestore
   * rules require it and never let it change.
   * - A profile that already exists (on the server, or in this phone's cache when offline) is an
   *   edit, which may be made offline: it is merged without `createdAt` (so the stored one is kept;
   *   an old profile without one gets the server time) and returns at once (see [startWrite]); a
   *   refusal goes to [rejections].
   * - Otherwise it is the first save, at sign-up, which is online: the server is read once, so
   *   `createdAt` is kept if the profile exists there (saved from another phone) or set to the
   *   server time. Then it waits for the server's answer (see [writeAndWaitBriefly]), so a refused
   *   profile fails here and the form says so, instead of entering the app without a profile.
   *
   * Merged, so fields that aren't part of [UserProfile] (`notificationPrefs`, saved by
   * NotificationPreferencesRepositoryFirestore) are kept. Merge never deletes keys: removing a
   * field from [UserProfile] needs a migration, or the rules' `hasOnly` will refuse later saves.
   */
  override suspend fun saveUser(user: UserProfile, loaded: UserProfile?): Result<Unit> =
      firestoreResult {
        require(loaded == null || loaded.uid == user.uid) {
          "Both versions must be of the same user"
        }
        val profile = users.document(user.uid)
        val document = UserProfileDocument.from(user)
        val stored = storedOrNull(profile)
        val write =
            if (stored != null) {
              // Only what this edit changed (#689), so another phone's edit to other fields is kept
              val changed =
                  if (loaded == null) EDITABLE_FIELDS
                  else {
                    val before = UserProfileDocument.from(loaded)
                    EDITABLE.filter { it.get(before) != it.get(document) }.map { it.name }
                  }
              // Profiles saved before createdAt existed get it now: the null createdAt becomes the
              // server time (@ServerTimestamp), the only value the rules accept for them
              val fields =
                  if (stored.contains(CREATED_AT_FIELD)) changed else changed + CREATED_AT_FIELD
              val publicName = if (NAME_FIELD in fields) user.name else nameMissingInPublic(stored)
              // Nothing to send
              if (fields.isEmpty() && publicName == null) return@firestoreResult
              startWrite(rejections, profile, WriteKind.PROFILE) {
                firestore
                    .batch()
                    .apply {
                      if (fields.isNotEmpty()) set(it, document, SetOptions.mergeFields(fields))
                      if (publicName != null) savePublicProfile(user.uid, publicName)
                    }
                    .commit()
              }
            } else {
              document.createdAt =
                  withContext(Dispatchers.IO) {
                    Tasks.await(profile.get()).getTimestamp(CREATED_AT_FIELD)
                  }
              // On IO, so the time limit is real time whatever the caller's dispatcher
              withContext(Dispatchers.IO) {
                writeAndWaitBriefly(rejections, profile, WriteKind.PROFILE) {
                  firestore
                      .batch()
                      .set(it, document, SetOptions.merge())
                      .savePublicProfile(user.uid, user.name)
                      .commit()
                }
              }
            }
        write.getOrThrow()
      }

  /**
   * Adds the public profile of user [uid], called [name], to this batch: their short name, or no
   * document without one.
   */
  private fun WriteBatch.savePublicProfile(uid: String, name: String): WriteBatch {
    val publicProfile = publicProfiles.document(uid)
    val shortName = shortNameOf(name) ?: return delete(publicProfile)
    return set(publicProfile, mapOf(SHORT_NAME_FIELD to shortName))
  }

  /**
   * The name to publish for an account saved before short names existed (#678): the one in
   * [stored], as this phone's copy may be older. Null when the account has a short name already, or
   * can't have one. Also null when the server can't tell, e.g. offline: the next save online
   * publishes it.
   */
  private suspend fun nameMissingInPublic(stored: DocumentSnapshot): String? {
    if (stored.metadata.isFromCache) return null
    val name = stored.getString(NAME_FIELD)?.takeIf { shortNameOf(it) != null } ?: return null
    return withContext(Dispatchers.IO) {
      try {
        val public = Tasks.await(publicProfiles.document(stored.id).get(Source.SERVER))
        name.takeUnless { public.exists() }
      } catch (unknown: ExecutionException) {
        null
      }
    }
  }

  /**
   * [profile] as the server holds it when online, else as the phone's cache holds it, or null.
   * Reading the server when we can keeps an outdated cache from sending createdAt to a profile that
   * already has one, which the rules refuse along with the whole edit. Offline the cache is all we
   * have: an old profile edited offline on two phones can still see the second edit refused, until
   * every profile has a createdAt.
   */
  private suspend fun storedOrNull(profile: DocumentReference): DocumentSnapshot? =
      withContext(Dispatchers.IO) {
        try {
          Tasks.await(profile.get()).takeIf { it.exists() }
        } catch (notStored: ExecutionException) {
          null
        }
      }

  override suspend fun deleteUser(uid: String): Result<Unit> = firestoreResult {
    withContext(Dispatchers.IO) {
      Tasks.await(
          firestore
              .batch()
              .delete(users.document(uid))
              .delete(publicProfiles.document(uid))
              .commit()
      )
      Unit
    }
  }

  private suspend fun <T> firestoreResult(action: suspend () -> T): Result<T> =
      try {
        Result.success(action())
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  // users/{uid} also holds fields other repositories own (notificationPrefs): skip them on read
  @IgnoreExtraProperties
  private class UserProfileDocument {
    var uid: String = ""
    var name: String = ""
    var phone: String = ""
    var email: String = ""
    var homeArea: String = ""
    // Null in profiles saved before the home pin was stored
    var homeLatitude: Double? = null
    var homeLongitude: Double? = null
    var alertRadiusKm: Int = UserProfile.DEFAULT_ALERT_RADIUS_KM
    // Empty in profiles saved before the username was asked for
    var username: String = ""
    // When the account was created; null is written as the server time
    @ServerTimestamp var createdAt: Timestamp? = null

    fun toUserProfile() =
        UserProfile(
            uid = uid,
            name = name,
            phone = phone,
            email = email,
            homeArea = homeArea,
            homeLocation =
                homeLatitude?.let { latitude -> homeLongitude?.let { Location(latitude, it) } },
            alertRadiusKm = alertRadiusKm,
            username = username,
        )

    companion object {
      fun from(user: UserProfile) =
          UserProfileDocument().apply {
            uid = user.uid
            name = user.name
            phone = user.phone
            email = user.email
            homeArea = user.homeArea
            homeLatitude = user.homeLocation?.latitude
            homeLongitude = user.homeLocation?.longitude
            alertRadiusKm = user.alertRadiusKm
            username = user.username
          }
    }
  }

  private companion object {
    const val USERS_COLLECTION = "users"
    const val PUBLIC_PROFILES_COLLECTION = "publicProfiles"
    const val SHORT_NAME_FIELD = "shortName"
    const val NAME_FIELD = "name"
    const val CREATED_AT_FIELD = "createdAt"

    /**
     * Every field of the profile document but `createdAt`, read from [UserProfileDocument] itself
     * so a field added there is also saved by an edit.
     */
    val EDITABLE: List<Field> =
        UserProfileDocument::class
            .java
            .declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) || it.name == CREATED_AT_FIELD }
            .onEach { it.isAccessible = true }

    val EDITABLE_FIELDS: List<String> = EDITABLE.map { it.name }
  }
}
