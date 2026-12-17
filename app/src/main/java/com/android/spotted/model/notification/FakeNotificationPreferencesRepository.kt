// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [NotificationPreferencesRepository]. A user who never saved preferences gets the
 * defaults, like in Firestore. [observePreferences] is live: saving emits again.
 *
 * Simplified: it has no profiles, so unlike Firestore, reading or saving for a uid without one
 * succeeds. Use [failure] to test errors.
 */
class FakeNotificationPreferencesRepository(
    initial: Map<String, NotificationPreferences> = emptyMap(),
) : NotificationPreferencesRepository {
  private val preferences = MutableStateFlow(initial)

  /** When set, every call fails with it. */
  var failure: Throwable? = null

  /** How many times [savePreferences] was called, failed calls included. */
  var saveCalls: Int = 0
    private set

  override suspend fun getPreferences(uid: String): Result<NotificationPreferences> =
      find(preferences.value[uid])

  override fun observePreferences(uid: String): Flow<Result<NotificationPreferences>> =
      preferences.map { it[uid] }.distinctUntilChanged().map { find(it) }

  override suspend fun savePreferences(
      uid: String,
      preferences: NotificationPreferences,
      before: NotificationPreferences?,
  ): Result<Unit> {
    saveCalls += 1
    failure?.let {
      return Result.failure(it)
    }
    this.preferences.update { it + (uid to merged(it[uid], preferences, before)) }
    return Result.success(Unit)
  }

  /** Like Firestore: with [before], only the settings [new] changed replace the [saved] ones. */
  private fun merged(
      saved: NotificationPreferences?,
      new: NotificationPreferences,
      before: NotificationPreferences?,
  ): NotificationPreferences {
    if (before == null) return new
    val current = saved ?: NotificationPreferences()
    fun <T> pick(setting: (NotificationPreferences) -> T): T =
        if (setting(new) != setting(before)) setting(new) else setting(current)
    return NotificationPreferences(
        newSightingOnMyAlert = pick { it.newSightingOnMyAlert },
        lostPetNearHome = pick { it.lostPetNearHome },
        thanksReceived = pick { it.thanksReceived },
        quietHours = pick { it.quietHours },
    )
  }

  private fun find(saved: NotificationPreferences?): Result<NotificationPreferences> {
    failure?.let {
      return Result.failure(it)
    }
    return Result.success(saved ?: NotificationPreferences())
  }
}
