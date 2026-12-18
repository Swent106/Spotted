// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.e2e

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.ui.addpets.AddPetsScreenTestTags
import com.android.spotted.ui.home.HomeScreenTestTags
import com.android.spotted.ui.myalert.FoundFormScreenTestTags
import com.android.spotted.ui.myalert.MyAlertScreenTestTags
import com.android.spotted.ui.report.ReportMissingScreenTestTags
import com.android.spotted.utils.EndToEndTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end test of the owner's side, with two users on the Firebase emulators: the owner reports
 * their pet missing, a passerby sees the alert on Home and reports a sighting of it, the owner
 * confirms the sighting in My alert and marks the pet as home ("Milo is home!" first, then the
 * optional found form, #666), and the passerby no longer sees the alert.
 *
 * Users take turns on the device: one signs out, the next signs in with another Google account. The
 * sighting has no photo, since the system photo picker can't be driven by a test.
 */
@RunWith(AndroidJUnit4::class)
class OwnerFlowTest : EndToEndTest() {

  /** Makes this run's pet name unique, on top of the emulators being cleared. */
  private val petName = "Rex ${System.currentTimeMillis().toString(36).takeLast(5)}"

  @Test
  fun ownerReports_passerbySees_ownerConfirms_petHome_alertGone() {
    signInAsNewUser(OWNER, firstName = "Owner")
    addPet(petName)
    val ownerId = currentUid()
    val petId = documents("pets", "ownerId", ownerId).single()[DOCUMENT_ID] as String
    val alertId = reportPetMissing(ownerId, petName)
    // #376: the pet now has an open alert, so it can't be reported missing again.
    assertAlreadyReportedMissing(petId)
    signOut()

    signInAsNewUser(PASSERBY, firstName = "Passerby")
    node(AddPetsScreenTestTags.SKIP_BUTTON).scrollToAndClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should open when the passerby skips adding pets")
    val sightingId = reportSightingOf(alertId, reporterId = currentUid())
    signOut()

    signInAgain(OWNER)
    // #373: the owner's sighting notification isn't asserted here. The notifier only fires for
    // sightings that arrive while the owner is watching, but this turn-based flow creates the
    // sighting before the owner signs back in. It's covered by SightingNotifierViewModelTest and
    // SystemNotifierInstrumentedTest.
    // TODO(#356): once the notifications screen and bell badge land, assert the bell shows a badge
    // of 1 here, open Notifications from the bell, and open My alert from the notification.
    confirmSightingAndCloseAlert(petId, sightingId, ownerId)
    // #376: with the pet home and its alert closed, it can be reported missing again.
    assertReportableAgain(petId)
    signOut()

    signInAgain(PASSERBY)
    waitFor(HomeScreenTestTags.ALERTS_EMPTY, "The passerby should no longer see the closed alert")
    assertFalse(exists(HomeScreenTestTags.alertCard(alertId)))
  }

  // ---------------------------------------- Steps ----------------------------------------

  /** The owner opens My alert from Home, confirms the sighting and says the pet is home. */
  private fun confirmSightingAndCloseAlert(petId: String, sightingId: String, ownerId: String) {
    val card = HomeScreenTestTags.petCard(petId)
    waitUntil("The owner should see their missing pet on Home") {
      runCatching {
            node(HomeScreenTestTags.BODY).performScrollToNode(hasTestTag(card))
            true
          }
          .getOrDefault(false) && showsMissing(petId)
    }
    node(card).scrollToAndClick()
    waitFor(MyAlertScreenTestTags.SCREEN, "The missing pet's card should open My alert")

    val status = MyAlertScreenTestTags.status(sightingId)
    waitFor(MyAlertScreenTestTags.sighting(sightingId), "My alert should list the sighting")
    // The "NE" direction chip is a child of this sighting's row
    waitUntil("My alert should show the sighting went NE") {
      composeTestRule
          .onAllNodes(
              hasText("NE") and
                  hasAnyAncestor(hasTestTag(MyAlertScreenTestTags.sighting(sightingId))),
              useUnmergedTree = true,
          )
          .fetchSemanticsNodes()
          .isNotEmpty()
    }
    assertStatus(status, "New")
    node(MyAlertScreenTestTags.confirm(sightingId)).scrollToAndClick()
    waitUntil("The sighting should show as confirmed") { hasStatus(status, "Confirmed") }

    node(MyAlertScreenTestTags.PET_HOME_BUTTON).scrollToAndClick()
    waitFor(MyAlertScreenTestTags.PET_HOME_DIALOG, "\"My pet is home\" should ask to confirm")
    node(MyAlertScreenTestTags.PET_HOME_CONFIRM).performClick()
    // #666: the celebration comes first, and the alert is already closed
    waitFor(
        MyAlertScreenTestTags.FOUND_SCREEN,
        "\"Milo is home!\" should appear right after confirmation",
    )
    waitUntil("The alert should be closed before any form") {
      documents("alerts", "ownerId", ownerId).single()["status"] == "CLOSED"
    }

    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).performClick()
    waitFor(FoundFormScreenTestTags.SCREEN, "\"How was it found?\" should open the form")
    node(FoundFormScreenTestTags.howChip(FoundHow.APP_SIGHTING)).performScrollTo().performClick()
    node(FoundFormScreenTestTags.SEND).performScrollTo().performClick()
    waitFor(MyAlertScreenTestTags.FOUND_SCREEN, "Send should return to \"Milo is home!\"")
    waitUntil("The details should be saved on the closed alert") {
      val found = documents("alerts", "ownerId", ownerId).single()["found"] as? Map<*, *>
      found?.get("how") == FoundHow.APP_SIGHTING.name
    }
    waitUntil("The form can't be opened a second time") {
      !exists(MyAlertScreenTestTags.FOUND_HOW_FOUND)
    }

    node(MyAlertScreenTestTags.FOUND_SKIP).performClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should show again once the alert is closed")
    waitUntil("The pet's card should no longer be missing") { !showsMissing(petId) }
  }

  /**
   * #376: a pet with an open alert can't be reported missing again. Reopens Report missing, checks
   * the pet is marked "Already reported missing", and that tapping it offers the existing alert
   * (the dialog) instead of selecting it. Leaves Report missing without changing anything.
   */
  private fun assertAlreadyReportedMissing(petId: String) {
    openReportMissing()
    // "Already reported missing" is a child Text of the clickable pet row: match it on the row's
    // merged node, since a descendant test tag is not exposed in the merged tree.
    waitUntil("The missing pet should be marked as already reported") {
      petOptionShows(petId, "Already reported missing")
    }
    node("${ReportMissingScreenTestTags.PET_OPTION_PREFIX}$petId").scrollToAndClick()
    waitFor(
        ReportMissingScreenTestTags.ALREADY_MISSING_DIALOG,
        "Tapping an already-missing pet should offer its existing alert",
    )
    node(ReportMissingScreenTestTags.DISMISS_ALREADY_MISSING_BUTTON).scrollToAndClick()
    node(ReportMissingScreenTestTags.BACK_BUTTON).scrollToAndClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should show again after leaving Report missing")
  }

  /**
   * #376: once the pet is home and its alert is closed, it can be reported missing again. Reopens
   * Report missing and checks the pet is no longer marked as already reported. Leaves without
   * publishing.
   */
  private fun assertReportableAgain(petId: String) {
    openReportMissing()
    waitFor(
        "${ReportMissingScreenTestTags.PET_OPTION_PREFIX}$petId",
        "The pet should be offered again once it is home",
    )
    assertFalse(
        "The pet should no longer be marked as already reported",
        petOptionShows(petId, "Already reported missing"),
    )
    node(ReportMissingScreenTestTags.BACK_BUTTON).scrollToAndClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should show again after leaving Report missing")
  }

  /** Opens Report missing from Home. */
  private fun openReportMissing() {
    node(HomeScreenTestTags.BODY)
        .performScrollToNode(hasTestTag(HomeScreenTestTags.REPORT_MISSING_BUTTON))
    node(HomeScreenTestTags.REPORT_MISSING_BUTTON).scrollToAndClick()
    waitFor(ReportMissingScreenTestTags.SCREEN, "Report missing should open")
  }

  // ---------------------------------------- Helpers ----------------------------------------

  /** Whether the pet row [petId] in Report missing shows [text] (read from its merged node). */
  private fun petOptionShows(petId: String, text: String): Boolean =
      composeTestRule
          .onAllNodes(
              hasTestTag("${ReportMissingScreenTestTags.PET_OPTION_PREFIX}$petId") and hasText(text)
          )
          .fetchSemanticsNodes()
          .isNotEmpty()

  private fun assertStatus(tag: String, label: String) =
      assertEquals("The sighting's status should be \"$label\"", true, hasStatus(tag, label))
}
