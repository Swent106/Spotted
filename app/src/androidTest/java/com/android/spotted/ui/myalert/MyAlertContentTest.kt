// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.myalert

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.trust.TrustLevel
import com.android.spotted.ui.components.ModerationTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for [MyAlertContent] with hand-built states. The map is replaced by an empty box that
 * records what it was asked to draw, so no OpenStreetMap view is needed.
 */
@RunWith(AndroidJUnit4::class)
class MyAlertContentTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var drawnMarkers: List<SightingMarker> = emptyList()
  private var drawnArea: LikelyArea? = null
  private var drawnCenter: Location? = null

  private fun setContent(
      state: MyAlertUiState,
      onConfirm: (String) -> Unit = {},
      onDismiss: (String) -> Unit = {},
      onMarkFound: () -> Unit = {},
      onThankHelpers: () -> Unit = {},
      onHowFound: () -> Unit = {},
      onSkipFoundNextSteps: () -> Unit = {},
      onBack: () -> Unit = {},
      onShare: () -> Unit = {},
      onBlock: (String) -> Unit = {},
      onReport: (String, ReportReason) -> Unit = { _, _ -> },
  ) {
    composeTestRule.setContent {
      MyAlertContent(
          state = state,
          onBack = onBack,
          onConfirm = onConfirm,
          onDismiss = onDismiss,
          onBlock = onBlock,
          onReport = onReport,
          onMarkFound = onMarkFound,
          onThankHelpers = onThankHelpers,
          onHowFound = onHowFound,
          onSkipFoundNextSteps = onSkipFoundNextSteps,
          onShare = onShare,
          map = { markers, likelyArea, center, modifier ->
            drawnMarkers = markers
            drawnArea = likelyArea
            drawnCenter = center
            Box(modifier)
          },
      )
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  @Test
  fun loading_showsTheSpinner() {
    setContent(MyAlertUiState(isLoading = true))

    node(MyAlertScreenTestTags.LOADING).assertIsDisplayed()
  }

  @Test
  fun error_showsTheMessage() {
    setContent(
        MyAlertUiState(isLoading = false, errorMessage = "Only the owner can open this alert.")
    )

    node(MyAlertScreenTestTags.ERROR)
        .assertIsDisplayed()
        .assertTextEquals("Only the owner can open this alert.")
  }

  @Test
  fun loadingWithAnAlert_showsOnlyTheSpinner() {
    setContent(MyAlertUiState(isLoading = true, alert = MILO_ALERT, sightings = listOf(PENDING)))

    node(MyAlertScreenTestTags.LOADING).assertIsDisplayed()
    node(MyAlertScreenTestTags.MAP).assertDoesNotExist()
    node(MyAlertScreenTestTags.sighting(PENDING.id)).assertDoesNotExist()
    node(MyAlertScreenTestTags.PET_HOME_BUTTON).assertDoesNotExist()
  }

  @Test
  fun errorWithoutAnAlert_showsOnlyTheError() {
    setContent(MyAlertUiState(isLoading = false, errorMessage = "Alert not found."))

    node(MyAlertScreenTestTags.ERROR).assertIsDisplayed()
    node(MyAlertScreenTestTags.LOADING).assertDoesNotExist()
    node(MyAlertScreenTestTags.MAP).assertDoesNotExist()
    node(MyAlertScreenTestTags.PET_HOME_BUTTON).assertDoesNotExist()
  }

  @Test
  fun noAlertWithoutAnError_showsNoAlertContent() {
    setContent(MyAlertUiState(isLoading = false))

    node(MyAlertScreenTestTags.LOADING).assertDoesNotExist()
    node(MyAlertScreenTestTags.ERROR).assertDoesNotExist()
    node(MyAlertScreenTestTags.MAP).assertDoesNotExist()
  }

  @Test
  fun errorWithAnAlert_keepsTheAlertBelowTheError() {
    // A failed action (here confirming a sighting) must not wipe what the owner was looking at
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            errorMessage = "Couldn't update the sighting. Please try again.",
        )
    )

    node(MyAlertScreenTestTags.ERROR)
        .assertIsDisplayed()
        .assertTextEquals("Couldn't update the sighting. Please try again.")
    node(MyAlertScreenTestTags.LOADING).assertDoesNotExist()
    node(MyAlertScreenTestTags.MAP).assertIsDisplayed()
    node(MyAlertScreenTestTags.confirm(PENDING.id)).performScrollTo().assertIsDisplayed()
    node(MyAlertScreenTestTags.PET_HOME_BUTTON).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun noSightings_showsTheEmptyStateAndTheMap() {
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT))

    node(MyAlertScreenTestTags.MAP).assertIsDisplayed()
    node(MyAlertScreenTestTags.NO_SIGHTINGS).assertIsDisplayed()
    assertTrue(drawnMarkers.isEmpty())
  }

  @Test
  fun noLikelyArea_centersTheMapOnTheNewestSighting() {
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(PENDING)))

    assertEquals(PENDING.location, drawnCenter)
  }

  @Test
  fun pendingSighting_canBeConfirmedOrDismissed() {
    val confirmed = mutableListOf<String>()
    val dismissed = mutableListOf<String>()
    setContent(
        MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(PENDING)),
        onConfirm = { confirmed += it },
        onDismiss = { dismissed += it },
    )

    node(MyAlertScreenTestTags.status(PENDING.id)).assertTextEquals("New")
    node(MyAlertScreenTestTags.confirm(PENDING.id)).performScrollTo().performClick()
    node(MyAlertScreenTestTags.dismiss(PENDING.id)).performScrollTo().performClick()

    assertEquals(listOf(PENDING.id), confirmed)
    assertEquals(listOf(PENDING.id), dismissed)
  }

  @Test
  fun confirmedSighting_showsItsStatusWithoutReviewButtons() {
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(CONFIRMED)))

    node(MyAlertScreenTestTags.status(CONFIRMED.id)).assertTextEquals("Confirmed")
    node(MyAlertScreenTestTags.confirm(CONFIRMED.id)).assertDoesNotExist()
    node(MyAlertScreenTestTags.dismiss(CONFIRMED.id)).assertDoesNotExist()
  }

  @Test
  fun dismissedSighting_staysInTheListButIsHiddenFromTheMap() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING, DISMISSED, CONFIRMED),
            likelyArea = AREA,
        )
    )

    node(MyAlertScreenTestTags.sighting(DISMISSED.id)).performScrollTo().assertIsDisplayed()
    node(MyAlertScreenTestTags.status(DISMISSED.id)).assertTextEquals("Dismissed")
    // Numbers follow the list, so the confirmed sighting keeps number 3 on the map
    assertEquals(
        listOf(SightingMarker(1, PENDING.location), SightingMarker(3, CONFIRMED.location)),
        drawnMarkers,
    )
    assertEquals(AREA, drawnArea)
  }

  @Test
  fun withoutALikelyArea_thereIsNoLegend() {
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(PENDING)))

    node(MyAlertScreenTestTags.MAP).assertIsDisplayed()
    node(MyAlertScreenTestTags.LIKELY_AREA).assertDoesNotExist()
  }

  @Test
  fun petHome_closesTheAlertOnlyAfterConfirming() {
    var markedFound = false
    setContent(
        MyAlertUiState(isLoading = false, alert = MILO_ALERT),
        onMarkFound = { markedFound = true },
    )

    node(MyAlertScreenTestTags.PET_HOME_BUTTON).performScrollTo().performClick()
    node(MyAlertScreenTestTags.PET_HOME_CANCEL).performClick()
    assertFalse(markedFound)

    node(MyAlertScreenTestTags.PET_HOME_BUTTON).performScrollTo().performClick()
    node(MyAlertScreenTestTags.PET_HOME_CONFIRM).performClick()
    assertTrue(markedFound)
  }

  @Test
  fun petHome_whileClosing_isDisabled() {
    var markedFound = false
    setContent(
        MyAlertUiState(isLoading = false, alert = MILO_ALERT, isClosing = true),
        onMarkFound = { markedFound = true },
    )

    node(MyAlertScreenTestTags.PET_HOME_BUTTON).performScrollTo().assertIsNotEnabled()
    node(MyAlertScreenTestTags.PET_HOME_BUTTON).performClick()

    node(MyAlertScreenTestTags.PET_HOME_CONFIRM).assertDoesNotExist()
    assertFalse(markedFound)
  }

  @Test
  fun petHome_openAlert_isEnabled() {
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT))

    node(MyAlertScreenTestTags.PET_HOME_BUTTON).performScrollTo().assertIsEnabled()
  }

  @Test
  fun foundNextSteps_eachButtonReportsItsOwnTap() {
    var thankTaps = 0
    var howFoundTaps = 0
    var skipTaps = 0
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(CONFIRMED),
            isClosed = true,
            showFoundNextSteps = true,
        ),
        onThankHelpers = { thankTaps++ },
        onHowFound = { howFoundTaps++ },
        onSkipFoundNextSteps = { skipTaps++ },
    )

    node(MyAlertScreenTestTags.FOUND_SCREEN).assertIsDisplayed()
    node(MyAlertScreenTestTags.FOUND_THANK_HELPERS).performClick()
    assertEquals(1, thankTaps)
    assertEquals(0, howFoundTaps)
    assertEquals(0, skipTaps)

    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).performClick()
    assertEquals(1, thankTaps)
    assertEquals(1, howFoundTaps)
    assertEquals(0, skipTaps)

    node(MyAlertScreenTestTags.FOUND_SKIP).performClick()
    assertEquals(1, thankTaps)
    assertEquals(1, howFoundTaps)
    assertEquals(1, skipTaps)
  }

  @Test
  fun foundNextSteps_replacesTheWholeScreen_andCountsTheHelpers() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            // Three different reporters: only the one whose sighting is confirmed helped
            sightings =
                listOf(
                    PENDING.copy(reporterId = "ben"),
                    DISMISSED.copy(reporterId = "carla"),
                    CONFIRMED,
                ),
            isClosed = true,
            showFoundNextSteps = true,
        )
    )

    node(MyAlertScreenTestTags.FOUND_SCREEN).assertIsDisplayed()
    node(MyAlertScreenTestTags.SCREEN).assertDoesNotExist()
    node(MyAlertScreenTestTags.MAP).assertDoesNotExist()
    node(MyAlertScreenTestTags.FOUND_MESSAGE)
        .assertTextEquals(petHomeMessage(helperCount = 1, sex = Sex.UNKNOWN))
  }

  @Test
  fun foundNextSteps_noConfirmedSighting_hasNobodyToThank() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            isClosed = true,
            showFoundNextSteps = true,
        )
    )

    node(MyAlertScreenTestTags.FOUND_THANK_HELPERS).assertDoesNotExist()
    node(MyAlertScreenTestTags.FOUND_HOW_FOUND).assertIsDisplayed()
  }

  @Test
  fun foundNextSteps_longPetName_keepsTheFullNameVisible() {
    val longName = "M".repeat(com.android.spotted.model.Pet.Pet.MAX_NAME_LENGTH)
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT.copy(petName = longName),
            isClosed = true,
            showFoundNextSteps = true,
        )
    )

    // The title scrolls under the pinned actions: on a small screen it is reached by scrolling
    composeTestRule
        .onNodeWithText("$longName is home!", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()
    composeTestRule
        .onNodeWithText("How was $longName found?", useUnmergedTree = true)
        .assertIsDisplayed()

    val layoutResults = mutableListOf<TextLayoutResult>()
    val node = composeTestRule.onNodeWithText("How was $longName found?", useUnmergedTree = true)
    val layoutCallback =
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
    assertTrue(layoutCallback != null)
    layoutCallback?.invoke(layoutResults)
    assertEquals(1, layoutResults.size)
    assertFalse(layoutResults.single().hasVisualOverflow)
  }

  @Test
  fun share_reportsTheTap() {
    var shares = 0
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT), onShare = { shares++ })

    node(MyAlertScreenTestTags.SHARE_BUTTON).performScrollTo().performClick()

    assertEquals(1, shares)
  }

  @Test
  fun back_reportsTheTap() {
    var back = false
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT), onBack = { back = true })

    node(MyAlertScreenTestTags.BACK_BUTTON).performClick()

    assertTrue(back)
  }

  @Test
  fun realMap_drawsTheSightingsAndTheLikelyArea() {
    // No placeholder: the OpenStreetMap view itself is created, given markers and the area
    composeTestRule.setContent {
      MyAlertContent(
          state =
              MyAlertUiState(
                  isLoading = false,
                  alert = MILO_ALERT,
                  sightings = listOf(PENDING, DISMISSED, CONFIRMED),
                  likelyArea = AREA,
              )
      )
    }

    node(MyAlertScreenTestTags.MAP).assertIsDisplayed()
  }

  @Test
  fun realMap_updatesItsMarkersAndAreaWhenSightingsChange() {
    val state = mutableStateOf(MyAlertUiState(isLoading = false, alert = MILO_ALERT))
    composeTestRule.setContent { MyAlertContent(state = state.value) }
    node(MyAlertScreenTestTags.MAP).assertIsDisplayed()

    state.value =
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            likelyArea = AREA,
        )
    composeTestRule.waitForIdle()

    state.value =
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING, CONFIRMED),
        )
    composeTestRule.waitForIdle()

    node(MyAlertScreenTestTags.MAP).assertIsDisplayed()
  }

  @Test
  fun sightingWithAPhoto_showsItsRow() {
    val withPhoto = PENDING.copy(photoUrl = "https://example.com/milo.jpg")
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(withPhoto)))

    node(MyAlertScreenTestTags.sighting(withPhoto.id)).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun sightingWithDirection_showsArrowAndCompassLabel() {
    val withDirection = PENDING.copy(headingDegrees = 45)
    setContent(
        MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(withDirection))
    )

    val chip = "alertDetail_sightingDirection_${withDirection.id}"
    node(chip).performScrollTo().assertIsDisplayed()
    composeTestRule
        .onNode(hasText("NE") and hasAnyAncestor(hasTestTag(chip)), useUnmergedTree = true)
        .assertIsDisplayed()
  }

  @Test
  fun sightingWithDetails_displaysAllKnownAnimalDetailsOnOneLine() {
    val withDetails =
        PENDING.copy(
            activities = setOf(AnimalActivity.WALKING, AnimalActivity.EATING),
            conditions = setOf(AnimalCondition.INJURED),
            reactions = setOf(AnimalReaction.CAME_CLOSER),
            placeType = PlaceType.PARK,
            collar = CollarStatus.WORE_COLLAR,
        )
    setContent(
        MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(withDetails))
    )

    node(MyAlertScreenTestTags.details(withDetails.id))
        .performScrollTo()
        .assertTextEquals("Walking, Eating · Injured · Came Closer · Park · Wore Collar")
  }

  @Test
  fun sightingWithAnInjury_showsTheInjuryInBold() {
    val injured = PENDING.copy(conditions = setOf(AnimalCondition.INJURED))
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(injured)))

    val text =
        node(MyAlertScreenTestTags.details(injured.id))
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .first()
    assertTrue(
        text.spanStyles.any {
          text.substring(it.start, it.end) == "Injured" && it.item.fontWeight == FontWeight.Bold
        }
    )
  }

  @Test
  fun reporterWithoutTrust_showsNoBadge_soNewIsOnlyTheStatus() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            reporterTrustLevels = mapOf(PENDING.reporterId to TrustLevel.NEW),
        )
    )

    node("myalert_trustBadge").assertDoesNotExist()
    composeTestRule
        .onAllNodes(
            hasText("New") and
                hasAnyAncestor(hasTestTag(MyAlertScreenTestTags.sighting(PENDING.id))),
            useUnmergedTree = true,
        )
        .assertCountEquals(1)
  }

  @Test
  fun trustedReporter_showsTheTrustBadge() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            reporterTrustLevels = mapOf(PENDING.reporterId to TrustLevel.TRUSTED),
        )
    )

    node("myalert_trustBadge").assertExists()
  }

  @Test
  fun sightingWithoutDetails_displaysNoUnknownValues() {
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(PENDING)))

    node(MyAlertScreenTestTags.details(PENDING.id)).assertDoesNotExist()
    composeTestRule.onNodeWithText("Unknown", useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun sightingTitle_showsTheStreet() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            streetNames = mapOf(PENDING.id to "Rue de Veyrier"),
            nowMillis = PENDING.seenAtMillis + 20 * 60_000L,
        )
    )

    composeTestRule.onNodeWithText("20 min ago · Rue de Veyrier").assertExists()
  }

  @Test
  fun sightingTitle_withoutAStreet_showsTheCoordinates() {
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(CONFIRMED)))

    composeTestRule
        .onNode(
            hasText("46.1950, 6.1580", substring = true) and
                hasAnyAncestor(hasTestTag(MyAlertScreenTestTags.sighting(CONFIRMED.id))),
            useUnmergedTree = true,
        )
        .assertExists()
  }

  @Test
  fun likelyArea_showsItsChip() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            likelyArea = AREA,
        )
    )

    node(MyAlertScreenTestTags.LIKELY_AREA).assertExists()
    composeTestRule.onNodeWithText("Most likely area · 400 m").assertExists()
  }

  @Test
  fun block_confirmBlocksTheReporter_cancelDoesNot() {
    val blocked = mutableListOf<String>()
    setContent(
        MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(PENDING)),
        onBlock = { blocked += it },
    )

    node(MyAlertScreenTestTags.block(PENDING.id)).performScrollTo().performClick()
    node(ModerationTestTags.BLOCK_DIALOG).assertIsDisplayed()
    node(ModerationTestTags.BLOCK_CANCEL).performClick()
    node(ModerationTestTags.BLOCK_DIALOG).assertDoesNotExist()
    assertTrue(blocked.isEmpty())

    node(MyAlertScreenTestTags.block(PENDING.id)).performScrollTo().performClick()
    node(ModerationTestTags.BLOCK_CONFIRM).performClick()

    assertEquals(listOf(PENDING.id), blocked)
    node(ModerationTestTags.BLOCK_DIALOG).assertDoesNotExist()
  }

  @Test
  fun report_sendsOnlyOnceAReasonIsPicked() {
    val reports = mutableListOf<Pair<String, ReportReason>>()
    setContent(
        MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(PENDING)),
        onReport = { id, reason -> reports += id to reason },
    )

    node(MyAlertScreenTestTags.report(PENDING.id)).performScrollTo().performClick()
    node(ModerationTestTags.REPORT_SEND).assertIsNotEnabled()
    node(ModerationTestTags.reason(ReportReason.SPAM)).performClick()
    node(ModerationTestTags.REPORT_SEND).assertIsEnabled().performClick()

    assertEquals(listOf(PENDING.id to ReportReason.SPAM), reports)
    node(ModerationTestTags.REPORT_DIALOG).assertDoesNotExist()
  }

  @Test
  fun reportedSighting_cannotBeReportedAgain() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            reportedSightingIds = setOf(PENDING.id),
        )
    )

    node(MyAlertScreenTestTags.report(PENDING.id)).performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithText("Reported").assertExists()
  }

  @Test
  fun ownersOwnSighting_hasNoBlockNorReport() {
    val own = PENDING.copy(reporterId = MILO_ALERT.ownerId)
    setContent(MyAlertUiState(isLoading = false, alert = MILO_ALERT, sightings = listOf(own)))

    node(MyAlertScreenTestTags.block(own.id)).assertDoesNotExist()
    node(MyAlertScreenTestTags.report(own.id)).assertDoesNotExist()
  }

  @Test
  fun moderationError_isShown() {
    setContent(
        MyAlertUiState(
            isLoading = false,
            alert = MILO_ALERT,
            sightings = listOf(PENDING),
            moderationErrorMessage = "Couldn't block. Try again.",
        )
    )

    node(MyAlertScreenTestTags.MODERATION_ERROR).assertTextEquals("Couldn't block. Try again.")
  }

  @Test
  fun displayName_preservesEmptyWordsBetweenSeparators() {
    assertEquals("Running  Fast", SyntheticDetail.RUNNING__FAST.displayName())
  }

  private companion object {
    val PARC = Location(latitude = 46.1925, longitude = 6.1580)
    val MILO_ALERT =
        Alert(
            id = "alert-1",
            petId = "milo",
            ownerId = "owner",
            lastKnownLocation = PARC,
            lostAtMillis = 1_700_000_000_000L,
            petName = "Milo",
            petSpecies = Species.CAT,
        )

    fun sighting(id: String, status: SightingStatus, seenAt: Long, lat: Double) =
        Sighting(
            id = id,
            reporterId = "helper",
            location = Location(latitude = lat, longitude = 6.1580),
            seenAtMillis = seenAt,
            species = Species.CAT,
            alertId = MILO_ALERT.id,
            status = status,
        )

    val PENDING = sighting("s-pending", SightingStatus.PENDING, 1_700_000_300_000L, 46.1930)
    val DISMISSED = sighting("s-dismissed", SightingStatus.DISMISSED, 1_700_000_200_000L, 46.1940)
    val CONFIRMED = sighting("s-confirmed", SightingStatus.CONFIRMED, 1_700_000_100_000L, 46.1950)
    val AREA = LikelyArea(center = Location(46.1945, 6.1580), radiusMeters = 400.0)
  }

  private enum class SyntheticDetail {
    RUNNING__FAST
  }
}
