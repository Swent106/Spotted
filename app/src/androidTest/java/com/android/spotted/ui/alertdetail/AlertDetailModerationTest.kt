// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.ui.components.ModerationTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** "Report" and "Block" for the owner of someone else's alert, and their dialogs. */
@RunWith(AndroidJUnit4::class)
class AlertDetailModerationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var blocks = 0
  private val reports = mutableListOf<ReportReason>()

  private fun show(state: AlertDetailUiState) {
    composeTestRule.setContent {
      AlertDetailContent(
          state = state,
          onBlockOwner = { blocks++ },
          onReportOwner = { reports += it },
      )
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag)

  @Test
  fun block_confirmBlocksTheOwner_cancelDoesNot() {
    show(AlertDetailUiState(alert = ALERT))

    node(AlertDetailTestTags.BLOCK_OWNER).performScrollTo().performClick()
    node(ModerationTestTags.BLOCK_DIALOG).assertIsDisplayed()
    node(ModerationTestTags.BLOCK_CANCEL).performClick()
    node(ModerationTestTags.BLOCK_DIALOG).assertDoesNotExist()
    assertEquals(0, blocks)

    node(AlertDetailTestTags.BLOCK_OWNER).performScrollTo().performClick()
    node(ModerationTestTags.BLOCK_CONFIRM).performClick()

    assertEquals(1, blocks)
    node(ModerationTestTags.BLOCK_DIALOG).assertDoesNotExist()
  }

  @Test
  fun report_sendsTheReasonPicked() {
    show(AlertDetailUiState(alert = ALERT))

    node(AlertDetailTestTags.REPORT_OWNER).performScrollTo().performClick()
    // The reasons are one group of choices for TalkBack
    node(ModerationTestTags.REASONS)
        .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
    node(ModerationTestTags.REPORT_SEND).assertIsNotEnabled()
    node(ModerationTestTags.reason(ReportReason.FAKE_SIGHTING)).performClick()
    node(ModerationTestTags.REPORT_SEND).assertIsEnabled().performClick()

    assertEquals(listOf(ReportReason.FAKE_SIGHTING), reports)
    node(ModerationTestTags.REPORT_DIALOG).assertDoesNotExist()
  }

  @Test
  fun report_cancelSendsNothing() {
    show(AlertDetailUiState(alert = ALERT))

    node(AlertDetailTestTags.REPORT_OWNER).performScrollTo().performClick()
    node(ModerationTestTags.reason(ReportReason.SPAM)).performClick()
    node(ModerationTestTags.REPORT_CANCEL).performClick()

    assertTrue(reports.isEmpty())
    node(ModerationTestTags.REPORT_DIALOG).assertDoesNotExist()
  }

  @Test
  fun reportedAlert_cannotBeReportedAgain() {
    show(AlertDetailUiState(alert = ALERT, isReported = true))

    node(AlertDetailTestTags.REPORT_OWNER).performScrollTo().assertIsNotEnabled()
  }

  @Test
  fun ownAlert_hasNoBlockNorReport() {
    show(AlertDetailUiState(alert = ALERT, isOwnAlert = true))

    node(AlertDetailTestTags.BLOCK_OWNER).assertDoesNotExist()
    node(AlertDetailTestTags.REPORT_OWNER).assertDoesNotExist()
  }

  @Test
  fun moderationError_isShown() {
    show(AlertDetailUiState(alert = ALERT, moderationErrorMessage = "Couldn't report. Try again."))

    node(AlertDetailTestTags.MODERATION_ERROR)
        .performScrollTo()
        .assertTextEquals("Couldn't report. Try again.")
  }

  private companion object {
    val ALERT =
        Alert(
            id = "alert-1",
            petId = "milo",
            ownerId = "owner",
            lastKnownLocation = Location(latitude = 46.52, longitude = 6.57),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Milo",
            petSpecies = Species.CAT,
        )
  }
}
