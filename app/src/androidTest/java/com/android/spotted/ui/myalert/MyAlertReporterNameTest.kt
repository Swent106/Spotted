// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The reporter's short name on the sighting cards of My alert (#678). */
@RunWith(AndroidJUnit4::class)
class MyAlertReporterNameTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun setContent(state: MyAlertUiState, darkTheme: Boolean = false) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) { MyAlertContent(state, map = { _, _, _, m -> Box(m) }) }
    }
  }

  private fun reporter(sighting: Sighting) =
      composeTestRule
          .onNodeWithTag(MyAlertScreenTestTags.reporter(sighting.id), useUnmergedTree = true)
          .performScrollTo()

  @Test
  fun eachCard_showsItsOwnReportersName_onPendingDismissedAndHiddenCards() {
    setContent(STATE.copy(reporterNames = mapOf(MARC to "Marc D.", SOFIA to "Sofia R.")))

    reporter(BY_MARC).assertTextEquals("Marc D.")
    reporter(DISMISSED_BY_SOFIA).assertTextEquals("Sofia R.")
    reporter(HIDDEN_BY_MARC).assertTextEquals("Marc D.")
  }

  @Test
  fun unknownName_showsASpottedUser_neverTheReportersId() {
    setContent(STATE.copy(reporterNames = mapOf(MARC to "Marc D.")), darkTheme = true)

    reporter(DISMISSED_BY_SOFIA).assertTextEquals("A Spotted user")
    reporter(BY_MARC).assertTextEquals("Marc D.")
    composeTestRule.onNodeWithText(SOFIA, substring = true).assertDoesNotExist()
  }

  private companion object {
    const val MARC = "marc-uid"
    const val SOFIA = "sofia-uid"

    fun sighting(id: String, reporterId: String, status: SightingStatus) =
        Sighting(
            id = id,
            reporterId = reporterId,
            location = Location(latitude = 46.193, longitude = 6.158),
            seenAtMillis = 1_700_000_300_000L,
            species = Species.CAT,
            alertId = "alert-1",
            status = status,
        )

    val BY_MARC = sighting("s-pending", MARC, SightingStatus.PENDING)
    val DISMISSED_BY_SOFIA = sighting("s-dismissed", SOFIA, SightingStatus.DISMISSED)
    val HIDDEN_BY_MARC = sighting("s-hidden", MARC, SightingStatus.VOTED_FALSE)
    val STATE =
        MyAlertUiState(
            isLoading = false,
            alert =
                Alert(
                    id = "alert-1",
                    petId = "milo",
                    ownerId = "owner",
                    lastKnownLocation = Location(latitude = 46.19, longitude = 6.158),
                    lostAtMillis = 1_700_000_000_000L,
                    petName = "Milo",
                    petSpecies = Species.CAT,
                ),
            sightings = listOf(BY_MARC, DISMISSED_BY_SOFIA, HIDDEN_BY_MARC),
        )
  }
}
