// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.android.spotted.ui.components.OfflineBannerTestTags
import com.android.spotted.ui.home.HomeScreenContent
import com.android.spotted.ui.home.HomeScreenTestTags
import com.android.spotted.ui.home.HomeUiState
import com.android.spotted.ui.sighting.ReportSightingContent
import com.android.spotted.ui.sighting.ReportSightingScreenTestTags
import com.android.spotted.ui.sighting.ReportSightingUiState
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Rule
import org.junit.Test

/**
 * Checks [WithAppOfflineBanner] over the app's screens: it shows offline, hides when the connection
 * is back, and is never drawn twice on Home and Report sighting, which have their own offline
 * banner. The connection is a plain flag here: how [com.android.spotted.ui.MainViewModel] gets it
 * from the network monitor is checked by MainViewModelTest.
 */
class AppOfflineBannerTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var isOnline by mutableStateOf(true)

  private lateinit var navController: NavHostController

  /** Map is a plain text; Home and Report sighting are the real screens, drawn offline. */
  private fun setApp(start: String, darkTheme: Boolean = false) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        navController = rememberNavController()
        WithAppOfflineBanner(isOnline, navController) { contentModifier ->
          NavHost(navController, startDestination = start, modifier = contentModifier) {
            composable(Route.MAP) { Text("Map") }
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
  fun offline_inDarkTheme_showsTheBanner() {
    isOnline = false
    setApp(Route.MAP, darkTheme = true)

    appBanner().assertIsDisplayed()
  }

  @Test
  fun offline_onHome_showsOnlyHomesOwnBanner() {
    isOnline = false
    setApp(Route.HOME)

    composeTestRule
        .onNodeWithTag(HomeScreenTestTags.BODY)
        .performScrollToNode(hasTestTag(HomeScreenTestTags.OFFLINE_BANNER))
    composeTestRule.onNodeWithTag(HomeScreenTestTags.OFFLINE_BANNER).assertIsDisplayed()
    appBanner().assertDoesNotExist()
  }

  @Test
  fun offline_onReportSighting_showsOnlyItsOwnBanner() {
    isOnline = false
    setApp(Route.NEW_SIGHTING)

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.OFFLINE_BANNER).assertExists()
    appBanner().assertDoesNotExist()
  }

  @Test
  fun offline_leavingHomeForAnotherScreen_showsTheBanner() {
    isOnline = false
    setApp(Route.HOME)
    appBanner().assertDoesNotExist()

    composeTestRule.runOnIdle { navController.navigate(Route.MAP) }

    appBanner().assertIsDisplayed()
  }
}
