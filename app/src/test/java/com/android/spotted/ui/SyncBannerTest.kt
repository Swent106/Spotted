// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import com.android.spotted.Route
import com.android.spotted.showsAppOfflineBanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks [SyncBanner.of], and on which screens the banner shows it. */
class SyncBannerTest {

  @Test
  fun offline_withNothingWaiting_saysOnlyOffline() {
    assertEquals(SyncBanner.Offline(0), SyncBanner.of(false, 0, false, false))
    assertEquals(SyncBanner.Offline(0), SyncBanner.of(isOnline = false))
  }

  @Test
  fun offline_withChangesWaiting_countsThem() {
    assertEquals(SyncBanner.Offline(2), SyncBanner.of(false, 2, true, false))
  }

  @Test
  fun offline_alwaysWins_evenJustAfterSyncing() {
    assertEquals(SyncBanner.Offline(0), SyncBanner.of(false, 0, false, justSynced = true))
  }

  @Test
  fun online_withChangesMadeOfflineWaiting_isSending() {
    assertEquals(SyncBanner.Sending(2), SyncBanner.of(true, 2, true, false))
  }

  @Test
  fun online_sendingWinsOverSynced() {
    assertEquals(SyncBanner.Sending(1), SyncBanner.of(true, 1, true, justSynced = true))
  }

  @Test
  fun online_withChangesSavedOnline_showsNothing() {
    // Saved online, they reach the server in a moment: no "Sending…" for each save
    assertEquals(SyncBanner.Hidden, SyncBanner.of(true, 3, false, false))
  }

  @Test
  fun online_justSynced_isSynced() {
    assertEquals(SyncBanner.Synced, SyncBanner.of(true, 0, false, justSynced = true))
  }

  @Test
  fun online_withNothingToSay_isHidden() {
    assertEquals(SyncBanner.Hidden, SyncBanner.of(true, 0, false, false))
    assertEquals(SyncBanner.Hidden, SyncBanner.of(isOnline = true))
  }

  @Test
  fun everyStateButHidden_showsAfterSignIn_onlyThere() {
    listOf(SyncBanner.Offline(1), SyncBanner.Sending(1), SyncBanner.Synced).forEach { banner ->
      assertTrue(showsAppOfflineBanner(banner, Route.MAP))
      assertFalse(showsAppOfflineBanner(banner, Route.SIGNIN))
      assertFalse(showsAppOfflineBanner(banner, route = null))
    }
    assertFalse(showsAppOfflineBanner(SyncBanner.Hidden, Route.MAP))
  }
}
