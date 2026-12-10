// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.model.sync.WriteRejection

/** App-wide state: where the app starts, whether the phone is online, and the theme to draw. */
data class MainUiState(
    val destination: StartDestination = StartDestination.LOADING,
    /** Starts true so nothing shows "offline" before the first real value arrives. */
    val isOnline: Boolean = true,
    /** The theme picked in Settings; only meaningful once [destination] is no longer LOADING. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** The user's changes on the phone that the server doesn't have yet (#623). */
    val pendingChanges: Int = 0,
    /** The last write the server refused, shown for a few seconds. */
    val rejection: WriteRejection? = null,
) {
  /** What the app-wide banner says about syncing, or null when there is nothing to say. */
  val syncBanner: SyncBanner?
    get() =
        when {
          rejection != null -> SyncBanner.Refused(rejection.documentPath)
          pendingChanges > 0 && !isOnline -> SyncBanner.Waiting(pendingChanges)
          pendingChanges > 0 -> SyncBanner.Sending(pendingChanges)
          else -> null
        }
}

sealed interface SyncBanner {
  /** Offline, [count] changes will be sent later. */
  data class Waiting(val count: Int) : SyncBanner

  /** Online, [count] changes are being sent. */
  data class Sending(val count: Int) : SyncBanner

  /** The server refused the change to [documentPath]; the phone undid it. */
  data class Refused(val documentPath: String) : SyncBanner
}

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
