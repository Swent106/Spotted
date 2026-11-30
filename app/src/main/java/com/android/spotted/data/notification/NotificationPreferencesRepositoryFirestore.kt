// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.notification

import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import com.android.spotted.model.notification.QuietHours
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * Keeps the preferences in the `notificationPrefs` map of `users/{uid}`, with plain types: one
 * boolean per type and the quiet hours as minutes since midnight. A missing map, or a missing key
 * in it, means on; missing quiet hours mean none.
 */
class NotificationPreferencesRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : NotificationPreferencesRepository {
  private val users = firestore.collection(USERS_COLLECTION)

  override suspend fun getPreferences(uid: String): Result<NotificationPreferences> =
      firestoreResult {
        withContext(Dispatchers.IO) { Tasks.await(users.document(uid).get()).toPreferences(uid) }
      }

  override fun observePreferences(uid: String): Flow<Result<NotificationPreferences>> =
      callbackFlow {
        // Firestore calls the listener with the current profile, then after every change
        val registration =
            users.document(uid).addSnapshotListener(Dispatchers.Default.asExecutor()) {
                snapshot,
                error ->
              if (error != null) {
                trySend(Result.failure(error))
                close()
              } else if (snapshot != null) {
                trySend(runCatching { snapshot.toPreferences(uid) })
              }
            }
        // Runs when the collector is cancelled, so the listener does not leak
        awaitClose { registration.remove() }
      }
      .conflate()

  /** Replaces only the `notificationPrefs` map: `update` fails if the profile doesn't exist. */
  override suspend fun savePreferences(
      uid: String,
      preferences: NotificationPreferences,
  ): Result<Unit> = firestoreResult {
    withContext(Dispatchers.IO) {
      Tasks.await(users.document(uid).update(PREFERENCES_FIELD, preferences.toMap()))
      Unit
    }
  }

  private fun DocumentSnapshot.toPreferences(uid: String): NotificationPreferences {
    if (!exists()) {
      throw NoSuchElementException("User with uid $uid was not found")
    }
    val stored = get(PREFERENCES_FIELD) as? Map<*, *> ?: return NotificationPreferences()
    val start = (stored[QUIET_START] as? Number)?.toInt()
    val end = (stored[QUIET_END] as? Number)?.toInt()
    return NotificationPreferences(
        newSightingOnMyAlert = stored[NEW_SIGHTING_ON_MY_ALERT] as? Boolean ?: true,
        lostPetNearHome = stored[LOST_PET_NEAR_HOME] as? Boolean ?: true,
        thanksReceived = stored[THANKS_RECEIVED] as? Boolean ?: true,
        quietHours = if (start != null && end != null) QuietHours(start, end) else null,
    )
  }

  private fun NotificationPreferences.toMap(): Map<String, Any> = buildMap {
    put(NEW_SIGHTING_ON_MY_ALERT, newSightingOnMyAlert)
    put(LOST_PET_NEAR_HOME, lostPetNearHome)
    put(THANKS_RECEIVED, thanksReceived)
    // No quiet hours: both keys are left out, as the rules require
    quietHours?.let {
      put(QUIET_START, it.startMinute)
      put(QUIET_END, it.endMinute)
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

  private companion object {
    const val USERS_COLLECTION = "users"
    const val PREFERENCES_FIELD = "notificationPrefs"
    const val NEW_SIGHTING_ON_MY_ALERT = "newSightingOnMyAlert"
    const val LOST_PET_NEAR_HOME = "lostPetNearHome"
    const val THANKS_RECEIVED = "thanksReceived"
    const val QUIET_START = "quietHoursStartMinute"
    const val QUIET_END = "quietHoursEndMinute"
  }
}
