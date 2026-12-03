// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.sighting

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.sighting.SightingStatus
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SightingDetailsSectionTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun everyValueHasALabelledChip_exceptUnknown() {
    setSection(ReportSightingUiState())

    val values =
        AnimalActivity.entries +
            AnimalCondition.entries +
            AnimalReaction.entries +
            PlaceType.entries.filter { it != PlaceType.UNKNOWN } +
            CollarStatus.entries.filter { it != CollarStatus.UNKNOWN }
    values.forEach { chip(it).assertExists() }
    chip(PlaceType.UNKNOWN).assertDoesNotExist()
    chip(CollarStatus.UNKNOWN).assertDoesNotExist()
    chip(AnimalReaction.LET_ITSELF_BE_TOUCHED).assertTextEquals("Let me touch it")
    chip(CollarStatus.WORE_COLLAR).assertTextEquals("Wore a collar")
  }

  @Test
  fun chosenValues_areShownAsSelected() {
    setSection(
        ReportSightingUiState(
            activities = setOf(AnimalActivity.EATING),
            conditions = setOf(AnimalCondition.LIMPING),
            reactions = setOf(AnimalReaction.RAN_AWAY),
            placeType = PlaceType.PARK,
            collar = CollarStatus.NO_COLLAR,
        )
    )

    chip(AnimalActivity.EATING).assertIsOn()
    chip(AnimalActivity.WALKING).assertIsOff()
    chip(AnimalCondition.LIMPING).assertIsOn()
    chip(AnimalReaction.RAN_AWAY).assertIsOn()
    chip(PlaceType.PARK).assertIsSelected()
    chip(PlaceType.STREET).assertIsNotSelected()
    chip(CollarStatus.NO_COLLAR).assertIsSelected()
    chip(CollarStatus.WORE_COLLAR).assertIsNotSelected()
  }

  @Test
  fun eachRow_sendsItsOwnValue() {
    val clicked = mutableListOf<Enum<*>>()
    composeTestRule.setContent {
      Scrollable {
        SightingDetailsSection(
            state = ReportSightingUiState(),
            onActivityToggled = { clicked += it },
            onConditionToggled = { clicked += it },
            onReactionToggled = { clicked += it },
            onPlaceTypeSelected = { clicked += it },
            onCollarSelected = { clicked += it },
        )
      }
    }

    val tapped =
        listOf(
            AnimalActivity.HIDING,
            AnimalCondition.INJURED,
            AnimalReaction.CAME_CLOSER,
            PlaceType.GARDEN,
            CollarStatus.WORE_COLLAR,
        )
    tapped.forEach(::tap)

    assertEquals(tapped, clicked)
  }

  @Test
  fun reportSightingScreen_pickChangeAndClearChips_thenSend_savesTheChosenDetails() {
    val repository = CapturingSightingRepository()
    val authRepository = FakeAuthRepository()
    runBlocking { authRepository.signInWithGoogle("token") }
    val viewModel =
        ReportSightingViewModel(
            sightingRepository = repository,
            photoRepository = FakePhotoRepository(),
            authRepository = authRepository,
        )
    viewModel.setSpecies(Species.DOG)
    viewModel.setLocation(Location(46.52, 6.63))
    viewModel.selectNoMatchingAlert()
    viewModel.setPhotoUri(PHOTO)
    var submitted = false

    composeTestRule.setContent {
      ReportSightingScreen(viewModel = viewModel, onSubmitted = { submitted = true })
    }

    composeTestRule
        .onNodeWithTag(SightingDetailsSectionTestTags.SECTION)
        .performScrollTo()
        .assertIsDisplayed()
    // Pick two activities, then clear one of them
    tap(AnimalActivity.WALKING)
    tap(AnimalActivity.EATING)
    tap(AnimalActivity.WALKING)
    // "Looks fine" replaces "Injured"
    tap(AnimalCondition.INJURED)
    tap(AnimalCondition.LOOKS_FINE)
    tap(AnimalReaction.KEPT_ITS_DISTANCE)
    // Change the place
    tap(PlaceType.PARK)
    tap(PlaceType.STREET)
    // Choose a collar, then clear it
    tap(CollarStatus.WORE_COLLAR)
    tap(CollarStatus.WORE_COLLAR)
    chip(AnimalCondition.INJURED).assertIsOff()
    chip(CollarStatus.WORE_COLLAR).assertIsNotSelected()

    composeTestRule
        .onNodeWithTag(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .performClick()
    composeTestRule.waitUntil(TIMEOUT_MILLIS) { submitted }

    val sent = repository.reported.single()
    assertEquals(setOf(AnimalActivity.EATING), sent.activities)
    assertEquals(setOf(AnimalCondition.LOOKS_FINE), sent.conditions)
    assertEquals(setOf(AnimalReaction.KEPT_ITS_DISTANCE), sent.reactions)
    assertEquals(PlaceType.STREET, sent.placeType)
    assertEquals(CollarStatus.UNKNOWN, sent.collar)
  }

  private fun setSection(state: ReportSightingUiState) {
    composeTestRule.setContent {
      Scrollable {
        SightingDetailsSection(
            state = state,
            onActivityToggled = {},
            onConditionToggled = {},
            onReactionToggled = {},
            onPlaceTypeSelected = {},
            onCollarSelected = {},
        )
      }
    }
  }

  /** The section is taller than the screen: as on Report sighting, it scrolls. */
  @Composable
  private fun Scrollable(content: @Composable () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState())) { content() }
  }

  private fun chip(value: Enum<*>): SemanticsNodeInteraction =
      composeTestRule.onNodeWithTag(SightingDetailsSectionTestTags.chip(value))

  private fun tap(value: Enum<*>) {
    chip(value).performScrollTo().performClick()
  }

  /** Keeps the reported sightings, so the test can check what was sent. */
  private class CapturingSightingRepository : SightingRepository {
    val reported = mutableListOf<Sighting>()

    override fun getNewId() = "sighting-${reported.size + 1}"

    override suspend fun reportSighting(sighting: Sighting): Result<Unit> {
      reported += sighting
      return Result.success(Unit)
    }

    override suspend fun getSightingsForAlert(alertId: String) =
        Result.success(emptyList<Sighting>())

    override fun observeSightingsForAlert(alertId: String) =
        flowOf(Result.success(emptyList<Sighting>()))

    override fun observeSightingsByReporter(reporterId: String) =
        flowOf(Result.success(emptyList<Sighting>()))

    override suspend fun setSightingStatus(sightingId: String, status: SightingStatus) =
        Result.success(Unit)
  }

  private companion object {
    const val TIMEOUT_MILLIS = 5_000L
    const val PHOTO = "content://media/photo.jpg"
  }
}
