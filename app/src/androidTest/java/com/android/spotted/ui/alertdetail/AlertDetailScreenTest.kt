// Portions of this code were generated with the help of GitHub Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildAt
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.LossCause
import com.android.spotted.model.alert.LossEnvironment
import com.android.spotted.ui.components.FullScreenPhotoTestTags
import com.android.spotted.ui.components.PetDetailsChipsTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlertDetailScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun tappingThePhoto_opensItFullScreen_withZoom_andClosesIt() {
    val alert = photoAlert(petPhotoUrl = "https://example.com/luna.jpg")
    composeTestRule.setContent { AlertDetailContent(state = AlertDetailUiState(alert = alert)) }

    composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.SCREEN).assertDoesNotExist()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO).performClick()
    composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.SCREEN).assertIsDisplayed()

    val image = composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.IMAGE)
    val atRest = image.fetchSemanticsNode().boundsInRoot

    // Pinch out: the photo grows past the screen
    image.performTouchInput {
      pinch(
          center - Offset(10f, 0f),
          center - Offset(200f, 0f),
          center + Offset(10f, 0f),
          center + Offset(200f, 0f),
      )
    }
    val zoomed = image.fetchSemanticsNode().boundsInRoot
    assertTrue("$zoomed should be wider than $atRest", zoomed.width > atRest.width)
    assertTrue("$zoomed should start left of $atRest", zoomed.left < atRest.left)

    // Double tap: back to the whole photo, centred
    image.performTouchInput { doubleClick() }
    assertEquals(atRest, image.fetchSemanticsNode().boundsInRoot)

    composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.CLOSE).performClick()
    composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.SCREEN).assertDoesNotExist()
  }

  @Test
  fun withoutPhoto_thePlaceholderOpensNothing() {
    composeTestRule.setContent {
      AlertDetailContent(state = AlertDetailUiState(alert = photoAlert(petPhotoUrl = null)))
    }

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_PLACEHOLDER).performClick()
    composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.SCREEN).assertDoesNotExist()
  }

  private fun photoAlert(petPhotoUrl: String?) =
      Alert(
          id = "alert-photo",
          petId = "pet-photo",
          ownerId = "owner-1",
          lastKnownLocation = Location(46.5197, 6.6323),
          lostAtMillis = 1_700_000_000_000L,
          petName = "Luna",
          petSpecies = Species.CAT,
          petPhotoUrls = listOfNotNull(petPhotoUrl),
      )

  @Test
  fun openAlert_showsPetDetailsHighlightedNeedsAndReportAction() {
    var reportClicked = false
    var shareClicked = false
    val alert =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5197, 6.6323),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Luna",
            petSpecies = Species.CAT,
            petPhotoUrls = listOf("https://example.com/luna.jpg"),
            petAllergies = listOf("chicken"),
            petBehaviors = Behavior.entries.toSet(),
        )

    composeTestRule.setContent {
      AlertDetailContent(
          state = AlertDetailUiState(alert = alert),
          onReportSighting = { reportClicked = true },
          onShare = { shareClicked = true },
      )
    }

    composeTestRule.onNodeWithTag(AlertDetailTestTags.SCREEN).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.NAME).assertTextEquals("Luna")
    composeTestRule.onNodeWithTag(AlertDetailTestTags.SPECIES).assertTextEquals("Cat")
    composeTestRule.onNodeWithTag(AlertDetailTestTags.LOST_AT).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.MAP).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.LOCATION).assertTextEquals("46.5197, 6.6323")
    composeTestRule
        .onNodeWithTag("${AlertDetailTestTags.ALLERGY_PREFIX}0")
        .performScrollTo()
        .assertTextEquals("Chicken")
    composeTestRule
        .onNodeWithTag("${AlertDetailTestTags.BEHAVIOR_PREFIX}0")
        .performScrollTo()
        .assertTextEquals("Doesn't like being touched")
    composeTestRule
        .onNodeWithTag("${AlertDetailTestTags.BEHAVIOR_PREFIX}1")
        .performScrollTo()
        .assertTextEquals("Fearful of strangers")
    composeTestRule
        .onNodeWithTag("${AlertDetailTestTags.BEHAVIOR_PREFIX}2")
        .performScrollTo()
        .assertTextEquals("Reactive to other animals")
    composeTestRule
        .onNodeWithTag("${AlertDetailTestTags.BEHAVIOR_PREFIX}3")
        .performScrollTo()
        .assertTextEquals("Stressed in crowds")

    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.REPORT_SIGHTING)
        .assertIsDisplayed()
        .performClick()
    assertTrue(reportClicked)
    composeTestRule.onNodeWithTag(AlertDetailTestTags.SHARE).assertIsDisplayed().performClick()
    assertTrue(shareClicked)
  }

  private fun showAlertWithPhotos(vararg photoUrls: String) {
    val alert =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5, 6.6),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Luna",
            petSpecies = Species.CAT,
            petPhotoUrls = photoUrls.toList(),
        )
    composeTestRule.setContent { AlertDetailContent(state = AlertDetailUiState(alert = alert)) }
  }

  private fun photo(page: Int) =
      composeTestRule.onNodeWithTag("${AlertDetailTestTags.PHOTO_PREFIX}$page")

  @Test
  fun photoSlider_swipeLeftThenRight_showsSecondPhotoThenFirst() {
    showAlertWithPhotos("fake://1", "fake://2", "fake://3")
    val slider = composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO)

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_DOTS).assertIsDisplayed()
    photo(0).assertIsDisplayed().assertContentDescriptionEquals("Photo of Luna, 1 of 3")

    slider.performTouchInput { swipeLeft() }
    photo(1).assertIsDisplayed().assertContentDescriptionEquals("Photo of Luna, 2 of 3")
    photo(0).assertIsNotDisplayed()

    slider.performTouchInput { swipeRight() }
    photo(0).assertIsDisplayed()
  }

  @Test
  fun photoSlider_tappingTheSecondPhoto_opensItFullScreen() {
    showAlertWithPhotos("fake://1", "fake://2", "fake://3")

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO).performTouchInput { swipeLeft() }
    photo(1).performClick()

    composeTestRule
        .onNodeWithTag(FullScreenPhotoTestTags.IMAGE)
        .assertContentDescriptionEquals("Photo of Luna, 2 of 3")
  }

  @Test
  fun photoSlider_singlePhoto_hidesDots() {
    showAlertWithPhotos("fake://1")

    photo(0).assertIsDisplayed().assertContentDescriptionEquals("Photo of Luna")
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_DOTS).assertDoesNotExist()
  }

  @Test
  fun photoSlider_noPhoto_showsPlaceholderOnly() {
    showAlertWithPhotos()

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_PLACEHOLDER).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO).assertDoesNotExist()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_DOTS).assertDoesNotExist()
  }

  @Test
  fun tappingTheLastSeenMap_opensTheLastKnownLocation() {
    var opened: Location? = null
    val alert =
        Alert(
            id = "alert-map",
            petId = "pet-1",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5197, 6.6323),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Luna",
            petSpecies = Species.CAT,
        )

    composeTestRule.setContent {
      AlertDetailContent(
          state = AlertDetailUiState(alert = alert),
          onOpenLocation = { opened = it },
      )
    }

    composeTestRule.onNodeWithTag(AlertDetailTestTags.MAP).performScrollTo()
    // Named for TalkBack, and the target of the tap
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.OPEN_MAP)
        .assertContentDescriptionEquals(OPEN_MAP_DESCRIPTION)
        .assertHasClickAction()
        .performClick()

    assertEquals(Location(46.5197, 6.6323), opened)
  }

  @Test
  fun closedAlert_showsFoundMessageAndHidesReportAction() {
    var shareClicked = false
    val alert =
        Alert(
            id = "alert-closed",
            petId = "pet-milo",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5197, 6.6323),
            lostAtMillis = 1_700_000_000_000L,
            closedAtMillis = 1_700_000_100_000L,
            status = AlertStatus.CLOSED,
            petName = "Milo",
            petSpecies = Species.DOG,
        )
    val context = InstrumentationRegistry.getInstrumentation().targetContext

    composeTestRule.setContent {
      AlertDetailContent(
          state = AlertDetailUiState(alert = alert),
          onShare = { shareClicked = true },
      )
    }

    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.FOUND_MESSAGE)
        .assertIsDisplayed()
        .assertTextEquals(context.getString(R.string.alert_detail_found_message, "Milo"))
    composeTestRule.onNodeWithTag(AlertDetailTestTags.REPORT_SIGHTING).assertDoesNotExist()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.SHARE).assertIsDisplayed().performClick()
    assertTrue(shareClicked)
  }

  @Test
  fun shareError_isShownUnderAlertActions() {
    val alert =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5, 6.6),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Luna",
            petSpecies = Species.CAT,
        )

    composeTestRule.setContent {
      AlertDetailContent(
          state =
              AlertDetailUiState(
                  alert = alert,
                  shareErrorMessage = AlertDetailViewModel.SHARE_FAILED,
              )
      )
    }

    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.ERROR)
        .assertIsDisplayed()
        .assertTextEquals(AlertDetailViewModel.SHARE_FAILED)
  }

  @Test
  fun errorState_showsFailureMessage() {
    composeTestRule.setContent {
      AlertDetailContent(state = AlertDetailUiState(errorMessage = "Couldn't load the alert."))
    }

    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.ERROR)
        .assertIsDisplayed()
        .assertTextEquals("Couldn't load the alert.")
  }

  @Test
  fun loadingAndNotFoundStates_showTheirMessages() {
    val state = mutableStateOf(AlertDetailUiState(isLoading = true))
    composeTestRule.setContent { AlertDetailContent(state = state.value) }
    composeTestRule.onNodeWithTag(AlertDetailTestTags.LOADING).assertIsDisplayed()

    composeTestRule.runOnIdle { state.value = AlertDetailUiState() }
    composeTestRule.onNodeWithTag(AlertDetailTestTags.LOADING).assertIsDisplayed()

    composeTestRule.runOnIdle { state.value = AlertDetailUiState(notFound = true) }
    composeTestRule.onNodeWithTag(AlertDetailTestTags.NOT_FOUND).assertIsDisplayed()
  }

  @Test
  fun missingPhotoAndPetNotes_showPlaceholders() {
    val alert =
        Alert(
            id = "alert-2",
            petId = "pet-2",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5, 6.6),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Milo",
            petSpecies = Species.OTHER,
        )

    val state = mutableStateOf(AlertDetailUiState(alert = alert))
    composeTestRule.setContent { AlertDetailContent(state = state.value) }

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_PLACEHOLDER).assertIsDisplayed()
    composeTestRule.onNodeWithText("Other").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("None listed").assertCountEquals(2)

    composeTestRule.runOnIdle {
      state.value = AlertDetailUiState(alert = alert.copy(petSpecies = Species.DOG))
    }
    composeTestRule.onNodeWithText("Dog").assertIsDisplayed()
  }

  @Test
  fun distance_isShownOnlyWhenKnown() {
    val alert =
        Alert(
            id = "alert-3",
            petId = "pet-3",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5, 6.6),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Nala",
            petSpecies = Species.DOG,
        )
    val state = mutableStateOf(AlertDetailUiState(alert = alert, distanceText = "600 m away"))
    composeTestRule.setContent { AlertDetailContent(state = state.value) }

    composeTestRule.onNodeWithTag(AlertDetailTestTags.DISTANCE).assertTextEquals("600 m away")

    composeTestRule.runOnIdle { state.value = AlertDetailUiState(alert = alert) }
    composeTestRule.onNodeWithTag(AlertDetailTestTags.DISTANCE).assertDoesNotExist()
  }

  @Test
  fun ageSexAndSize_copiedOnTheAlert_areShownUnderTheName_andHiddenWhenUnknown() {
    val lostDog =
        Alert(
            id = "alert-4",
            petId = "pet-4",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5, 6.6),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Rex",
            petSpecies = Species.DOG,
            petSex = Sex.MALE,
            petSize = PetSize.LARGE,
        )
    val state = mutableStateOf(AlertDetailUiState(alert = lostDog, ageYears = 1))
    composeTestRule.setContent { AlertDetailContent(state = state.value) }

    detail(PetDetailsChipsTestTags::age).assertTextEquals("1 year")
    detail(PetDetailsChipsTestTags::sex).assertTextEquals("Male")
    detail(PetDetailsChipsTestTags::size).assertTextEquals("Large")

    // An alert published before these details were copied: nothing to show
    composeTestRule.runOnIdle {
      state.value =
          AlertDetailUiState(alert = lostDog.copy(petSex = Sex.UNKNOWN, petSize = PetSize.UNKNOWN))
    }
    detail(PetDetailsChipsTestTags::age).assertDoesNotExist()
    detail(PetDetailsChipsTestTags::sex).assertDoesNotExist()
    detail(PetDetailsChipsTestTags::size).assertDoesNotExist()
  }

  private fun detail(tag: (String) -> String) =
      composeTestRule.onNodeWithTag(tag(AlertDetailTestTags.DETAILS_PREFIX))

  @Test
  fun lossSummary_bothKnown_showsTwoChips() {
    showLoss(LossCause.DURING_A_WALK, LossEnvironment.SUBURB)

    val chips = composeTestRule.onNodeWithTag(AlertDetailTestTags.LOSS_SUMMARY)
    chips.assertIsDisplayed()
    chips.onChildren().assertCountEquals(2)
    chips.onChildAt(0).assertTextEquals("Lost during a walk")
    chips.onChildAt(1).assertTextEquals("Suburb")
  }

  @Test
  fun lossSummary_oneKnown_showsOnlyThatChip() {
    showLoss(LossCause.UNKNOWN, LossEnvironment.CITY_CENTRE)

    val chips = composeTestRule.onNodeWithTag(AlertDetailTestTags.LOSS_SUMMARY)
    chips.assertIsDisplayed()
    chips.onChildren().assertCountEquals(1)
    chips.onChildAt(0).assertTextEquals("City centre")
  }

  @Test
  fun lossSummary_noneKnown_isHidden() {
    showLoss(LossCause.UNKNOWN, LossEnvironment.UNKNOWN)

    composeTestRule.onNodeWithTag(AlertDetailTestTags.LOST_AT).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.LOSS_SUMMARY).assertDoesNotExist()
  }

  private fun showLoss(cause: LossCause, environment: LossEnvironment) {
    val alert =
        Alert(
            id = "alert-loss",
            petId = "pet-loss",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.5, 6.6),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Rio",
            petSpecies = Species.DOG,
            lossCause = cause,
            lossEnvironment = environment,
        )
    composeTestRule.setContent { AlertDetailContent(state = AlertDetailUiState(alert = alert)) }
  }
}
