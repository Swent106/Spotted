// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Preferences whose reads the test sends one by one with [send], failures included: unlike
 * FakeNotificationPreferencesRepository, a failure can follow a successful read.
 */
class ScriptedPreferencesRepository : NotificationPreferencesRepository {
  private val reads = MutableSharedFlow<Result<NotificationPreferences>>(replay = 1)

  fun send(read: Result<NotificationPreferences>) {
    check(reads.tryEmit(read))
  }

  override suspend fun getPreferences(uid: String): Result<NotificationPreferences> =
      error("not used")

  override fun observePreferences(uid: String): Flow<Result<NotificationPreferences>> = reads

  override suspend fun savePreferences(
      uid: String,
      preferences: NotificationPreferences,
      before: NotificationPreferences?,
  ): Result<Unit> = error("not used")
}
