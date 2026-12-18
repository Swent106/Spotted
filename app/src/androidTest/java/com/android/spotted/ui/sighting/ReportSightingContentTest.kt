// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.sighting

import android.Manifest
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.location.LocationRepository
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.sighting.PendingSighting
import com.android.spotted.model.sighting.PendingSightingRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.utils.InMemorySightingRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportSightingContentTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun displaysAllComponents_correctly() {
    val state =
        ReportSightingUiState(
            nearbyAlerts =
                listOf(
                    NearbyAlertOption(
                        alertId = "alert_1",
                        petName = "Milo",
                        species = Species.CAT,
                    ),
                ),
        )

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.SCREEN).assertIsDisplayed()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_AREA).assertIsDisplayed()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_BUTTON).assertIsDisplayed()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.LOCATION_CARD).assertIsDisplayed()
    composeTestRule
        .onNodeWithTag(com.android.spotted.ui.components.MapPickerTestTags.MAP)
        .performScrollTo()
        .assertIsDisplayed()
    composeTestRule
        .onNodeWithTag("${ReportSightingScreenTestTags.PET_OPTION_PREFIX}alert_1")
        .performScrollTo()
        .assertIsDisplayed()
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.NO_MATCH_OPTION)
        .performScrollTo()
        .assertIsDisplayed()

    composeTestRule.onNodeWithText("WHICH PET DID YOU SEE?").performScrollTo().assertIsDisplayed()
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .assertIsDisplayed()
  }

  @Test
  fun onOpening_theOptionalDetailsAreFolded_andTheirRowSitsJustBeforeSend() {
    composeTestRule.setContent { ReportSightingContent(state = ReportSightingUiState()) }

    // Neither the direction nor the chips are there until the row is opened
    composeTestRule.onNodeWithTag("sighting_noIdea").assertDoesNotExist()
    composeTestRule.onNodeWithTag(SightingDetailsSectionTestTags.SECTION).assertDoesNotExist()
    // Both measured at the same scroll position
    val send =
        composeTestRule
            .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
            .performScrollTo()
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
    val row =
        composeTestRule
            .onNodeWithTag(OptionalDetailsSectionTestTags.TOGGLE)
            .getUnclippedBoundsInRoot()
    assertTrue("The details row should be above Send", row.bottom <= send.top)

    composeTestRule.onNodeWithTag(OptionalDetailsSectionTestTags.TOGGLE).performClick()
    composeTestRule.onNodeWithTag("sighting_noIdea").assertExists()
    composeTestRule.onNodeWithTag(SightingDetailsSectionTestTags.SECTION).assertExists()
  }

  @Test
  fun tappingMap_setsManualLocationWithoutGpsPermission() {
    var selectedLocation: Location? = null
    var gpsRequested = false
    composeTestRule.setContent {
      ReportSightingContent(
          state = ReportSightingUiState(),
          onLocationClick = { gpsRequested = true },
          onLocationSelected = { selectedLocation = it },
      )
    }

    composeTestRule
        .onNodeWithTag(com.android.spotted.ui.components.MapPickerTestTags.MAP)
        .performScrollTo()
        .performClick()
    composeTestRule.waitUntil(TIMEOUT_MILLIS) { selectedLocation != null }

    // The place comes from the map alone: the GPS (and its permission) is never asked for
    assertFalse("Tapping the map should not ask for the GPS", gpsRequested)
    val location = selectedLocation ?: error("Map tap did not report a location")
    assertEquals(
        com.android.spotted.ui.components.DefaultMapCenter.latitude,
        location.latitude,
        COORDINATE_TOLERANCE,
    )
    assertEquals(
        com.android.spotted.ui.components.DefaultMapCenter.longitude,
        location.longitude,
        COORDINATE_TOLERANCE,
    )
  }

  @Test
  fun alertReport_showsPreselectedPetWithoutSelectionControls() {
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  isAlertPreselected = true,
                  selectedAlertId = "alert_1",
                  nearbyAlerts =
                      listOf(
                          NearbyAlertOption(
                              alertId = "alert_1",
                              petName = "Milo",
                              species = Species.CAT,
                          ),
                      ),
              ),
      )
    }

    composeTestRule.onNodeWithText("WHICH PET DID YOU SEE?").assertDoesNotExist()
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.PRESELECTED_ALERT)
        .performScrollTo()
        .assertIsDisplayed()
    composeTestRule
        .onNode(
            hasText("Milo") and
                hasAnyAncestor(hasTestTag(ReportSightingScreenTestTags.PRESELECTED_ALERT))
        )
        .performScrollTo()
        .assertIsDisplayed()
    composeTestRule
        .onNodeWithTag("${ReportSightingScreenTestTags.PET_OPTION_PREFIX}alert_1")
        .assertDoesNotExist()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.NO_MATCH_OPTION).assertDoesNotExist()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.LOCATION_CARD).assertExists()
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .assertExists()
  }

  @Test
  fun emptyNearbyAlerts_displaysNoMatchesMessageAndNoMatchingOption() {
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  location = Location(46.5, 6.6),
                  isNearbyAlertsLoaded = true,
              )
      )
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.NO_NEARBY_MATCHES)
        .performScrollTo()
        .assertIsDisplayed()
        .assertTextEquals("No missing pet matches nearby")
    composeTestRule.onNodeWithText("No matching alert").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun nearbyAlertsLoading_doesNotShowEmptyMessage() {
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  location = Location(46.5, 6.6),
                  isNearbyAlertsLoaded = false,
              )
      )
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.NO_NEARBY_MATCHES)
        .assertDoesNotExist()
  }

  @Test
  fun directionButtons_andNoIdea_reportTheirDegrees() {
    val selectedDirections = mutableListOf<Double?>()
    composeTestRule.setContent {
      DirectionPickerContent(
          hasCompass = false,
          compassHeadingDegrees = null,
          selectedHeadingDegrees = null,
          onDirectionSelected = selectedDirections::add,
      )
    }

    listOf("n", "ne", "e", "se", "s", "sw", "w", "nw").forEachIndexed { index, label ->
      composeTestRule.onNodeWithTag("sighting_direction_$label").performClick()
      assertEquals(index * 45.0, selectedDirections.last())
    }
    composeTestRule.onNodeWithTag("sighting_noIdea").performClick()
    assertEquals(null, selectedDirections.last())
    composeTestRule.onNodeWithTag("sighting_useCompass").assertDoesNotExist()
  }

  @Test
  fun useCompass_passesTheLiveHeading() {
    var selectedHeading: Double? = null
    composeTestRule.setContent {
      DirectionPickerContent(
          hasCompass = true,
          compassHeadingDegrees = 73.5,
          selectedHeadingDegrees = null,
          onDirectionSelected = { selectedHeading = it },
      )
    }

    composeTestRule.onNodeWithTag("sighting_useCompass").performClick()

    assertEquals(73.5, selectedHeading)
  }

  @Test
  fun submitButton_disabledWhenNoOptionSelected() {
    val state = ReportSightingUiState(location = Location(46.5, 6.6))

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .assertIsNotEnabled()
  }

  @Test
  fun submitButton_enabledWhenOptionAndLocationSelected() {
    val state =
        ReportSightingUiState(
            selectedSpecies = Species.CAT,
            isNoMatchingAlertSelected = true,
            location = Location(46.5, 6.6),
            photoUri = PHOTO,
            photoCheck = PhotoCheck.ANIMAL,
            detectedSpecies = Species.CAT,
        )

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .assertIsEnabled()
  }

  @Test
  fun detectedSpecies_dogOrCatIsNamed() {
    val state =
        ReportSightingUiState(
            photoUri = PHOTO,
            photoCheck = PhotoCheck.ANIMAL,
            detectedSpecies = Species.CAT,
        )

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule.onNodeWithText("Looks like a cat · you can correct this").assertIsDisplayed()
  }

  @Test
  fun detectedSpecies_otherReadsAsAnAnimal() {
    val state =
        ReportSightingUiState(
            photoUri = PHOTO,
            photoCheck = PhotoCheck.ANIMAL,
            detectedSpecies = Species.OTHER,
        )

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithText("Looks like an animal · you can correct this")
        .assertIsDisplayed()
    composeTestRule.onNodeWithText("Looks like a other", substring = true).assertDoesNotExist()
  }

  @Test
  fun loader_displayedWhenSubmitting() {
    val state = ReportSightingUiState(isSubmitting = true)

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.LOADER)
        .performScrollTo()
        .assertIsDisplayed()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_BUTTON).assertIsNotEnabled()
  }

  @Test
  fun errorMessage_displayedWhenPresent() {
    val state =
        ReportSightingUiState(
            errorMessage = ReportSightingMessage.Lines(ReportSightingViewModel.REPORT_FAILED)
        )

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.ERROR_MESSAGE)
        .performScrollTo()
        .assertIsDisplayed()
        .assertTextEquals("Sighting report failed")
  }

  @Test
  fun errorMessage_aRefusedPhoto_showsItsReason() {
    val state =
        ReportSightingUiState(
            errorMessage = ReportSightingMessage.Resource(R.string.photo_too_small)
        )
    val context = InstrumentationRegistry.getInstrumentation().targetContext

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.ERROR_MESSAGE)
        .performScrollTo()
        .assertTextEquals(context.getString(R.string.photo_too_small))
  }

  @Test
  fun photoAndSpeciesTag_displayedWhenPresent() {
    val state =
        ReportSightingUiState(
            photoUri = "file:///fake/photo.jpg",
            detectedSpecies = Species.CAT,
        )

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule.onNodeWithText("Looks like a cat · you can correct this").assertIsDisplayed()
    composeTestRule.onNodeWithText("Gallery").assertIsDisplayed()
  }

  @Test
  fun photoButton_usesSharedPickerAndReturnsTheSelectedUri() {
    val selectedUri = Uri.parse("content://photos/sighting")
    val registry =
        object : ActivityResultRegistry() {
          override fun <I, O> onLaunch(
              requestCode: Int,
              contract: ActivityResultContract<I, O>,
              input: I,
              options: ActivityOptionsCompat?,
          ) {
            @Suppress("UNCHECKED_CAST") dispatchResult(requestCode, selectedUri as O)
          }
        }
    val owner =
        object : ActivityResultRegistryOwner {
          override val activityResultRegistry: ActivityResultRegistry = registry
        }
    var actualUri: Uri? = null

    composeTestRule.setContent {
      CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
        ReportSightingContent(
            state = ReportSightingUiState(),
            onPhotoSelected = { actualUri = it },
        )
      }
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_BUTTON).performClick()
    composeTestRule.waitForIdle()

    assertEquals(selectedUri, actualUri)
  }

  @Test
  fun offlineBanner_displayedWhenOffline() {
    val state = ReportSightingUiState(isOffline = true)

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.OFFLINE_BANNER)
        .performScrollTo()
        .assertIsDisplayed()
    // "You're offline" is said by the app-wide banner only
    composeTestRule.onNodeWithText("You are offline").assertDoesNotExist()
    composeTestRule.onNodeWithText("Saved on your phone, sent when signal is back").assertExists()
  }

  @Test
  fun offlineBanner_hiddenWhenOnline() {
    composeTestRule.setContent { ReportSightingContent(state = ReportSightingUiState()) }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.OFFLINE_BANNER).assertDoesNotExist()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.SAVED_DIALOG).assertDoesNotExist()
  }

  @Test
  fun savedOffline_showsTheConfirmationWithThePetName_overTheOfflineBanner() {
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  isOffline = true,
                  savedOffline = true,
                  selectedAlertId = "alert_1",
                  nearbyAlerts = listOf(NearbyAlertOption("alert_1", "Milo", Species.CAT)),
              )
      )
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.SAVED_DIALOG).assertIsDisplayed()
    composeTestRule.onNodeWithText("Saved on your phone").assertIsDisplayed()
    composeTestRule
        .onNodeWithText(
            "We'll send your sighting of Milo as soon as you're back online. " +
                "You don't need to keep the app open."
        )
        .assertIsDisplayed()
    // As in the Figma, the banner stays under the dialog, and Send can't be pressed again
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.OFFLINE_BANNER).assertExists()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON).assertIsNotEnabled()
  }

  @Test
  fun savedOffline_withoutAnAlert_namesNoPet() {
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  savedOffline = true,
                  isNoMatchingAlertSelected = true,
                  selectedAlertId = "alert_1",
                  nearbyAlerts = listOf(NearbyAlertOption("alert_1", "Milo", Species.CAT)),
              )
      )
    }

    composeTestRule
        .onNodeWithText(
            "We'll send your sighting as soon as you're back online. " +
                "You don't need to keep the app open."
        )
        .assertIsDisplayed()
  }

  @Test
  fun savedOffline_backToHome_callsDone() {
    var done = 0
    composeTestRule.setContent {
      ReportSightingContent(
          state = ReportSightingUiState(savedOffline = true),
          onSavedOfflineDone = { done++ },
      )
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.BACK_HOME)
        .assertTextEquals("Back to Home")
        .performClick()

    assertEquals(1, done)
  }

  @Test
  fun nearbyAlert_withPhotoUrl_and_selectedState_rendersCorrectly() {
    val state =
        ReportSightingUiState(
            selectedAlertId = "alert_1",
            isNoMatchingAlertSelected = false,
            nearbyAlerts =
                listOf(
                    NearbyAlertOption(
                        alertId = "alert_1",
                        petName = "Milo",
                        species = Species.CAT,
                        photoUrl = "https://example.com/photo.jpg",
                    ),
                ),
        )

    composeTestRule.setContent { ReportSightingContent(state = state) }

    composeTestRule
        .onNodeWithTag("${ReportSightingScreenTestTags.PET_OPTION_PREFIX}alert_1")
        .performScrollTo()
        .assertIsDisplayed()
  }

  @Test
  fun clicks_triggerCallbacks() {
    var locationClicked = false
    var alertSelected: String? = null
    var noMatchClicked = false
    var submitClicked = false

    val state =
        ReportSightingUiState(
            selectedSpecies = Species.DOG,
            location = Location(46.5, 6.6),
            isNoMatchingAlertSelected = true,
            photoUri = PHOTO,
            photoCheck = PhotoCheck.ANIMAL,
            nearbyAlerts =
                listOf(
                    NearbyAlertOption(
                        alertId = "alert_1",
                        petName = "Milo",
                        species = Species.CAT,
                    ),
                ),
        )

    composeTestRule.setContent {
      ReportSightingContent(
          state = state,
          onLocationClick = { locationClicked = true },
          onAlertSelected = { id -> alertSelected = id },
          onNoMatchSelected = { noMatchClicked = true },
          onSubmitClick = { submitClicked = true },
      )
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.LOCATION_CARD).performClick()
    assertTrue(locationClicked)

    composeTestRule
        .onNodeWithTag("${ReportSightingScreenTestTags.PET_OPTION_PREFIX}alert_1")
        .performScrollTo()
        .performClick()
    assertEquals("alert_1", alertSelected)

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.NO_MATCH_OPTION)
        .performScrollTo()
        .performClick()
    assertTrue(noMatchClicked)

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .performClick()
    assertTrue(submitClicked)
  }

  @Test
  fun reportSightingScreen_wrapper_fullInteraction_triggersSubmittedCallback() = runBlocking {
    var submittedCalled = false
    val sightingRepo = InMemorySightingRepository()
    val photoRepo = FakePhotoRepository()
    val authRepo = FakeAuthRepository()
    authRepo.signInWithGoogle("token")

    val viewModel = ReportSightingViewModel(sightingRepo, photoRepo, authRepository = authRepo)
    viewModel.setSpecies(Species.CAT)
    viewModel.setLocation(Location(46.5, 6.6))
    viewModel.selectNoMatchingAlert()
    viewModel.setPhotoUri(PHOTO)

    composeTestRule.setContent {
      ReportSightingScreen(
          viewModel = viewModel,
          onSubmitted = { submittedCalled = true },
      )
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.LOCATION_CARD).performClick()
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .performClick()

    composeTestRule.waitUntil(TIMEOUT_MILLIS) { submittedCalled }
    assertTrue(submittedCalled)
  }

  @Test
  fun reportSightingScreen_locationGranted_prefillsGpsPosition() {
    grantLocationPermission()
    val viewModel = viewModelWithFakes()

    composeTestRule.setContent { ReportSightingScreen(viewModel = viewModel) }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.LOCATION_CARD).performClick()
    composeTestRule.waitUntil(TIMEOUT_MILLIS) { viewModel.uiState.value.location != null }

    assertEquals(GPS_LOCATION, viewModel.uiState.value.location)
    composeTestRule.onNodeWithText("Taken from your GPS").assertIsDisplayed()
  }

  @Test
  fun reportSightingScreen_mapTap_setsTheLocationInTheViewModel() {
    val viewModel = viewModelWithFakes()

    composeTestRule.setContent { ReportSightingScreen(viewModel = viewModel) }

    composeTestRule
        .onNodeWithTag(com.android.spotted.ui.components.MapPickerTestTags.MAP)
        .performScrollTo()
        .performClick()
    composeTestRule.waitUntil(TIMEOUT_MILLIS) { viewModel.uiState.value.location != null }

    // Set through setLocation, not the GPS, whose fake position is also near the map's centre
    assertEquals(ReportSightingViewModel.ON_MAP, viewModel.uiState.value.locationAddress)
    val location = viewModel.uiState.value.location ?: error("Map tap did not set a location")
    assertEquals(
        com.android.spotted.ui.components.DefaultMapCenter.latitude,
        location.latitude,
        COORDINATE_TOLERANCE,
    )
    assertEquals(
        com.android.spotted.ui.components.DefaultMapCenter.longitude,
        location.longitude,
        COORDINATE_TOLERANCE,
    )
  }

  @Test
  fun reportSightingScreen_successfulSubmit_callsOnSubmitted() {
    grantLocationPermission()
    val viewModel = viewModelWithFakes()
    // Without a matching alert, the photo is required
    viewModel.setPhotoUri(PHOTO)
    var submittedCalled = false

    composeTestRule.setContent {
      ReportSightingScreen(viewModel = viewModel, onSubmitted = { submittedCalled = true })
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.LOCATION_CARD).performClick()
    composeTestRule.waitUntil(TIMEOUT_MILLIS) { viewModel.uiState.value.location != null }
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.NO_MATCH_OPTION)
        .performScrollTo()
        .performClick()
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .performClick()

    composeTestRule.waitUntil(TIMEOUT_MILLIS) { submittedCalled }
  }

  @Test
  fun photoChecking_showsTheSpinnerAndNoWarning() {
    composeTestRule.setContent {
      ReportSightingContent(
          state = ReportSightingUiState(photoUri = PHOTO, photoCheck = PhotoCheck.CHECKING)
      )
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_CHECKING).assertIsDisplayed()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_WARNING).assertDoesNotExist()
  }

  @Test
  fun photoWithoutAnimal_showsTheWarning() {
    composeTestRule.setContent {
      ReportSightingContent(
          state = ReportSightingUiState(photoUri = PHOTO, photoCheck = PhotoCheck.NO_ANIMAL)
      )
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.PHOTO_WARNING)
        .assertIsDisplayed()
        .assertTextEquals("We couldn't see an animal in this photo. Choose another one.")
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_CHECKING).assertDoesNotExist()
  }

  @Test
  fun photoWithAnAnimal_showsNeitherTheSpinnerNorTheWarning() {
    composeTestRule.setContent {
      ReportSightingContent(
          state = ReportSightingUiState(photoUri = PHOTO, photoCheck = PhotoCheck.ANIMAL)
      )
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_CHECKING).assertDoesNotExist()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_WARNING).assertDoesNotExist()
  }

  @Test
  fun noMatchingAlertWithoutPhoto_showsThePhotoHintAndDisablesSend() {
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  selectedSpecies = Species.DOG,
                  location = Location(46.5, 6.6),
                  isNoMatchingAlertSelected = true,
              )
      )
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.PHOTO_REQUIRED)
        .assertIsDisplayed()
        .assertTextEquals(
            "Add a photo: with no matching alert, it's how the owner will recognise their pet."
        )
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .assertIsNotEnabled()
  }

  @Test
  fun existingAlertWithoutPhoto_showsNoPhotoHint() {
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  selectedSpecies = Species.DOG,
                  location = Location(46.5, 6.6),
                  selectedAlertId = "alert_1",
              )
      )
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_REQUIRED).assertDoesNotExist()
  }

  @Test
  fun reportSightingScreen_offlineSend_showsTheConfirmation_andBackToHomeCallsOnSubmitted() {
    grantLocationPermission()
    val queued = mutableListOf<String>()
    val authRepository = FakeAuthRepository()
    runBlocking { authRepository.signInWithGoogle("token") }
    val viewModel =
        ReportSightingViewModel(
            sightingRepository = InMemorySightingRepository(),
            photoRepository = FakePhotoRepository(),
            locationRepository =
                object : LocationRepository {
                  override suspend fun getCurrentLocation() = Result.success(GPS_LOCATION)
                },
            authRepository = authRepository,
            pendingSightingRepository =
                object : PendingSightingRepository {
                  override suspend fun add(sighting: Sighting, photoUri: String?): Result<Unit> {
                    queued += sighting.id
                    return Result.success(Unit)
                  }

                  override suspend fun list() = Result.success(emptyList<PendingSighting>())

                  override suspend fun delete(sightingId: String) = Result.success(Unit)

                  override fun observeQueue() = flowOf(Result.success(emptyList<PendingSighting>()))
                },
            networkMonitor =
                object : NetworkMonitor {
                  override fun isOnline() = false
                },
        )
    viewModel.setPhotoUri(PHOTO)
    var submittedCalled = false

    composeTestRule.setContent {
      ReportSightingScreen(viewModel = viewModel, onSubmitted = { submittedCalled = true })
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.LOCATION_CARD).performClick()
    composeTestRule.waitUntil(TIMEOUT_MILLIS) { viewModel.uiState.value.location != null }
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.NO_MATCH_OPTION)
        .performScrollTo()
        .performClick()
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .performClick()

    composeTestRule.waitUntil(TIMEOUT_MILLIS) { viewModel.uiState.value.savedOffline }
    assertEquals(1, queued.size)
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.SAVED_DIALOG).assertIsDisplayed()
    assertTrue(!submittedCalled)

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.BACK_HOME).performClick()

    assertTrue(submittedCalled)
  }

  @Test
  fun withACamera_offersBothTheCameraAndTheGallery() {
    composeTestRule.setContent {
      ReportSightingContent(state = ReportSightingUiState(), canTakePhoto = true)
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.TAKE_PHOTO_BUTTON)
        .assertIsDisplayed()
        .assertTextEquals("Take a photo")
    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.PHOTO_BUTTON)
        .assertIsDisplayed()
        .assertTextEquals("Gallery")
  }

  @Test
  fun withoutACamera_onlyTheGalleryIsOffered_andStillWorks() {
    val selectedUri = Uri.parse("content://photos/sighting")
    var actualUri: Uri? = null
    composeTestRule.setContent {
      CompositionLocalProvider(
          LocalActivityResultRegistryOwner provides registryOwner { selectedUri }
      ) {
        ReportSightingContent(
            state = ReportSightingUiState(),
            onPhotoSelected = { actualUri = it },
            canTakePhoto = false,
        )
      }
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.TAKE_PHOTO_BUTTON)
        .assertDoesNotExist()
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_BUTTON).performClick()
    composeTestRule.waitForIdle()

    assertEquals(selectedUri, actualUri)
  }

  @Test
  fun cameraThatCannotOpen_isReportedToTheScreen() {
    var cameraUnavailable = false
    composeTestRule.setContent {
      CompositionLocalProvider(
          LocalActivityResultRegistryOwner provides
              registryOwner { throw ActivityNotFoundException() }
      ) {
        ReportSightingContent(
            state = ReportSightingUiState(),
            onCameraUnavailable = { cameraUnavailable = true },
            canTakePhoto = true,
        )
      }
    }

    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.TAKE_PHOTO_BUTTON).performClick()
    composeTestRule.waitForIdle()

    assertTrue(cameraUnavailable)
  }

  @Test
  fun cameraUnavailable_showsTheMessage_andKeepsTheGallery() {
    composeTestRule.setContent {
      ReportSightingContent(state = ReportSightingUiState(cameraUnavailable = true))
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.CAMERA_UNAVAILABLE)
        .assertIsDisplayed()
        .assertTextEquals("Unable to open the camera. Choose a photo from your gallery instead.")
    composeTestRule.onNodeWithTag(ReportSightingScreenTestTags.PHOTO_BUTTON).assertIsEnabled()
  }

  @Test
  fun cameraUnavailable_withAPhoto_stillShowsTheMessage() {
    // A retake that fails: the photo stays, and the message must still be seen
    composeTestRule.setContent {
      ReportSightingContent(
          state =
              ReportSightingUiState(
                  photoUri = "content://media/photo.jpg",
                  cameraUnavailable = true,
              )
      )
    }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.CAMERA_UNAVAILABLE)
        .assertIsDisplayed()
        .assertTextEquals("Unable to open the camera. Choose a photo from your gallery instead.")
  }

  @Test
  fun cameraAvailable_showsNoMessage() {
    composeTestRule.setContent { ReportSightingContent(state = ReportSightingUiState()) }

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.CAMERA_UNAVAILABLE)
        .assertDoesNotExist()
  }

  /** Answers every launched picker with [result], instead of opening a system app. */
  private fun registryOwner(result: () -> Any?): ActivityResultRegistryOwner {
    val registry =
        object : ActivityResultRegistry() {
          override fun <I, O> onLaunch(
              requestCode: Int,
              contract: ActivityResultContract<I, O>,
              input: I,
              options: ActivityOptionsCompat?,
          ) {
            @Suppress("UNCHECKED_CAST") dispatchResult(requestCode, result() as O)
          }
        }
    return object : ActivityResultRegistryOwner {
      override val activityResultRegistry: ActivityResultRegistry = registry
    }
  }

  private fun grantLocationPermission() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.uiAutomation.grantRuntimePermission(
        instrumentation.targetContext.packageName,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )
  }

  /** A ViewModel with a signed-in user and fakes only, so no Firebase or real GPS is needed. */
  private fun viewModelWithFakes(): ReportSightingViewModel {
    val authRepository = FakeAuthRepository()
    runBlocking { authRepository.signInWithGoogle("token") }
    return ReportSightingViewModel(
        sightingRepository = InMemorySightingRepository(),
        photoRepository = FakePhotoRepository(),
        locationRepository =
            object : LocationRepository {
              override suspend fun getCurrentLocation() = Result.success(GPS_LOCATION)
            },
        authRepository = authRepository,
    )
  }

  private companion object {
    val GPS_LOCATION = Location(46.52, 6.63)
    const val TIMEOUT_MILLIS = 5_000L
    const val PHOTO = "content://media/photo.jpg"
    // About 1 km: covers rounding a map tap to the nearest pixel
    const val COORDINATE_TOLERANCE = 0.01
  }
}
