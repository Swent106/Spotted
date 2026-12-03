// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.settings

import kotlinx.coroutines.flow.Flow

/**
 * The user's app preferences, kept on the device so they survive a restart.
 *
 * Only the theme for now; the notification preferences (#421) will be added here too.
 */
interface SettingsRepository {

  /** The saved theme, then every change to it. [ThemeMode.SYSTEM] when nothing can be read. */
  val themeMode: Flow<ThemeMode>

  /** Saves [mode]; [themeMode] emits it once saved. A failure if it couldn't be written. */
  suspend fun setThemeMode(mode: ThemeMode): Result<Unit>
}
