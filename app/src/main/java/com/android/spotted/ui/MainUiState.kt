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
    /**
     * How many of the signed-in user's changes are still waiting for the server: their pets saved
     * on the phone only, and their queued sightings.
     */
    val pendingChanges: Int = 0,
    /**
     * True from the moment changes made offline are waiting, until they have all reached the
     * server. Changes saved online reach it in a moment: they never show "Sending…".
     */
    val hasOfflineChanges: Boolean = false,
    /** True for a few seconds once every change made offline has reached the server. */
    val justSynced: Boolean = false,
) {
  /** What the app-wide banner says. */
  val syncBanner: SyncBanner
    get() = SyncBanner.of(isOnline, pendingChanges, hasOfflineChanges, justSynced)
}

/** What the app-wide banner says about the connection and the changes waiting for the server. */
sealed interface SyncBanner {
  /** Online with nothing to say: no banner. */
  data object Hidden : SyncBanner

  /** "You're offline", and how many changes will be sent later when there are some. */
  data class Offline(val pendingChanges: Int) : SyncBanner

  /** Back online, the changes made offline are being sent. */
  data class Sending(val pendingChanges: Int) : SyncBanner

  /** Every change made offline reached the server. */
  data object Synced : SyncBanner

  companion object {
    /** Only "You're offline" (no count): what the banner says with nothing waiting. */
    fun of(isOnline: Boolean): SyncBanner = of(isOnline, 0, false, false)

    /**
     * Offline always wins, so the banner never says "sent" while nothing can be. Online, it shows
     * the changes made offline being sent, then that they all were.
     */
    fun of(
        isOnline: Boolean,
        pendingChanges: Int,
        hasOfflineChanges: Boolean,
        justSynced: Boolean,
    ): SyncBanner =
        when {
          !isOnline -> Offline(pendingChanges)
          hasOfflineChanges && pendingChanges > 0 -> Sending(pendingChanges)
          justSynced -> Synced
          else -> Hidden
        }
  }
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
