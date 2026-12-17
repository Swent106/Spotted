// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

import kotlinx.coroutines.flow.Flow

/**
 * The [NotificationPreferences] of each user, kept in their profile. Preferences never saved are
 * read as the defaults (everything on, no quiet hours).
 */
interface NotificationPreferencesRepository {
  /** The preferences of user [uid]. Fails if that profile doesn't exist or isn't mine. */
  suspend fun getPreferences(uid: String): Result<NotificationPreferences>

  /** The preferences of user [uid], then again after every change. */
  fun observePreferences(uid: String): Flow<Result<NotificationPreferences>>

  /**
   * Saves the preferences of user [uid]. Their profile must already exist. Pass [before], the
   * preferences the change was made from, to save only what differs from it: a change made
   * meanwhile on another phone to another setting is kept. Without it, they are all replaced.
   */
  suspend fun savePreferences(
      uid: String,
      preferences: NotificationPreferences,
      before: NotificationPreferences? = null,
  ): Result<Unit>
}
