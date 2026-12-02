// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlertsMapContentTest {

  @get:Rule val composeTestRule = createComposeRule()

  /** Alerts opened with "See alert". */
  private val openedAlerts = mutableListOf<String>()

  private fun setMap(alert: Alert = NALA) {
    composeTestRule.setContent {
      AlertsMapContent(
          alerts = listOf(alert),
          onAlertClick = { openedAlerts += it },
          nowMillis = NOW,
          distanceTexts = mapOf(alert.id to "600 m away"),
      )
    }
    composeTestRule.waitForIdle()
  }

  private fun sheetShown() =
      composeTestRule.onAllNodesWithTag(AlertsMapTestTags.SHEET).fetchSemanticsNodes().isNotEmpty()

  /**
   * Taps Nala's pin. The map is centred on her, and her red pin (36 dp, its tip on that point) is
   * drawn just above the centre.
   */
  private fun tapNalasPin() {
    composeTestRule.onNodeWithTag(AlertsMapTestTags.MAP).performTouchInput {
      click(Offset(center.x, center.y - 18.dp.toPx()))
    }
    composeTestRule.waitUntil(timeoutMillis = 5_000) { sheetShown() }
  }

  /** A node with [text] in the sheet, not on the map behind it. */
  private fun inSheet(text: String) =
      composeTestRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag(AlertsMapTestTags.SHEET)))

  @Test
  fun noAlerts_showsTheMapAndTheEmptyMessage() {
    composeTestRule.setContent { AlertsMapContent(alerts = emptyList()) }

    composeTestRule.onNodeWithTag(AlertsMapTestTags.MAP).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertsMapTestTags.EMPTY).assertIsDisplayed()
  }

  @Test
  fun withAlerts_hidesTheEmptyMessage() {
    composeTestRule.setContent { AlertsMapContent(alerts = listOf(NALA)) }

    composeTestRule.onNodeWithTag(AlertsMapTestTags.MAP).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertsMapTestTags.EMPTY).assertDoesNotExist()
  }

  @Test
  fun backButton_callsOnBack() {
    var backClicks = 0
    composeTestRule.setContent { AlertsMapContent(alerts = emptyList(), onBack = { backClicks++ }) }

    composeTestRule.onNodeWithTag(AlertsMapTestTags.BACK).performClick()

    assertEquals(1, backClicks)
  }

  // ===================== Sheet of a tapped pet (#542) =====================

  @Test
  fun tappingAPin_opensItsSheet_insteadOfTheAlert() {
    setMap()

    tapNalasPin()

    composeTestRule.onNodeWithTag(AlertsMapTestTags.SHEET).assertIsDisplayed()
    inSheet("Nala").assertIsDisplayed()
    // No sighting confirmed yet: only how long she has been lost
    inSheet("Lost 2 h ago").assertIsDisplayed()
    inSheet("600 m away").assertIsDisplayed()
    // The map stays: the alert only opens from "See alert"
    assertTrue(openedAlerts.isEmpty())
  }

  @Test
  fun sheet_saysWhenThePetWasLastSeen() {
    setMap(NALA.copy(lastSeenAtMillis = NOW - 20 * MINUTE))

    tapNalasPin()

    inSheet("Lost 2 h ago · last seen 20 min ago").assertIsDisplayed()
  }

  @Test
  fun seeAlert_opensTheAlertOnce_andClosesTheSheet() {
    setMap()
    tapNalasPin()

    composeTestRule.onNodeWithTag(AlertsMapTestTags.SEE_ALERT).performClick()

    assertEquals(listOf("nala"), openedAlerts)
    composeTestRule.waitUntil(timeoutMillis = 5_000) { !sheetShown() }
  }

  @Test
  fun swipingTheSheetDown_closesIt_withoutOpeningTheAlert() {
    setMap()
    tapNalasPin()

    composeTestRule.onNodeWithTag(AlertsMapTestTags.SHEET).performTouchInput { swipeDown() }

    composeTestRule.waitUntil(timeoutMillis = 5_000) { !sheetShown() }
    assertTrue(openedAlerts.isEmpty())
  }

  private companion object {
    const val MINUTE = 60_000L
    const val NOW = 1_700_000_000_000L

    val NALA =
        Alert(
            id = "nala",
            petId = "nala",
            ownerId = "someone",
            lastKnownLocation = Location(46.5197, 6.6323),
            lostAtMillis = NOW - 120 * MINUTE,
            petName = "Nala",
            petSpecies = Species.CAT,
        )
  }
}
