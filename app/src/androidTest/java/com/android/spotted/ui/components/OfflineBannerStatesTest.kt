// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.android.spotted.ui.SyncBanner
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Rule
import org.junit.Test

/** Checks what [OfflineBanner] says in each [SyncBanner] state, in light and dark (#623). */
class OfflineBannerStatesTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var banner: SyncBanner by mutableStateOf(SyncBanner.Offline(0))

  private fun setBanner(darkTheme: Boolean) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) { OfflineBanner(banner = banner) }
    }
  }

  private fun assertSays(text: String) {
    composeTestRule.onNodeWithTag(OfflineBannerTestTags.BANNER).assertIsDisplayed()
    composeTestRule.onNodeWithText(text).assertIsDisplayed()
  }

  /** Goes through every state of a sync, in the theme asked for. */
  private fun goesThroughEveryState(darkTheme: Boolean) {
    setBanner(darkTheme)
    assertSays("You're offline · showing saved data")

    banner = SyncBanner.Offline(1)
    assertSays("You're offline · 1 change will be sent later")

    banner = SyncBanner.Offline(2)
    assertSays("You're offline · 2 changes will be sent later")

    banner = SyncBanner.Sending(2)
    assertSays("Sending 2 changes…")

    banner = SyncBanner.Sending(1)
    assertSays("Sending 1 change…")

    banner = SyncBanner.Synced
    assertSays("Everything is synced ✓")

    banner = SyncBanner.Hidden
    composeTestRule.onNodeWithTag(OfflineBannerTestTags.BANNER).assertDoesNotExist()
  }

  @Test fun lightTheme_saysEachState() = goesThroughEveryState(darkTheme = false)

  @Test fun darkTheme_saysEachState() = goesThroughEveryState(darkTheme = true)
}
