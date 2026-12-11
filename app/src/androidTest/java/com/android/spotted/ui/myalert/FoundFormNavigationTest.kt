// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.Route
import com.android.spotted.homeDestinations
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * #666: "Milo is home!" → "How was Milo found?" → found form → back to "Milo is home!", through the
 * app's real routes. Both screens are stand-ins (the real ones need Firebase); what matters is
 * where each callback leads.
 */
@RunWith(AndroidJUnit4::class)
class FoundFormNavigationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var navController: NavHostController
  /** Every "details sent" signal My alert received, in order. */
  private val foundSentSignals = mutableListOf<Boolean>()

  @Before
  fun setUp() {
    composeTestRule.setContent {
      navController = rememberNavController()
      NavHost(navController = navController, startDestination = Route.HOME) {
        homeDestinations(
            navController,
            homeContent = { Text("Home", Modifier.testTag(HOME)) },
            myAlertContent = { alertId, foundSent, onFoundSentHandled, onHowFound, onBack ->
              LaunchedEffect(foundSent) {
                foundSentSignals += foundSent
                if (foundSent) onFoundSentHandled()
              }
              Column {
                Text("Milo is home! $alertId", Modifier.testTag(MY_ALERT))
                Button(onClick = onHowFound, modifier = Modifier.testTag(HOW_FOUND)) {
                  Text("How was Milo found?")
                }
                Button(onClick = onBack, modifier = Modifier.testTag(MY_ALERT_BACK)) {
                  Text("Back")
                }
              }
            },
            foundFormContent = { alertId, onDone, onBack ->
              Column {
                Text("How was Milo found? $alertId", Modifier.testTag(FORM))
                Button(onClick = onDone, modifier = Modifier.testTag(FORM_SENT)) { Text("Send") }
                Button(onClick = onBack, modifier = Modifier.testTag(FORM_BACK)) { Text("Skip") }
              }
            },
        )
      }
    }
    composeTestRule.runOnIdle { navController.navigate(Route.myAlert(ALERT_ID)) }
    composeTestRule.waitForIdle()
  }

  private fun click(tag: String) {
    composeTestRule.onNodeWithTag(tag).performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun howWasMiloFound_opensTheFoundFormOfThisAlert() {
    click(HOW_FOUND)

    assertEquals(Route.FOUND_FORM, navController.currentDestination?.route)
    composeTestRule.onNodeWithText("How was Milo found? $ALERT_ID").assertIsDisplayed()
  }

  @Test
  fun send_returnsToPetIsHome_andSignalsTheDetailsOnce() {
    click(HOW_FOUND)

    click(FORM_SENT)

    assertEquals(Route.MY_ALERT, navController.currentDestination?.route)
    composeTestRule.onNodeWithTag(MY_ALERT).assertIsDisplayed()
    // Raised once by Send, then cleared once My alert handled it, so it isn't handled twice
    assertEquals(1, foundSentSignals.count { it })
    assertEquals(false, foundSentSignals.last())
  }

  @Test
  fun skip_returnsToPetIsHome_withoutSignallingDetails() {
    click(HOW_FOUND)

    click(FORM_BACK)

    assertEquals(Route.MY_ALERT, navController.currentDestination?.route)
    composeTestRule.onNodeWithTag(MY_ALERT).assertIsDisplayed()
    assertEquals(0, foundSentSignals.count { it })
  }

  @Test
  fun afterTheForm_backFromPetIsHome_leavesMyAlert_notToTheForm() {
    click(HOW_FOUND)
    click(FORM_SENT)

    click(MY_ALERT_BACK)

    assertEquals(Route.HOME, navController.currentDestination?.route)
  }

  private companion object {
    const val ALERT_ID = "alert-milo"
    const val HOME = "test_home"
    const val MY_ALERT = "test_myAlert"
    const val HOW_FOUND = "test_howFound"
    const val MY_ALERT_BACK = "test_myAlertBack"
    const val FORM = "test_foundForm"
    const val FORM_SENT = "test_foundFormSend"
    const val FORM_BACK = "test_foundFormSkip"
  }
}
