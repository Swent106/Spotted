// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.ui.addpets.AddPetsScreenTestTags
import com.android.spotted.ui.home.HomeScreenTestTags
import com.android.spotted.ui.myalert.MyAlertScreenTestTags
import com.android.spotted.ui.notifications.NotificationsScreenTestTags
import com.android.spotted.ui.profile.HelperProfileTestTags
import com.android.spotted.utils.EndToEndTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end test of the community side (epic E2, Trust & community), with two users on the
 * Firebase emulators: a passerby reports two sightings on an owner's alert, the owner finds them in
 * Notifications from the bell, confirms one and dismisses the other, and the passerby's trust then
 * counts the confirmed sighting as judged.
 *
 * Users take turns on the device, as in [OwnerFlowTest]. A dismissed sighting doesn't change the
 * reporter's trust, so only the confirmed one is judged.
 */
@RunWith(AndroidJUnit4::class)
class CommunityFlowTest : EndToEndTest() {

  /** Makes this run's pet name unique, on top of the emulators being cleared. */
  private val petName = "Milo ${System.currentTimeMillis().toString(36).takeLast(5)}"

  @Test
  fun passerbyReports_ownerReviewsFromNotifications_passerbyTrustCountsIt() {
    signInAsNewUser(OWNER, firstName = "Owner")
    addPet(petName)
    val alertId = reportPetMissing(currentUid(), petName)
    signOut()

    signInAsNewUser(PASSERBY, firstName = "Passerby")
    node(AddPetsScreenTestTags.SKIP_BUTTON).scrollToAndClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should open when the passerby skips adding pets")
    assertJudgedSightings("Based on 0 judged sightings")
    val passerbyId = currentUid()
    val confirmedId = reportSightingOf(alertId, reporterId = passerbyId)
    val dismissedId = reportSightingOf(alertId, reporterId = passerbyId)
    signOut()

    signInAgain(OWNER)
    reviewBothFromNotifications(confirmedId = confirmedId, dismissedId = dismissedId)
    signOut()

    signInAgain(PASSERBY)
    assertJudgedSightings("Based on 1 judged sighting")
  }

  // ---------------------------------------- Steps ----------------------------------------

  /**
   * The owner sees both sightings counted on the bell and listed in Notifications, opens My alert
   * from one of them, confirms [confirmedId] and dismisses [dismissedId]. Back in Notifications
   * nothing is left to review, and the bell has no badge any more.
   */
  private fun reviewBothFromNotifications(confirmedId: String, dismissedId: String) {
    waitUntil("The bell should count the 2 sightings waiting for review") { badgeShows("2") }
    node(HomeScreenTestTags.NOTIFICATIONS_BUTTON).performClick()
    waitFor(NotificationsScreenTestTags.item(confirmedId), "Notifications should list sighting 1")
    waitFor(NotificationsScreenTestTags.item(dismissedId), "Notifications should list sighting 2")

    node(NotificationsScreenTestTags.item(confirmedId)).scrollToAndClick()
    waitFor(MyAlertScreenTestTags.SCREEN, "A notification should open My alert")
    review(confirmedId, MyAlertScreenTestTags.confirm(confirmedId), "Confirmed")
    review(dismissedId, MyAlertScreenTestTags.dismiss(dismissedId), "Dismissed")

    // The back button sits on the map, at the top of the list that scrolled to the sightings
    node(MyAlertScreenTestTags.BACK_BUTTON).scrollToAndClick()
    waitFor(
        NotificationsScreenTestTags.EMPTY,
        "Notifications should be empty once both sightings are reviewed",
    )
    node(NotificationsScreenTestTags.BACK_BUTTON).performClick()
    waitFor(HomeScreenTestTags.SCREEN, "Back from Notifications should show Home")
    waitUntil("The bell should have no badge once nothing is left to review") {
      !hasUnmergedNode(HomeScreenTestTags.NOTIFICATIONS_BADGE)
    }
  }

  /** In My alert, taps [action] on the sighting [sightingId] and waits for its status [label]. */
  private fun review(sightingId: String, action: String, label: String) {
    val status = MyAlertScreenTestTags.status(sightingId)
    val card = MyAlertScreenTestTags.sighting(sightingId)
    waitUntil("My alert should list the sighting") { exists(card) }
    // The second card can be below the screen on small CI emulators
    node(card).performScrollTo().assertIsDisplayed()
    waitUntil("The sighting should be new before it is reviewed") { hasStatus(status, "New") }
    node(action).scrollToAndClick()
    waitUntil("The sighting should show as $label") { hasStatus(status, label) }
  }

  /** Opens the Profile tab and checks how many of the user's sightings their trust is based on. */
  private fun assertJudgedSightings(text: String) {
    node(HomeScreenTestTags.TAB_PROFILE).performClick()
    waitFor(HelperProfileTestTags.SCREEN, "The Profile tab should open the profile")
    waitUntil("The profile's trust should say \"$text\"") {
      hasUnmergedNode(HelperProfileTestTags.TRUST_JUDGED, text)
    }
    node(HomeScreenTestTags.TAB_HOME).performClick()
    waitFor(HomeScreenTestTags.SCREEN, "The Home tab should open Home")
  }

  // ---------------------------------------- Helpers ----------------------------------------

  /** The badge is drawn inside the bell button, so it is looked up in the unmerged tree. */
  private fun badgeShows(count: String): Boolean =
      hasUnmergedNode(HomeScreenTestTags.NOTIFICATIONS_BADGE, count)

  /** Whether a node tagged [tag] exists in the unmerged tree, showing [text] when one is given. */
  private fun hasUnmergedNode(tag: String, text: String? = null): Boolean {
    val matcher = if (text == null) hasTestTag(tag) else hasTestTag(tag) and hasText(text)
    return composeTestRule
        .onAllNodes(matcher, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()
  }
}
