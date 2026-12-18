// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.vote.VoteUiState
import com.android.spotted.ui.vote.VoteViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for "Latest sightings" and the vote on Alert detail (Figma "5 · I saw a pet"). */
@RunWith(AndroidJUnit4::class)
class AlertDetailSightingsTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var voted: String? = null

  private fun setContent(
      votes: Map<String, VoteUiState>,
      state: AlertDetailUiState = STATE,
      darkTheme: Boolean = false,
  ) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        AlertDetailContent(state = state, voteStates = votes, onVote = { voted = it })
      }
    }
  }

  private fun node(tag: String) =
      composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo()

  private fun absent(tag: String) =
      composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).assertDoesNotExist()

  @Test
  fun canVote_flags_alreadyVoted_showsFlagged() {
    setContent(
        mapOf(
            "s-1" to VoteUiState(canVote = true, isLoading = false),
            "s-2" to VoteUiState(alreadyVoted = true, isLoading = false),
        )
    )

    node(AlertDetailTestTags.vote("s-1")).performClick()
    assertEquals("s-1", voted)
    node(AlertDetailTestTags.flagged("s-2")).assertIsDisplayed()
    absent(AlertDetailTestTags.vote("s-2"))
  }

  @Test
  fun reporter_inTheDarkTheme_seesTheSightingWithoutVote() {
    setContent(mapOf("s-1" to VoteUiState(canVote = false, isLoading = false)), darkTheme = true)

    node(AlertDetailTestTags.sighting("s-1")).assertIsDisplayed()
    absent(AlertDetailTestTags.vote("s-1"))
    absent(AlertDetailTestTags.flagged("s-1"))
  }

  @Test
  fun voteFailed_showsTheErrorUnderTheSighting() {
    setContent(
        mapOf(
            "s-1" to
                VoteUiState(
                    canVote = true,
                    isLoading = false,
                    errorMessage = VoteViewModel.VOTE_FAILED,
                )
        )
    )

    node(AlertDetailTestTags.voteError("s-1")).assertIsDisplayed()
    node(AlertDetailTestTags.vote("s-1")).assertIsDisplayed()
  }

  @Test
  fun ownAlert_showsTheSightingsWithoutVote() {
    setContent(
        mapOf("s-1" to VoteUiState(canVote = true, isLoading = false)),
        STATE.copy(isOwnAlert = true),
    )

    node(AlertDetailTestTags.sighting("s-1")).assertIsDisplayed()
    absent(AlertDetailTestTags.vote("s-1"))
  }

  @Test fun offline_voteIsDisabledWithOneReason_light() = offlineVoteIsDisabled(darkTheme = false)

  @Test fun offline_voteIsDisabledWithOneReason_dark() = offlineVoteIsDisabled(darkTheme = true)

  private fun offlineVoteIsDisabled(darkTheme: Boolean) {
    val offline = VoteUiState(isLoading = false, isOffline = true)
    setContent(mapOf("s-1" to offline, "s-2" to offline), darkTheme = darkTheme)

    node(AlertDetailTestTags.OFFLINE_REASON)
        .assertIsDisplayed()
        .assertTextEquals("Needs a connection: votes are counted on the server")
    // Shown once for the list, not under every sighting
    composeTestRule
        .onAllNodesWithTag(AlertDetailTestTags.OFFLINE_REASON, useUnmergedTree = true)
        .assertCountEquals(1)
    node(AlertDetailTestTags.vote("s-1")).assertIsDisplayed().assertIsNotEnabled().performClick()
    node(AlertDetailTestTags.vote("s-2")).assertIsNotEnabled()
    assertNull(voted)
  }

  @Test
  fun offline_alreadyVotedOrNotEligible_showsNoOfflineReason() {
    setContent(
        mapOf(
            "s-1" to VoteUiState(alreadyVoted = true, isLoading = false, isOffline = true),
            "s-2" to
                VoteUiState(
                    isLoading = false,
                    isOffline = true,
                    notEligibleReason = VoteViewModel.OWN_SIGHTING,
                ),
        )
    )

    node(AlertDetailTestTags.flagged("s-1")).assertIsDisplayed()
    absent(AlertDetailTestTags.vote("s-2"))
    absent(AlertDetailTestTags.OFFLINE_REASON)
  }

  @Test
  fun sightingsLoadFailed_showsTheError() {
    val empty = STATE.copy(sightings = emptyList())
    setContent(emptyMap(), empty.copy(sightingsErrorMessage = "Couldn't load the sightings."))

    node(AlertDetailTestTags.SIGHTINGS_ERROR).assertIsDisplayed()
    absent(AlertDetailTestTags.NO_SIGHTINGS)
  }

  @Test
  fun noSightings_showsTheEmptyMessage() {
    setContent(emptyMap(), STATE.copy(sightings = emptyList()))

    node(AlertDetailTestTags.NO_SIGHTINGS).assertIsDisplayed()
  }

  // #678: who reported each sighting

  @Test
  fun eachSighting_showsItsOwnReportersName() {
    val bySofia = SIGHTING.copy(id = "s-2", reporterId = "sofia")
    setContent(
        emptyMap(),
        STATE.copy(
            sightings = listOf(SIGHTING, bySofia),
            reporterNames = mapOf("marc" to "Marc D.", "sofia" to "Sofia R."),
        ),
    )

    node(AlertDetailTestTags.sightingReporter("s-1")).assertTextEquals("Marc D.")
    node(AlertDetailTestTags.sightingReporter("s-2")).assertTextEquals("Sofia R.")
  }

  @Test
  fun unknownName_showsASpottedUser_neverTheReportersId() {
    setContent(emptyMap(), darkTheme = true)

    node(AlertDetailTestTags.sightingReporter("s-1")).assertTextEquals("A Spotted user")
    composeTestRule
        .onAllNodesWithText("marc", substring = true, ignoreCase = true, useUnmergedTree = true)
        .assertCountEquals(0)
  }

  private companion object {
    val SIGHTING = Sighting("s-1", "marc", Location(46.52, 6.633), 0L, Species.CAT)
    val STATE =
        AlertDetailUiState(
            alert =
                Alert(
                    "a",
                    "p",
                    "o",
                    Location(46.52, 6.632),
                    0L,
                    petName = "Milo",
                    petSpecies = Species.CAT,
                ),
            sightings = listOf(SIGHTING, SIGHTING.copy(id = "s-2")),
        )
  }
}
