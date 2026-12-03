// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import com.android.spotted.model.settings.ThemeMode

/** App-wide state: where the app starts, whether the phone is online, and the theme to draw. */
data class MainUiState(
    val destination: StartDestination = StartDestination.LOADING,
    /** Starts true so nothing shows "offline" before the first real value arrives. */
    val isOnline: Boolean = true,
    /** The theme picked in Settings; only meaningful once [destination] is no longer LOADING. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

enum class StartDestination {
  /**
   * Not known yet: the signed-in user, their profile or the saved theme are still being read. The
   * splash screen stays up meanwhile, so neither the wrong screen nor the wrong theme is shown.
   */
  LOADING,
  SIGNIN,
  PERSONAL_INFO,
  HOME,
}
