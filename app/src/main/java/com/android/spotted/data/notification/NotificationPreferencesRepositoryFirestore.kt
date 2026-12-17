// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.notification

import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.tasks.await

/**
 * Keeps the preferences in the `notificationPrefs` map of `users/{uid}`, with plain types: one
 * boolean per type and the quiet hours as minutes since midnight. A missing map, or a missing key
 * in it, means on; missing quiet hours mean none.
 */
class NotificationPreferencesRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
) : NotificationPreferencesRepository {
  private val users = firestore.collection(USERS_COLLECTION)

  override suspend fun getPreferences(uid: String): Result<NotificationPreferences> =
      firestoreResult {
        users.document(uid).get().await().toPreferences(uid)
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

  /**
   * Writes only in the `notificationPrefs` map, without waiting for the server (see [startWrite]):
   * with [before], only the keys that changed (`notificationPrefs.<key>`, #689, the quiet hours as
   * one unit), else the whole map. A missing profile is refused by the rules (`PERMISSION_DENIED`,
   * reported to [rejections]), and nothing is created.
   */
  override suspend fun savePreferences(
      uid: String,
      preferences: NotificationPreferences,
      before: NotificationPreferences?,
  ): Result<Unit> {
    val changes: Map<String, Any> =
        if (before == null) mapOf(PREFERENCES_FIELD to preferences.toMap())
        else {
          val old = before.toMap()
          val new = preferences.toMap()
          val changed = (old.keys + new.keys).filter { old[it] != new[it] }.toSet()
          // The rules check the quiet hours as one unit, so both times are sent (or both deleted):
          // merged with another phone's times, they could make a pair the rules refuse
          val keys = if (changed.any { it in QUIET_KEYS }) changed + QUIET_KEYS else changed
          // A key now missing (quiet hours turned off) is deleted
          keys.associate { "$PREFERENCES_FIELD.$it" to (new[it] ?: FieldValue.delete()) }
        }
    // update() refuses an empty map, and there is nothing to send
    if (changes.isEmpty()) return Result.success(Unit)
    return startWrite(rejections, users.document(uid), WriteKind.PREFERENCES) { it.update(changes) }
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
        // Invalid stored quiet hours are dropped, so the switches still load
        quietHours = if (start != null && end != null) QuietHours.of(start, end) else null,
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
    val QUIET_KEYS = setOf(QUIET_START, QUIET_END)
  }
}
