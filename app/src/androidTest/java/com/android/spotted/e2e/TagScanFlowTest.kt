// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.e2e

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.ui.addpets.AddPetsScreenTestTags
import com.android.spotted.ui.home.HomeScreenTestTags
import com.android.spotted.ui.linktag.LinkTagScreenTestTags
import com.android.spotted.ui.petprofile.PetProfileScreenTestTags
import com.android.spotted.ui.scantag.ScanTagScreenTestTags
import com.android.spotted.ui.sighting.ReportSightingScreenTestTags
import com.android.spotted.utils.EndToEndTest
import com.android.spotted.utils.FakeNfc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end test of the pet tag (epic E3, Pet identity), with two users on the Firebase emulators:
 * the owner links a tag to their pet from its profile, then a passerby scans tags. An unknown tag
 * says so; the pet's tag shows the pet, and offers to report a sighting only once the owner has
 * reported the pet missing.
 *
 * Emulators have no NFC: [FakeNfc] writes the tag at once and plays each tap. Users take turns on
 * the device, as in [OwnerFlowTest].
 */
@RunWith(AndroidJUnit4::class)
class TagScanFlowTest : EndToEndTest() {

  /** Makes this run's pet name unique, on top of the emulators being cleared. */
  private val petName = "Luna ${System.currentTimeMillis().toString(36).takeLast(5)}"

  @Test
  fun ownerLinksTag_passerbyScansIt_beforeAndAfterThePetIsReportedMissing() {
    signInAsNewUser(OWNER, firstName = "Owner")
    addPet(petName)
    val ownerId = currentUid()
    val petId = documents("pets", "ownerId", ownerId).single()[DOCUMENT_ID] as String
    val tagId = linkTagTo(petId, ownerId)
    signOut()

    signInAsNewUser(PASSERBY, firstName = "Passerby")
    node(AddPetsScreenTestTags.SKIP_BUTTON).scrollToAndClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should open when the passerby skips adding pets")
    openScanTag()
    scan(UNLINKED_TAG_ID)
    waitFor(ScanTagScreenTestTags.UNKNOWN, "A tag linked to no pet should say so")
    node(ScanTagScreenTestTags.RETRY).scrollToAndClick()
    waitFor(ScanTagScreenTestTags.WAITING, "Scan another tag should wait for a new tag")
    scan(tagId)
    assertShowsPet()
    assertFalse(
        "A pet that isn't lost shouldn't offer to report a sighting",
        exists(ScanTagScreenTestTags.REPORT_SIGHTING),
    )
    leaveScanTag()
    signOut()

    signInAgain(OWNER)
    reportPetMissing(ownerId, petName)
    signOut()

    signInAgain(PASSERBY)
    openScanTag()
    scan(tagId)
    assertShowsPet()
    waitFor(ScanTagScreenTestTags.REPORT_SIGHTING, "A lost pet should offer to report a sighting")
    node(ScanTagScreenTestTags.REPORT_SIGHTING).scrollToAndClick()
    waitFor(ReportSightingScreenTestTags.SCREEN, "\"Report a sighting\" should open the form")
    // The form hides "no match" only when it gets the pet's alert
    node(ReportSightingScreenTestTags.NO_MATCH_OPTION).assertDoesNotExist()
  }

  // ---------------------------------------- Steps ----------------------------------------

  /**
   * The owner opens the pet's profile from Home and links a tag: [FakeNfc] writes it as soon as
   * linking starts. Ends on Home and returns the id of the linked tag.
   */
  private fun linkTagTo(petId: String, ownerId: String): String {
    val card = HomeScreenTestTags.petCard(petId)
    waitUntil("The owner should see their pet on Home") {
      runCatching {
            node(HomeScreenTestTags.BODY).performScrollToNode(hasTestTag(card))
            true
          }
          .getOrDefault(false)
    }
    node(card).scrollToAndClick()
    waitFor(PetProfileScreenTestTags.LINK_TAG_BUTTON, "The pet's card should open its profile")
    node(PetProfileScreenTestTags.LINK_TAG_BUTTON).scrollToAndClick()
    waitFor(LinkTagScreenTestTags.START_BUTTON, "\"Link a tag\" should open the link tag screen")
    node(LinkTagScreenTestTags.START_BUTTON).scrollToAndClick()
    waitFor(LinkTagScreenTestTags.DONE_BUTTON, "The tag should be linked once it is written")
    node(LinkTagScreenTestTags.DONE_BUTTON).scrollToAndClick()
    // The profile is still scrolled to "Link a tag": its back button may be above the screen
    waitUntil("Done should go back to the pet's profile") {
      exists(PetProfileScreenTestTags.BACK_BUTTON)
    }
    node(PetProfileScreenTestTags.BACK_BUTTON).scrollToAndClick()
    waitFor(HomeScreenTestTags.SCREEN, "Back from the pet's profile should show Home")

    // The rules only let the owner list their own tags, so the query filters on the owner
    val tag = documents("petTags", "ownerId", ownerId).single()
    assertEquals("The tag should be linked to the pet", petId, tag["petId"])
    return tag[DOCUMENT_ID] as String
  }

  /** Opens "Scan a pet's tag" from Home. */
  private fun openScanTag() {
    node(HomeScreenTestTags.TAB_HOME).performClick()
    waitFor(HomeScreenTestTags.SCREEN, "The Home tab should open Home")
    node(HomeScreenTestTags.BODY)
        .performScrollToNode(hasTestTag(HomeScreenTestTags.SCAN_TAG_BUTTON))
    node(HomeScreenTestTags.SCAN_TAG_BUTTON).scrollToAndClick()
    waitFor(ScanTagScreenTestTags.SCREEN, "\"Scan a pet's tag\" should open the scan screen")
  }

  /** Holds the tag [tagId] against the phone, once the scan screen is reading tags. */
  private fun scan(tagId: String) {
    waitUntil("The scan screen should be reading tags") { FakeNfc.isReading }
    FakeNfc.tap(tagId)
  }

  /** The scan found the pet: its card shows, with the pet's name. */
  private fun assertShowsPet() {
    waitFor(ScanTagScreenTestTags.FOUND, "Scanning the pet's tag should find the pet")
    waitUntil("The scan should show the pet's name") {
      hasStatus(ScanTagScreenTestTags.PET_NAME, petName)
    }
  }

  private fun leaveScanTag() {
    node(ScanTagScreenTestTags.BACK_BUTTON).performClick()
    waitFor(HomeScreenTestTags.SCREEN, "Back from the scan screen should show Home")
  }

  private companion object {
    /** A well-formed tag id that no pet uses. */
    const val UNLINKED_TAG_ID = "0123456789ABCDEF"
  }
}
