// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.smartlocation.Confidence
import com.android.spotted.model.smartlocation.SmartLocationSuggestion
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for Smart location on [MyAlertContent] (Figma M3 "20 · My alert · Smart location"). */
@RunWith(AndroidJUnit4::class)
class MyAlertSmartLocationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var asked = 0

  private fun setContent(state: MyAlertUiState, darkTheme: Boolean = false) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        MyAlertContent(state, onAskSmartLocation = { asked++ }, map = { _, _, _, m -> Box(m) })
      }
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  @Test
  fun noConfirmedSighting_noButton() {
    setContent(READY.copy(likelyArea = null))

    node(SmartLocationTestTags.BUTTON).assertDoesNotExist()
    node(SmartLocationTestTags.CARD).assertDoesNotExist()
  }

  @Test
  fun ready_tappingTheButton_asks() {
    setContent(READY)

    composeTestRule.onNodeWithText("Smart location").assertIsDisplayed()
    node(SmartLocationTestTags.BUTTON).performClick()
    assertEquals(1, asked)
  }

  @Test
  fun loading_buttonIsDisabled() {
    setContent(READY.copy(smartLocation = SmartLocationState.Loading))

    composeTestRule.onNodeWithText("Finding a likely spot…").assertIsDisplayed()
    node(SmartLocationTestTags.BUTTON).assertIsNotEnabled()
  }

  @Test
  fun suggested_showsTheCard() {
    setContent(READY.copy(smartLocation = SUGGESTED))

    node(SmartLocationTestTags.CARD).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Parc Bertrand").assertExists()
    composeTestRule.onNodeWithText("Medium confidence").assertExists()
    composeTestRule.onNodeWithText(REASON).assertExists()
    composeTestRule.onNodeWithText("AI suggestion, not a certainty").assertExists()
    composeTestRule.onNodeWithText("Ask again").assertIsDisplayed()
    composeTestRule.onNodeWithText("New sighting since this suggestion").assertDoesNotExist()
  }

  @Test
  fun outOfDate_inTheDarkTheme_saysSo_andUpdates() {
    val other = CONFIRMED.copy(id = "s2")
    setContent(
        READY.copy(sightings = listOf(CONFIRMED, other), smartLocation = SUGGESTED),
        darkTheme = true,
    )

    composeTestRule.onNodeWithText("New sighting since this suggestion").assertExists()
    composeTestRule.onNodeWithText("Update").performClick()
    assertEquals(1, asked)
  }

  @Test
  fun failed_tryAgain_asks() {
    setContent(READY.copy(smartLocation = SmartLocationState.Failed(FAILED)))

    node(SmartLocationTestTags.FAILED).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText(FAILED).assertExists()
    node(SmartLocationTestTags.RETRY).performClick()
    assertEquals(1, asked)
  }

  private companion object {
    const val REASON = "Shy cats hide under cover close to where they were last seen."
    const val FAILED = "Smart location failed. Please try again."
    val CONFIRMED =
        Sighting(
            "s1",
            "marc",
            Location(46.193, 6.158),
            0L,
            Species.CAT,
            status = SightingStatus.CONFIRMED,
        )
    val SUGGESTED =
        SmartLocationState.Suggested(
            SmartLocationSuggestion(
                Place(PlaceKind.PARK, "Parc Bertrand", Location(46.194, 6.159), 150, "NE"),
                Confidence.MEDIUM,
                REASON,
            ),
            basedOn = setOf("s1"),
        )
    val READY =
        MyAlertUiState(
            alert =
                Alert(
                    "a",
                    "p",
                    "o",
                    Location(46.19, 6.158),
                    0L,
                    petName = "Milo",
                    petSpecies = Species.CAT,
                ),
            sightings = listOf(CONFIRMED),
            likelyArea = LikelyArea(Location(46.193, 6.158), 400.0),
            isLoading = false,
        )
  }
}
