// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.ui.SyncBanner
import com.android.spotted.ui.components.OfflineBannerTestTags
import com.android.spotted.ui.home.HomeScreenContent
import com.android.spotted.ui.home.HomeScreenTestTags
import com.android.spotted.ui.home.HomeScreenTexts
import com.android.spotted.ui.home.HomeUiState
import com.android.spotted.ui.sighting.ReportSightingContent
import com.android.spotted.ui.sighting.ReportSightingScreenTestTags
import com.android.spotted.ui.sighting.ReportSightingUiState
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Rule
import org.junit.Test

/**
 * Checks [WithAppOfflineBanner] over the app's screens: it shows offline, hides when the connection
 * is back, also while staying on Home and Report sighting, and is the only "You're offline" there.
 * It also checks the style of each sync state: only "Sending…" is neutral. The connection is a
 * plain flag here; [SpottedAppOfflineBannerTest] checks the real app wiring.
 */
class AppOfflineBannerTest {
  private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

  @get:Rule val composeTestRule = createComposeRule()

  private var isOnline by mutableStateOf(true)
  private var syncBanner by mutableStateOf<SyncBanner?>(null)

  private lateinit var navController: NavHostController

  /** Map is a plain text; Home and Report sighting are the real screens, drawn offline. */
  private fun setApp(start: String, darkTheme: Boolean = false) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        navController = rememberNavController()
        WithAppOfflineBanner(isOnline, navController, syncBanner = syncBanner) { contentModifier ->
          NavHost(navController, startDestination = start, modifier = contentModifier) {
            composable(Route.MAP) { Text("Map") }
            composable(Route.SIGNIN) { Text("Sign in") }
            composable(Route.HOME) { HomeScreenContent(state = HomeUiState(isOffline = !isOnline)) }
            composable(Route.NEW_SIGHTING) {
              ReportSightingContent(state = ReportSightingUiState(isOffline = !isOnline))
            }
          }
        }
      }
    }
  }

  private fun appBanner() = composeTestRule.onNodeWithTag(OfflineBannerTestTags.BANNER)

  private fun sendingText(count: Int) =
      InstrumentationRegistry.getInstrumentation()
          .targetContext
          .resources
          .getQuantityString(R.plurals.sync_banner_sending, count, count)

  /** The amber style: the warning sign, and no spinner. */
  private fun assertWarningStyle() {
    composeTestRule.onNodeWithTag(OfflineBannerTestTags.WARNING_ICON).assertIsDisplayed()
    composeTestRule.onNodeWithTag(OfflineBannerTestTags.PROGRESS).assertDoesNotExist()
  }

  /** The neutral style: the spinner, and no warning sign. */
  private fun assertNeutralStyle() {
    composeTestRule.onNodeWithTag(OfflineBannerTestTags.PROGRESS).assertIsDisplayed()
    composeTestRule.onNodeWithTag(OfflineBannerTestTags.WARNING_ICON).assertDoesNotExist()
  }

  @Test
  fun offline_showsTheBanner_andReconnecting_hidesIt() {
    isOnline = false
    setApp(Route.MAP)

    appBanner().assertIsDisplayed()
    composeTestRule.onNodeWithText("You're offline · showing saved data").assertIsDisplayed()

    isOnline = true

    appBanner().assertDoesNotExist()
  }

  @Test
  fun online_showsNoBanner() {
    setApp(Route.MAP)

    appBanner().assertDoesNotExist()
  }

  @Test
  fun offline_noChangeWaiting_usesTheWarningStyle() {
    isOnline = false
    setApp(Route.MAP)

    assertWarningStyle()
  }

  @Test
  fun offline_changesWaiting_usesTheWarningStyle() {
    isOnline = false
    syncBanner = SyncBanner.Waiting(2)
    setApp(Route.MAP)

    assertWarningStyle()
  }

  @Test
  fun online_sending_showsTheCount_inTheNeutralStyle() {
    syncBanner = SyncBanner.Sending(2)
    setApp(Route.MAP)

    composeTestRule.onNodeWithText(sendingText(2)).assertIsDisplayed()
    assertNeutralStyle()
  }

  @Test
  fun online_aRefusedChange_usesTheWarningStyle() {
    syncBanner = SyncBanner.Refused(WriteKind.PET)
    setApp(Route.MAP)

    assertWarningStyle()
  }

  @Test
  fun beforeSignIn_sending_showsNoBanner() {
    syncBanner = SyncBanner.Sending(2)
    setApp(Route.SIGNIN)

    appBanner().assertDoesNotExist()
  }

  @Test
  fun offline_inDarkTheme_showsTheBanner() {
    isOnline = false
    setApp(Route.MAP, darkTheme = true)

    appBanner().assertIsDisplayed()
  }

  /** "You're offline" is said once on screen: by the shared banner, not by the screen too. */
  private fun assertOfflineSaidOnce() {
    composeTestRule
        .onAllNodesWithText("You're offline", substring = true, ignoreCase = true)
        .assertCountEquals(1)
  }

  @Test
  fun offline_onHome_showsTheSharedBannerOnce_andHomesSavedAlertsNote() {
    isOnline = false
    setApp(Route.HOME)

    appBanner().assertIsDisplayed()
    assertOfflineSaidOnce()
    composeTestRule
        .onNodeWithTag(HomeScreenTestTags.BODY)
        .performScrollToNode(hasTestTag(HomeScreenTestTags.OFFLINE_BANNER))
    composeTestRule.onNodeWithTag(HomeScreenTestTags.OFFLINE_BANNER).assertIsDisplayed()
    composeTestRule
        .onNodeWithText(resources.getString(HomeScreenTexts.OFFLINE_ALERTS))
        .assertIsDisplayed()
  }

  @Test
  fun offline_onReportSighting_showsTheSharedBannerOnce_andTheSavedOnYourPhoneNote() {
    isOnline = false
    setApp(Route.NEW_SIGHTING)

    appBanner().assertIsDisplayed()
    assertOfflineSaidOnce()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.OFFLINE_BANNER).assertExists()
    composeTestRule.onNodeWithText("Saved on your phone", substring = true).assertExists()
  }

  @Test
  fun stayingOnHome_theBannerFollowsGoingOfflineThenOnline() {
    assertFollowsTheConnection(Route.HOME)
  }

  @Test
  fun stayingOnReportSighting_theBannerFollowsGoingOfflineThenOnline() {
    assertFollowsTheConnection(Route.NEW_SIGHTING)
  }

  private fun assertFollowsTheConnection(route: String) {
    setApp(route)
    appBanner().assertDoesNotExist()

    composeTestRule.runOnIdle { isOnline = false }
    appBanner().assertIsDisplayed()

    composeTestRule.runOnIdle { isOnline = true }
    appBanner().assertDoesNotExist()
  }
}
