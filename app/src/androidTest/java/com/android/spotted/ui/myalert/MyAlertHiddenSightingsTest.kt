// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for the "Hidden" section of [MyAlertContent] (Figma "20e · My alert · Hidden"), and for
 * the review buttons that need the connection.
 */
@RunWith(AndroidJUnit4::class)
class MyAlertHiddenSightingsTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var restored: String? = null
  private var confirmed: String? = null
  private var dismissed: String? = null

  private fun setContent(state: MyAlertUiState, darkTheme: Boolean = false) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        MyAlertContent(
            state,
            onConfirm = { confirmed = it },
            onDismiss = { dismissed = it },
            onRestore = { restored = it },
            map = { _, _, _, m -> Box(m) },
        )
      }
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  @Test
  fun hiddenSighting_isInTheHiddenSection_andCanBeRestored() {
    setContent(STATE.copy(hiddenVoteCounts = mapOf(HIDDEN.id to 4)))

    node(MyAlertScreenTestTags.HIDDEN_SECTION).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("HIDDEN · 1").assertExists()
    composeTestRule.onNodeWithText("Flagged as false by 4 people").assertExists()
    // Not in "Latest sightings": no review buttons for it
    node(MyAlertScreenTestTags.sighting(HIDDEN.id)).assertDoesNotExist()
    node(MyAlertScreenTestTags.restore(HIDDEN.id)).performScrollTo().performClick()
    assertEquals(HIDDEN.id, restored)
  }

  @Test
  fun hiddenSighting_inTheDarkTheme_withoutVoteCount() {
    setContent(STATE, darkTheme = true)

    node(MyAlertScreenTestTags.restore(HIDDEN.id)).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Flagged as false").assertExists()
  }

  @Test fun offline_confirmAndRestoreAreDisabled_light() = offlineReview(darkTheme = false)

  @Test fun offline_confirmAndRestoreAreDisabled_dark() = offlineReview(darkTheme = true)

  private fun offlineReview(darkTheme: Boolean) {
    setContent(STATE.copy(isOffline = true), darkTheme)

    node(MyAlertScreenTestTags.OFFLINE_REASON)
        .performScrollTo()
        .assertIsDisplayed()
        .assertTextEquals("Needs a connection: confirming a sighting updates the trust score")
    node(MyAlertScreenTestTags.confirm(PENDING.id)).performScrollTo().assertIsNotEnabled()
    node(MyAlertScreenTestTags.restore(HIDDEN.id)).performScrollTo().assertIsNotEnabled()
    node(MyAlertScreenTestTags.restore(HIDDEN.id)).performClick()
    assertNull(restored)
    // The count is read on the server: unknown offline, so no count is shown
    composeTestRule.onNodeWithText("Flagged as false").assertExists()
    composeTestRule.onNodeWithText("Flagged as false by", substring = true).assertDoesNotExist()
    // Dismissing is sent later: it stays enabled
    node(MyAlertScreenTestTags.dismiss(PENDING.id))
        .performScrollTo()
        .assertIsEnabled()
        .performClick()
    assertEquals(PENDING.id, dismissed)
    assertNull(confirmed)
  }

  @Test
  fun online_confirmAndRestoreAreEnabled_withoutOfflineReason() {
    setContent(STATE)

    node(MyAlertScreenTestTags.OFFLINE_REASON).assertDoesNotExist()
    node(MyAlertScreenTestTags.confirm(PENDING.id)).performScrollTo().assertIsEnabled()
    node(MyAlertScreenTestTags.restore(HIDDEN.id)).performScrollTo().assertIsEnabled()
  }

  @Test
  fun noHiddenSighting_noHiddenSection() {
    setContent(STATE.copy(sightings = listOf(PENDING)))

    node(MyAlertScreenTestTags.sighting(PENDING.id)).assertExists()
    node(MyAlertScreenTestTags.HIDDEN_SECTION).assertDoesNotExist()
  }

  private companion object {
    val PENDING = Sighting("s-pending", "marc", Location(46.193, 6.158), 0L, Species.CAT)
    val HIDDEN = PENDING.copy(id = "s-hidden", status = SightingStatus.VOTED_FALSE)
    val STATE =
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
            sightings = listOf(PENDING, HIDDEN),
            isLoading = false,
        )
  }
}
