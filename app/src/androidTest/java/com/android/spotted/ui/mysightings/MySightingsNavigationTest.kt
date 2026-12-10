// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.mysightings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.Route
import com.android.spotted.homeDestinations
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.ui.profile.HelperProfileContent
import com.android.spotted.ui.profile.HelperProfileTestTags
import com.android.spotted.ui.profile.HelperProfileUiState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Profile → My sightings → alert → Back → Back, through the app's real routes ([homeDestinations]).
 * Each screen is drawn from a hand-built state, so no repository is reached.
 */
@RunWith(AndroidJUnit4::class)
class MySightingsNavigationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var navController: NavHostController
  private var alertBack: () -> Unit = {}

  private val row =
      MySightingRow(
          id = "s1",
          petName = "Milo",
          seenAtMillis = 0L,
          place = "Rue de Veyrier",
          status = SightingStatus.PENDING,
          alertId = ALERT_ID,
          isAlertOpen = true,
      )

  @Before
  fun setUp() {
    composeTestRule.setContent {
      navController = rememberNavController()
      NavHost(navController = navController, startDestination = Route.PROFILE) {
        homeDestinations(
            navController,
            profileContent = { navigation ->
              HelperProfileContent(HelperProfileUiState(sightingsCount = 1), navigation)
            },
            mySightingsContent = { onBack, onOpenAlert ->
              MySightingsContent(
                  MySightingsUiState(sightings = listOf(row), isLoading = false),
                  nowMillis = 0L,
                  onOpen = { onOpenAlert(ALERT_ID) },
                  onBack = onBack,
              )
            },
            alertDetailContent = { alertId, _, onBack ->
              alertBack = onBack
              Box(Modifier.fillMaxSize().testTag("alert_$alertId"))
            },
        )
      }
    }
    composeTestRule.waitForIdle()
  }

  private fun click(tag: String) {
    composeTestRule.onNodeWithTag(tag).performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun profileCard_opensMySightings_thenTheAlert_andBackReturnsEachStep() {
    click(HelperProfileTestTags.MY_SIGHTINGS)
    assertEquals(Route.MY_SIGHTINGS, navController.currentDestination?.route)

    click(MySightingsTestTags.row("s1"))
    assertEquals(Route.ALERT_DETAIL, navController.currentDestination?.route)
    composeTestRule.onNodeWithTag("alert_$ALERT_ID").assertIsDisplayed()

    composeTestRule.runOnUiThread { alertBack() }
    composeTestRule.waitForIdle()
    assertEquals(Route.MY_SIGHTINGS, navController.currentDestination?.route)

    click(MySightingsTestTags.BACK_BUTTON)
    assertEquals(Route.PROFILE, navController.currentDestination?.route)
    composeTestRule.onNodeWithTag(HelperProfileTestTags.SCREEN).assertIsDisplayed()
  }

  private companion object {
    const val ALERT_ID = "a1"
  }
}
