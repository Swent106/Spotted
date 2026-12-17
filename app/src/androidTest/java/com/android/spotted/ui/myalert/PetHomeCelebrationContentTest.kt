// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.ui.components.AvatarKind
import com.android.spotted.ui.components.DefaultAvatarTestTags
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for [PetHomeCelebrationContent], the full screen shown once the pet is home (#595). */
@RunWith(AndroidJUnit4::class)
class PetHomeCelebrationContentTest {
  private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private var thankTaps = 0
  private var howFoundTaps = 0
  private var skipTaps = 0

  private fun setContent(
      petName: String = "Milo",
      helperCount: Int = 3,
      sex: Sex = Sex.MALE,
      species: Species = Species.CAT,
      darkTheme: Boolean = false,
      showHowFound: Boolean = true,
  ) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        PetHomeCelebrationContent(
            petName = petName,
            photoUrl = null,
            species = species,
            sex = sex,
            helperCount = helperCount,
            onThankHelpers = { thankTaps++ },
            onHowFound = { howFoundTaps++ },
            onSkip = { skipTaps++ },
            showHowFound = showHowFound,
        )
      }
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  private fun assertTaps(thank: Int, howFound: Int, skip: Int) {
    assertEquals("thank taps", thank, thankTaps)
    assertEquals("how found taps", howFound, howFoundTaps)
    assertEquals("skip taps", skip, skipTaps)
  }

  @Test
  fun showsEveryPartOfTheFigma() {
    setContent()

    node(MyAlertScreenTestTags.FOUND_SCREEN).assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_CONFETTI).assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_PHOTO).assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_CHIP).assertTextEquals("Home safe · alert closed")
    node(MyAlertScreenTestTags.FOUND_TITLE).assertTextEquals("Milo is home!")
    node(MyAlertScreenTestTags.FOUND_MESSAGE)
        .assertTextEquals(petHomeMessage(helperCount = 3, sex = Sex.MALE, resources = resources))
    node(MyAlertScreenTestTags.FOUND_THANK_HELPERS).assertIsDisplayed()
    composeTestRule
        .onNodeWithText("How was Milo found?", useUnmergedTree = true)
        .assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_SKIP).assertIsDisplayed()
    assertTaps(thank = 0, howFound = 0, skip = 0)
  }

  @Test
  fun thankYourHelpers_callsOnlyItsCallback() {
    setContent()

    node(MyAlertScreenTestTags.FOUND_THANK_HELPERS).performClick()

    assertTaps(thank = 1, howFound = 0, skip = 0)
  }

  @Test
  fun detailsAlreadySaved_hidesHowWasItFound_andKeepsTheOtherActions() {
    setContent(showHowFound = false)

    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).assertDoesNotExist()
    node(MyAlertScreenTestTags.FOUND_THANK_HELPERS).assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_SKIP).assertIsDisplayed()
  }

  @Test
  fun howWasItFound_callsOnlyItsCallback() {
    setContent()

    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).performClick()

    assertTaps(thank = 0, howFound = 1, skip = 0)
  }

  @Test
  fun skipForNow_callsOnlyItsCallback() {
    setContent()

    node(MyAlertScreenTestTags.FOUND_SKIP).performClick()

    assertTaps(thank = 0, howFound = 0, skip = 1)
  }

  @Test
  fun systemBack_closesLikeSkip() {
    setContent()

    composeTestRule.runOnUiThread {
      composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()

    assertTaps(thank = 0, howFound = 0, skip = 1)
  }

  @Test
  fun noHelper_hidesThankYourHelpers_andTheOtherTwoStillWork() {
    setContent(helperCount = 0)

    node(MyAlertScreenTestTags.FOUND_THANK_HELPERS).assertDoesNotExist()
    node(MyAlertScreenTestTags.FOUND_MESSAGE)
        .assertTextEquals(petHomeMessage(helperCount = 0, sex = Sex.MALE, resources = resources))

    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).performClick()
    node(MyAlertScreenTestTags.FOUND_SKIP).performClick()
    assertTaps(thank = 0, howFound = 1, skip = 1)
  }

  @Test
  fun oneHelper_femalePet_saysOneNeighbourAndHer() {
    setContent(petName = "Luna", helperCount = 1, sex = Sex.FEMALE)

    node(MyAlertScreenTestTags.FOUND_TITLE).assertTextEquals("Luna is home!")
    node(MyAlertScreenTestTags.FOUND_MESSAGE)
        .assertTextEquals(petHomeMessage(helperCount = 1, sex = Sex.FEMALE, resources = resources))
  }

  @Test
  fun noPhoto_showsTheSpeciesAvatar() {
    setContent(species = Species.DOG)

    node(DefaultAvatarTestTags.illustration(AvatarKind.DOG)).assertIsDisplayed()
  }

  @Test
  fun longNameInDarkTheme_keepsEveryActionOnScreen() {
    val longName = "M".repeat(Pet.MAX_NAME_LENGTH)
    setContent(petName = longName, darkTheme = true)

    node(MyAlertScreenTestTags.FOUND_THANK_HELPERS).assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_SKIP).assertIsDisplayed()
    composeTestRule
        .onNodeWithText("How was $longName found?", useUnmergedTree = true)
        .assertIsDisplayed()

    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).performClick()
    assertTaps(thank = 0, howFound = 1, skip = 0)
  }
}
