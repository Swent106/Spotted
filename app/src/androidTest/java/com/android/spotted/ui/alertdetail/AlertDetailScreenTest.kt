// Portions of this code were generated with the help of GitHub Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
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
import androidx.compose.ui.unit.dp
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
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.ui.components.FullScreenPhotoTestTags
import com.android.spotted.ui.vote.VoteUiState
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
    val atRest = image.unclippedBounds()

    // Pinch out: the photo grows past the screen. Fingers stay on it, whatever the screen size
    image.performTouchInput {
      pinch(
          center - Offset(width * 0.05f, 0f),
          center - Offset(width * 0.4f, 0f),
          center + Offset(width * 0.05f, 0f),
          center + Offset(width * 0.4f, 0f),
      )
    }
    val zoomed = image.unclippedBounds()
    assertTrue("$zoomed should be wider than $atRest", zoomed.width > atRest.width)
    assertTrue("$zoomed should start left of $atRest", zoomed.left < atRest.left)

    // Double tap: back to the whole photo, centred
    image.performTouchInput { doubleClick() }
    assertEquals(atRest, image.unclippedBounds())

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
    composeTestRule.onNodeWithTag(AlertDetailTestTags.MAP).assertIsDisplayed()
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

  // The thumbnail has the first photo's description too: only look in the full screen
  private fun fullScreenPhoto(description: String) =
      composeTestRule.onNode(
          hasTestTag(FullScreenPhotoTestTags.IMAGE) and hasContentDescription(description)
      )

  @Test
  fun severalPhotos_thumbnailShowsTheCount_andOpensThemFullScreenToSwipe() {
    showAlertWithPhotos("fake://1", "fake://2", "fake://3")

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_COUNT).assertTextEquals("3")
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.PHOTO)
        .assertContentDescriptionEquals("Photo of Luna, 1 of 3")
        .performClick()

    val pager = composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.PAGER)
    val position = composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.POSITION)
    fullScreenPhoto("Photo of Luna, 1 of 3").assertIsDisplayed()
    position.assertTextEquals("1 / 3")

    pager.performTouchInput { swipeLeft() }
    fullScreenPhoto("Photo of Luna, 2 of 3").assertIsDisplayed()
    position.assertTextEquals("2 / 3")

    pager.performTouchInput { swipeRight() }
    fullScreenPhoto("Photo of Luna, 1 of 3").assertIsDisplayed()
    position.assertTextEquals("1 / 3")
  }

  @Test
  fun singlePhoto_hasNoCount_andOpensWithoutAPosition() {
    showAlertWithPhotos("fake://1")

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_COUNT).assertDoesNotExist()
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.PHOTO)
        .assertContentDescriptionEquals("Photo of Luna")
        .performClick()

    fullScreenPhoto("Photo of Luna").assertIsDisplayed()
    composeTestRule.onNodeWithTag(FullScreenPhotoTestTags.POSITION).assertDoesNotExist()
  }

  @Test
  fun noPhoto_showsPlaceholderOnly() {
    showAlertWithPhotos()

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_PLACEHOLDER).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO).assertDoesNotExist()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_COUNT).assertDoesNotExist()
  }

  @Test
  fun tappingOpenInMaps_opensTheLastKnownLocation() {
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

    // Named for TalkBack, and the target of the tap
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.OPEN_MAP)
        .assertContentDescriptionEquals(
            InstrumentationRegistry.getInstrumentation()
                .targetContext
                .getString(R.string.alert_detail_open_map_description)
        )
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
        .assertTextEquals("Couldn't prepare the alert link. Please try again.")
  }

  @Test
  fun errorState_showsFailureMessage() {
    composeTestRule.setContent {
      AlertDetailContent(
          state = AlertDetailUiState(errorMessage = AlertDetailViewModel.LOAD_FAILED)
      )
    }

    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.ERROR)
        .assertIsDisplayed()
        .assertTextEquals("Couldn't load the alert. Please try again.")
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

    composeTestRule.runOnIdle {
      state.value = AlertDetailUiState(alert = alert.copy(petSpecies = Species.DOG))
    }
    composeTestRule.onNodeWithText("Dog").assertIsDisplayed()
  }

  @Test
  fun noBehaviorsAndNoAllergies_showOneLineInsteadOfNoneListedTwice() {
    composeTestRule.setContent {
      AlertDetailContent(state = AlertDetailUiState(alert = warningsAlert()))
    }

    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.NO_WARNINGS)
        .performScrollTo()
        .assertTextEquals("No behaviour or allergy to know about")
    composeTestRule.onAllNodesWithText("None listed").assertCountEquals(0)
  }

  @Test
  fun onlyBehaviorsMissing_theLineNamesBehaviors() {
    composeTestRule.setContent {
      AlertDetailContent(
          state = AlertDetailUiState(alert = warningsAlert(allergies = listOf("chicken")))
      )
    }

    composeTestRule.onNodeWithTag("${AlertDetailTestTags.ALLERGY_PREFIX}0").performScrollTo()
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.NO_WARNINGS)
        .performScrollTo()
        .assertTextEquals("No behaviours listed")
    // The new line replaces both old ones, not only the "nothing listed" case
    composeTestRule.onAllNodesWithText("None listed").assertCountEquals(0)
  }

  @Test
  fun onlyAllergiesMissing_theLineNamesAllergies() {
    composeTestRule.setContent {
      AlertDetailContent(
          state =
              AlertDetailUiState(
                  alert = warningsAlert(behaviors = setOf(Behavior.FEARFUL_OF_STRANGERS))
              )
      )
    }

    composeTestRule.onNodeWithTag("${AlertDetailTestTags.BEHAVIOR_PREFIX}0").performScrollTo()
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.NO_WARNINGS)
        .performScrollTo()
        .assertTextEquals("No allergies listed")
    composeTestRule.onAllNodesWithText("None listed").assertCountEquals(0)
  }

  @Test
  fun behaviorsAndAllergiesListed_showNoMissingLine() {
    composeTestRule.setContent {
      AlertDetailContent(
          state =
              AlertDetailUiState(
                  alert =
                      warningsAlert(
                          behaviors = setOf(Behavior.FEARFUL_OF_STRANGERS),
                          // Capitalised, so the sentence checks it is lowercased
                          allergies = listOf("Chicken"),
                      )
              )
      )
    }

    composeTestRule.onNodeWithTag("${AlertDetailTestTags.ALLERGY_PREFIX}0").performScrollTo()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.NO_WARNINGS).assertDoesNotExist()
    // The texts this PR moved to strings.xml still get their arguments
    composeTestRule.onNodeWithText("IF YOU FIND MILO").assertExists()
    composeTestRule
        .onNodeWithText("Please don't give this pet food containing chicken.")
        .assertExists()
  }

  private fun warningsAlert(
      behaviors: Set<Behavior> = emptySet(),
      allergies: List<String> = emptyList(),
  ) =
      Alert(
          id = "alert-warnings",
          petId = "pet-warnings",
          ownerId = "owner-1",
          lastKnownLocation = Location(46.5, 6.6),
          lostAtMillis = 1_700_000_000_000L,
          petName = "Milo",
          petSpecies = Species.CAT,
          petBehaviors = behaviors,
          petAllergies = allergies,
      )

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

    // Figma 07: one line under the name
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.SPECIES)
        .assertIsDisplayed()
        .assertTextEquals("Dog · 1 year · Male · Large")

    composeTestRule.runOnIdle { state.value = AlertDetailUiState(alert = lostDog, ageYears = 0) }
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.SPECIES)
        .assertTextEquals("Dog · Under 1 year · Male · Large")

    // Only the known details are kept, without an empty "·"
    composeTestRule.runOnIdle {
      state.value = AlertDetailUiState(alert = lostDog.copy(petSex = Sex.UNKNOWN), ageYears = 3)
    }
    composeTestRule
        .onNodeWithTag(AlertDetailTestTags.SPECIES)
        .assertTextEquals("Dog · 3 years · Large")

    // An alert published before these details were copied: only the species
    composeTestRule.runOnIdle {
      state.value =
          AlertDetailUiState(alert = lostDog.copy(petSex = Sex.UNKNOWN, petSize = PetSize.UNKNOWN))
    }
    composeTestRule.onNodeWithTag(AlertDetailTestTags.SPECIES).assertTextEquals("Dog")
  }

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

  // Figma 07: map first (#591)

  private fun milo(likelyArea: LikelyArea? = AREA, places: Map<String, String> = PLACES) =
      AlertDetailUiState(
          alert =
              Alert(
                  id = "alert-milo",
                  petId = "pet-milo",
                  ownerId = "owner-1",
                  lastKnownLocation = Location(46.1850, 6.1600),
                  lostAtMillis = NOW - 2 * 60 * MINUTE,
                  petName = "Milo",
                  petSpecies = Species.CAT,
                  petPhotoUrls = listOf("https://example.com/milo.jpg"),
              ),
          sightings = listOf(NEWEST, OLDEST),
          sightingPlaces = places,
          likelyArea = likelyArea,
      )

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  /**
   * Where the node is drawn, zoom included, without being cut at the screen's edge: the pager clips
   * its pages, so `boundsInRoot` of a zoomed photo is never wider than the screen.
   */
  private fun SemanticsNodeInteraction.unclippedBounds(): Rect {
    val coordinates = fetchSemanticsNode().layoutInfo.coordinates
    return coordinates.findRootCoordinates().localBoundingBoxOf(coordinates, clipBounds = false)
  }

  @Test
  fun mapFirst_showsTheMapThePhotoASightingWithItsPlace_andReportASighting() {
    var reported = false
    composeTestRule.setContent {
      AlertDetailContent(state = milo(), onReportSighting = { reported = true })
    }

    node(AlertDetailTestTags.MAP).assertIsDisplayed()
    node(AlertDetailTestTags.PHOTO).assertIsDisplayed()
    node(AlertDetailTestTags.sightingPlace(NEWEST.id))
        .performScrollTo()
        .assertTextEquals("20 min ago · Veyrier, Geneva")
    composeTestRule.onNodeWithText("Report a sighting").assertIsDisplayed().performClick()
    assertTrue(reported)
  }

  @Test
  fun sightings_areNumberedFromTheOldest_andShowTheirCoordinatesUntilTheirPlaceIsNamed() {
    val state = mutableStateOf(milo(places = emptyMap()))
    composeTestRule.setContent { AlertDetailContent(state = state.value) }

    node(AlertDetailTestTags.sightingNumber(NEWEST.id)).performScrollTo().assertTextEquals("2")
    node(AlertDetailTestTags.sightingNumber(OLDEST.id)).assertTextEquals("1")
    node(AlertDetailTestTags.sightingPlace(NEWEST.id))
        .assertTextEquals("20 min ago · 46.1820, 6.1650")

    composeTestRule.runOnIdle { state.value = milo() }
    node(AlertDetailTestTags.sightingPlace(NEWEST.id))
        .assertTextEquals("20 min ago · Veyrier, Geneva")
  }

  @Test
  fun eachSighting_showsNewOrConfirmed_unlessTheUserCanFlagIt() {
    val votes = mutableStateOf(emptyMap<String, VoteUiState>())
    composeTestRule.setContent { AlertDetailContent(state = milo(), voteStates = votes.value) }

    node(AlertDetailTestTags.sightingStatus(NEWEST.id)).performScrollTo().assertTextEquals("New")
    node(AlertDetailTestTags.sightingStatus(OLDEST.id)).assertTextEquals("Confirmed")

    // Figma 07b: the vote chip takes the place of the status
    composeTestRule.runOnIdle {
      votes.value =
          mapOf(
              NEWEST.id to VoteUiState(canVote = true, isLoading = false),
              OLDEST.id to VoteUiState(alreadyVoted = true, isLoading = false),
          )
    }
    // Scrolled to: on a small screen (as on CI), the sightings are below the fold
    node(AlertDetailTestTags.vote(NEWEST.id)).performScrollTo().assertIsDisplayed()
    node(AlertDetailTestTags.flagged(OLDEST.id)).performScrollTo().assertIsDisplayed()
    node(AlertDetailTestTags.sightingStatus(NEWEST.id)).assertDoesNotExist()
    node(AlertDetailTestTags.sightingStatus(OLDEST.id)).assertDoesNotExist()
  }

  @Test
  fun theLikelyArea_hasItsLegendAndItsSentence_whichAreGoneWithoutIt() {
    val state = mutableStateOf(milo())
    composeTestRule.setContent { AlertDetailContent(state = state.value) }

    node(AlertDetailTestTags.LIKELY_AREA_LEGEND)
        .assertIsDisplayed()
        .assertTextEquals("Most likely area · 400 m")
    node(AlertDetailTestTags.LIKELY_AREA_TEXT)
        .performScrollTo()
        .assertTextEquals("Most likely still inside the marked area, based on 1 sighting.")

    // The plural: 3 confirmed sightings
    val confirmed = (1..3).map { OLDEST.copy(id = "confirmed-$it") }
    composeTestRule.runOnIdle { state.value = milo().copy(sightings = confirmed) }
    node(AlertDetailTestTags.LIKELY_AREA_TEXT)
        .performScrollTo()
        .assertTextEquals("Most likely still inside the marked area, based on 3 sightings.")

    composeTestRule.runOnIdle { state.value = milo(likelyArea = null) }
    node(AlertDetailTestTags.LIKELY_AREA_LEGEND).assertDoesNotExist()
    node(AlertDetailTestTags.LIKELY_AREA_TEXT).assertDoesNotExist()
  }

  @Test
  fun inLandscape_theSheetIsBesideTheMap_withThePetAndReportWithoutScrolling() {
    // Wider than tall, and small enough to fit on the test phone held upright
    composeTestRule.setContent {
      Box(Modifier.requiredSize(400.dp, 280.dp)) { AlertDetailContent(state = milo()) }
    }

    val map = node(AlertDetailTestTags.MAP).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val name = node(AlertDetailTestTags.NAME).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    composeTestRule.onNodeWithText("Report a sighting").assertIsDisplayed()
    // Beside, not under: the map takes the full height
    assertTrue("The pet's name is over the map", name.left >= map.right)
    assertEquals(
        map.height,
        node(AlertDetailTestTags.SCREEN).fetchSemanticsNode().boundsInRoot.height,
    )
  }

  @Test
  fun aDeletedAlert_saysSo_andGoBackLeaves() {
    // Figma 07d
    var backs = 0
    composeTestRule.setContent {
      AlertDetailContent(state = AlertDetailUiState(notFound = true), onBack = { backs++ })
    }

    node(AlertDetailTestTags.NOT_FOUND).assertTextEquals("This alert is no longer available")
    composeTestRule
        .onNodeWithText("Its owner deleted it. Thanks for wanting to help!")
        .assertIsDisplayed()
    node(AlertDetailTestTags.NOT_FOUND_BACK).performClick()
    node(AlertDetailTestTags.BACK).performClick()
    assertEquals(2, backs)
  }

  private companion object {
    const val MINUTE = 60_000L
    val NOW = System.currentTimeMillis()
    // Half a minute more, so the minute shown can't change during the test
    val NEWEST =
        Sighting(
            "newest",
            "r1",
            Location(46.1820, 6.1650),
            NOW - 20 * MINUTE - MINUTE / 2,
            Species.CAT,
        )
    val OLDEST =
        NEWEST.copy(
            id = "oldest",
            location = Location(46.1890, 6.1580),
            seenAtMillis = NOW - 70 * MINUTE,
            status = SightingStatus.CONFIRMED,
        )
    val PLACES = mapOf(NEWEST.id to "Veyrier, Geneva", OLDEST.id to "Peschier, Geneva")
    val AREA = LikelyArea(Location(46.1860, 6.1610), 400.0)
  }
}
