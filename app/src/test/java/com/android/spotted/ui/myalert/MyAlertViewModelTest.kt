// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAddressRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.fakes.FakeSmartLocationRepository
import com.android.spotted.model.fakes.FakeTrustRepository
import com.android.spotted.model.fakes.FakeVoteRepository
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.smartlocation.Confidence
import com.android.spotted.model.smartlocation.SmartLocationRepository
import com.android.spotted.model.smartlocation.SmartLocationSuggestion
import com.android.spotted.model.trust.TrustLevel
import com.android.spotted.model.trust.TrustScore
import com.android.spotted.model.trust.Verdict
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MyAlertViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private lateinit var alertRepository: FakeAlertRepository
  private lateinit var sightingRepository: FakeSightingRepository
  private lateinit var trustRepository: FakeTrustRepository
  private lateinit var authRepository: FakeAuthRepository
  private lateinit var voteRepository: FakeVoteRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    alertRepository = FakeAlertRepository(now = { NOW })
    sightingRepository = FakeSightingRepository()
    trustRepository = FakeTrustRepository(sightings = sightingRepository)
    authRepository = FakeAuthRepository()
    voteRepository = FakeVoteRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun loadAlert_ownerObservesLiveSightingsAndLikelyArea() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        assertEquals(alert, viewModel.uiState.value.alert)
        assertNull(viewModel.uiState.value.likelyArea)
        assertFalse(viewModel.uiState.value.isLoading)

        val sighting = sighting(status = SightingStatus.PENDING)
        sightingRepository.reportSighting(sighting)
        advanceUntilIdle()

        assertEquals(listOf(sighting), viewModel.uiState.value.sightings)
        assertNull(viewModel.uiState.value.likelyArea)

        viewModel.confirm(sighting.id)
        advanceUntilIdle()

        assertEquals(SightingStatus.CONFIRMED, viewModel.uiState.value.sightings.single().status)
        assertNotNull(viewModel.uiState.value.likelyArea)
      }

  @Test
  fun sightings_receiveTheirReportersTrustLevels() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sightings =
            listOf(
                sighting(id = "new", status = SightingStatus.PENDING, reporterId = "new-reporter"),
                sighting(
                    id = "new-2",
                    status = SightingStatus.PENDING,
                    reporterId = "new-reporter",
                ),
                sighting(id = "low", status = SightingStatus.PENDING, reporterId = "low-reporter"),
                sighting(
                    id = "trusted",
                    status = SightingStatus.PENDING,
                    reporterId = "trusted-reporter",
                ),
                sighting(
                    id = "very-trusted",
                    status = SightingStatus.PENDING,
                    reporterId = "very-trusted-reporter",
                ),
            )
        trustRepository.setTrust("new-reporter", TrustScore(score = 0.9, judged = 2))
        trustRepository.setTrust("low-reporter", TrustScore(score = 0.39, judged = 3))
        trustRepository.setTrust("trusted-reporter", TrustScore(score = 0.4, judged = 3))
        trustRepository.setTrust("very-trusted-reporter", TrustScore(score = 0.76, judged = 3))
        alertRepository.publishAlert(alert)
        for (sighting in sightings) {
          sightingRepository.reportSighting(sighting)
        }
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertEquals(
            mapOf(
                "new-reporter" to TrustLevel.NEW,
                "low-reporter" to TrustLevel.LOW,
                "trusted-reporter" to TrustLevel.TRUSTED,
                "very-trusted-reporter" to TrustLevel.VERY_TRUSTED,
            ),
            viewModel.uiState.value.reporterTrustLevels,
        )

        trustRepository.setTrust("new-reporter", TrustScore(score = 0.4, judged = 3))
        sightingRepository.setSightingStatus("new", SightingStatus.CONFIRMED).getOrThrow()
        advanceUntilIdle()

        assertEquals(
            TrustLevel.TRUSTED,
            viewModel.uiState.value.reporterTrustLevels["new-reporter"],
        )
      }

  @Test
  fun trustLoadFailure_keepsSightingsWithoutLevels() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        trustRepository.failure = IllegalStateException("offline")
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertEquals(listOf(sighting), viewModel.uiState.value.sightings)
        assertTrue(viewModel.uiState.value.reporterTrustLevels.isEmpty())
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun initialState_isLoadingUntilAlertLoaded() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)

        assertTrue(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.alert)

        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
      }

  @Test
  fun dismiss_updatesStatusToDismissed() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.dismiss(sighting.id)
        advanceUntilIdle()

        assertEquals(SightingStatus.DISMISSED, viewModel.uiState.value.sightings.single().status)
      }

  @Test
  fun hiddenSighting_staysInOwnerListAndIsRestorable() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        trustRepository.hideByVotes(sighting.id)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        assertEquals(
            listOf(sighting.copy(status = SightingStatus.VOTED_FALSE)),
            viewModel.uiState.value.hiddenSightings,
        )
        assertTrue(viewModel.uiState.value.mapSightings.isEmpty())

        viewModel.restore(sighting.id)
        advanceUntilIdle()

        assertEquals(SightingStatus.PENDING, viewModel.uiState.value.sightings.single().status)
        assertTrue(viewModel.uiState.value.hiddenSightings.isEmpty())
        // The penalty of the reporter is cancelled
        val trust = trustRepository.getTrust(sighting.reporterId).getOrThrow()
        assertEquals(TrustScore.INITIAL.score, trust.score, 1e-9)
        assertEquals(0, trust.falseSightings)
      }

  @Test
  fun hiddenSighting_countsTheUsersWhoFlaggedIt_andForgetsItOnceRestored() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val hidden = sighting(status = SightingStatus.PENDING)
        val pending = sighting(id = "sighting-2", status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(hidden)
        sightingRepository.reportSighting(pending)
        // Hidden by the votes, with the reporter's penalty, so it can be restored (#500)
        trustRepository.hideByVotes(hidden.id)
        listOf("voter-1", "voter-2", "voter-3").forEach { voteRepository.castVote(hidden.id, it) }
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        // Only hidden sightings get a count, and "Latest sightings" leaves them out
        assertEquals(mapOf(hidden.id to 3), viewModel.uiState.value.hiddenVoteCounts)
        assertEquals(listOf(pending), viewModel.uiState.value.latestSightings)

        viewModel.restore(hidden.id)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hiddenVoteCounts.isEmpty())
      }

  @Test
  fun hiddenSighting_voteCountReadFails_staysHiddenWithoutCount() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val hidden = sighting(status = SightingStatus.VOTED_FALSE)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(hidden)
        voteRepository.failure = IllegalStateException("offline")
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        assertEquals(listOf(hidden), viewModel.uiState.value.hiddenSightings)
        assertTrue(viewModel.uiState.value.hiddenVoteCounts.isEmpty())
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun restoreFailure_keepsHiddenSighting() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        trustRepository.hideByVotes(sighting.id)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        trustRepository.failure = IllegalStateException()

        viewModel.restore(sighting.id)
        advanceUntilIdle()

        assertEquals(SightingStatus.VOTED_FALSE, viewModel.uiState.value.sightings.single().status)
        assertEquals(MyAlertViewModel.RESTORE_FAILED, viewModel.uiState.value.errorMessage)
      }

  @Test
  fun likelyArea_isNullAfterConfirmedSightingIsDismissed() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.confirm(sighting.id)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.likelyArea)

        viewModel.dismiss(sighting.id)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.likelyArea)
      }

  @Test
  fun likelyArea_isNullWhenOnlyPendingSightings() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        sightingRepository.reportSighting(sighting(status = SightingStatus.PENDING))
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertNull(viewModel.uiState.value.likelyArea)
      }

  @Test
  fun newSightingEmittedLater_isAddedWithoutReload() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val firstSighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(firstSighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        val secondSighting = sighting(id = "sighting-2", status = SightingStatus.PENDING)

        sightingRepository.reportSighting(secondSighting)
        advanceUntilIdle()

        assertEquals(
            setOf(firstSighting.id, secondSighting.id),
            viewModel.uiState.value.sightings.map { it.id }.toSet(),
        )
      }

  @Test
  fun statusFailure_errorMessageSurvivesNextSightingsEmission() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val firstSighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(firstSighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        sightingRepository.statusFailure = IllegalStateException("offline")

        viewModel.confirm(firstSighting.id)
        advanceUntilIdle()
        sightingRepository.reportSighting(
            sighting(id = "sighting-2", status = SightingStatus.PENDING)
        )
        advanceUntilIdle()

        assertEquals("offline", viewModel.uiState.value.errorMessage)
      }

  @Test
  fun alertNotFound_showsError() =
      runTest(testDispatcher) {
        signIn()
        val viewModel = viewModel("missing")

        advanceUntilIdle()

        assertEquals(MyAlertViewModel.ALERT_NOT_FOUND, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.alert)
      }

  @Test
  fun alertRepositoryFailure_showsError() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        alertRepository.failure = IllegalStateException()
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertEquals(MyAlertViewModel.LOAD_FAILED, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.alert)
      }

  @Test
  fun sightingsObservationFailure_showsError() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        sightingRepository.observeFailure = IllegalStateException()
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertEquals(
            MyAlertViewModel.SIGHTINGS_LOAD_FAILED,
            viewModel.uiState.value.errorMessage,
        )
      }

  @Test
  fun sightingsFailureWithMessage_isClearedBySuccessfulEmission() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        sightingRepository.emitObservationFailure(IllegalStateException("permission denied"))
        advanceUntilIdle()
        assertEquals("permission denied", viewModel.uiState.value.errorMessage)

        val sighting = sighting(status = SightingStatus.PENDING)
        sightingRepository.emitObservationSuccess(listOf(sighting))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(listOf(sighting), viewModel.uiState.value.sightings)
      }

  @Test
  fun sightingsFailureWithoutMessage_isClearedBySuccessfulEmission() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        sightingRepository.emitObservationFailure(IllegalStateException())
        advanceUntilIdle()
        assertEquals(
            MyAlertViewModel.SIGHTINGS_LOAD_FAILED,
            viewModel.uiState.value.errorMessage,
        )

        val sighting = sighting(status = SightingStatus.PENDING)
        sightingRepository.emitObservationSuccess(listOf(sighting))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(listOf(sighting), viewModel.uiState.value.sightings)
      }

  @Test
  fun sightingsRecovery_doesNotClearStatusUpdateError() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        sightingRepository.statusFailure = IllegalStateException("offline")

        viewModel.confirm(sighting.id)
        advanceUntilIdle()
        assertEquals("offline", viewModel.uiState.value.errorMessage)

        sightingRepository.emitObservationSuccess(listOf(sighting))
        advanceUntilIdle()

        assertEquals("offline", viewModel.uiState.value.errorMessage)
      }

  @Test
  fun markFound_failure_showsErrorAndStaysOpen() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        alertRepository.failure = IllegalStateException("offline")

        viewModel.markFound()
        advanceUntilIdle()

        assertEquals("offline", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isClosed)
        assertFalse(viewModel.uiState.value.showFoundNextSteps)
        assertEquals(AlertStatus.OPEN, viewModel.uiState.value.alert?.status)
        // Back to idle: the owner can try again
        assertFalse(viewModel.uiState.value.isClosing)
        assertTrue(viewModel.uiState.value.canMarkFound)
      }

  @Test
  fun unauthenticatedUser_getsNotOwnerError() =
      runTest(testDispatcher) {
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertEquals(MyAlertViewModel.NOT_OWNER, viewModel.uiState.value.errorMessage)
        assertNull(viewModel.uiState.value.alert)
      }

  @Test
  fun nonOwner_cannotConfirmDismissOrMarkFound() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert(ownerId = "someone-else")
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.confirm(sighting.id)
        viewModel.dismiss(sighting.id)
        viewModel.markFound()
        advanceUntilIdle()

        assertEquals(SightingStatus.PENDING, sightingRepository.reportedSightings.single().status)
        assertEquals(AlertStatus.OPEN, alertRepository.publishedAlerts.single().status)
        assertFalse(viewModel.uiState.value.isClosed)
      }

  @Test
  fun closedAlert_setsIsClosedOnLoad() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert().copy(status = AlertStatus.CLOSED, closedAtMillis = NOW - 1)
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isClosed)
        assertFalse(viewModel.uiState.value.showFoundNextSteps)
        assertEquals(alert, viewModel.uiState.value.alert)
      }

  @Test
  fun closedAlert_ignoresConfirmDismissAndMarkFound() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert().copy(status = AlertStatus.CLOSED, closedAtMillis = NOW - 1)
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.confirm(sighting.id)
        viewModel.dismiss(sighting.id)
        viewModel.markFound()
        advanceUntilIdle()

        assertEquals(SightingStatus.PENDING, sightingRepository.reportedSightings.single().status)
        assertEquals(alert, viewModel.uiState.value.alert)
        assertTrue(viewModel.uiState.value.isClosed)
      }

  @Test
  fun nonOwnerGetsErrorAndCannotLoadAlert() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert(ownerId = "someone-else")
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        assertNull(viewModel.uiState.value.alert)
        assertEquals(MyAlertViewModel.NOT_OWNER, viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.sightings.isEmpty())
      }

  @Test
  fun statusUpdateFailuresShowErrorWithoutChangingSightingStatuses() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val pending = sighting(id = "pending", status = SightingStatus.PENDING)
        val confirmed = sighting(id = "confirmed", status = SightingStatus.CONFIRMED)
        sightingRepository.reportSighting(pending)
        sightingRepository.reportSighting(confirmed)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        sightingRepository.statusFailure = IllegalStateException("offline")

        viewModel.confirm(pending.id)
        advanceUntilIdle()

        assertEquals("offline", viewModel.uiState.value.errorMessage)
        assertEquals(
            SightingStatus.PENDING,
            viewModel.uiState.value.sightings.first { it.id == pending.id }.status,
        )

        viewModel.dismiss(confirmed.id)
        advanceUntilIdle()

        assertEquals("offline", viewModel.uiState.value.errorMessage)
        assertEquals(
            SightingStatus.CONFIRMED,
            viewModel.uiState.value.sightings.first { it.id == confirmed.id }.status,
        )
      }

  @Test
  fun markFound_success_closesAlertAndSetsNavigationFlag() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.markFound()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isClosed)
        assertEquals(AlertStatus.CLOSED, viewModel.uiState.value.alert?.status)
        assertEquals(NOW, viewModel.uiState.value.alert?.closedAtMillis)
        assertFalse(viewModel.uiState.value.isClosing)
        assertFalse(viewModel.uiState.value.canMarkFound)
        assertTrue(viewModel.uiState.value.showFoundNextSteps)
      }

  @Test
  fun markFound_whileClosing_setsIsClosingAndDisablesMarkFound() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val gated = GatedCloseRepository(alertRepository)
        val viewModel = viewModel(alert.id, alertRepository = gated)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canMarkFound)

        viewModel.markFound()
        runCurrent()

        // closeAlert has been called and is still waiting for the gate
        assertEquals(1, gated.closeCalls)
        assertTrue(viewModel.uiState.value.isClosing)
        assertFalse(viewModel.uiState.value.canMarkFound)
        assertFalse(viewModel.uiState.value.isClosed)

        gated.gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isClosing)
        assertTrue(viewModel.uiState.value.isClosed)
      }

  @Test
  fun markFound_doubleTap_closesTheAlertOnce() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val gated = GatedCloseRepository(alertRepository)
        val viewModel = viewModel(alert.id, alertRepository = gated)
        advanceUntilIdle()

        viewModel.markFound()
        runCurrent()
        // The first close is in flight: only the isClosing guard can reject this tap
        viewModel.markFound()
        gated.gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, gated.closeCalls)
        assertTrue(viewModel.uiState.value.isClosed)
        assertFalse(viewModel.uiState.value.isClosing)
      }

  @Test
  fun confirmAndDismiss_whileClosing_areIgnored() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val gated = GatedCloseRepository(alertRepository)
        val viewModel = viewModel(alert.id, alertRepository = gated)
        advanceUntilIdle()

        viewModel.markFound()
        runCurrent()
        viewModel.confirm(sighting.id)
        viewModel.dismiss(sighting.id)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isClosing)
        assertEquals(SightingStatus.PENDING, sightingRepository.reportedSightings.single().status)
        gated.gate.complete(Unit)
      }

  @Test
  fun canMarkFound_alreadyClosedAlert_isFalse() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert().copy(status = AlertStatus.CLOSED, closedAtMillis = NOW - 1)
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)

        advanceUntilIdle()

        // Loaded, so it is false because the alert is closed, not because it is missing
        assertEquals(alert, viewModel.uiState.value.alert)
        assertFalse(viewModel.uiState.value.canMarkFound)
      }

  @Test
  fun reloadAfterFound_closedAlert_showsFoundNextSteps() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        // The found form closed it
        alertRepository.closeAlert(alert.id, FoundDetails()).getOrThrow()

        viewModel.reloadAfterFound()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isClosed)
        assertTrue(viewModel.uiState.value.showFoundNextSteps)
        assertEquals(AlertStatus.CLOSED, viewModel.uiState.value.alert?.status)
      }

  @Test
  fun reloadAfterFound_openAlert_doesNotShowFoundNextSteps() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        alertRepository.publishAlert(alert)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.reloadAfterFound()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isClosed)
        assertFalse(viewModel.uiState.value.showFoundNextSteps)
      }

  /** Delegates to [delegate], but [closeAlert] waits for [gate], so a close stays in flight. */
  private class GatedCloseRepository(private val delegate: AlertRepository) :
      AlertRepository by delegate {
    val gate = CompletableDeferred<Unit>()
    var closeCalls = 0

    override suspend fun closeAlert(alertId: String, found: FoundDetails): Result<Unit> {
      closeCalls++
      gate.await()
      return delegate.closeAlert(alertId, found)
    }
  }

  @Test
  fun placeName_isWhereThePetWasLastSeen() =
      runTest(testDispatcher) {
        signIn()
        alertRepository.publishAlert(alert())
        val viewModel = viewModel("alert-1", FakeAddressRepository(name = "Plainpalais, Geneva"))
        advanceUntilIdle()

        assertEquals("Plainpalais, Geneva", viewModel.uiState.value.placeName)
      }

  @Test
  fun placeName_whenThePlaceCantBeNamed_isNull() =
      runTest(testDispatcher) {
        signIn()
        alertRepository.publishAlert(alert())
        val addressRepository =
            FakeAddressRepository().apply { failure = NoSuchElementException("no name") }
        val viewModel = viewModel("alert-1", addressRepository)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.placeName)
        assertEquals("alert-1", viewModel.uiState.value.alert?.id)
      }

  @Test
  fun streetNames_nameEachSighting() =
      runTest(testDispatcher) {
        signIn()
        alertRepository.publishAlert(alert())
        val sighting = sighting(status = SightingStatus.PENDING)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel("alert-1", FakeAddressRepository(street = "Rue de Veyrier"))
        advanceUntilIdle()

        assertEquals(mapOf(sighting.id to "Rue de Veyrier"), viewModel.uiState.value.streetNames)
        assertEquals(NOW, viewModel.uiState.value.nowMillis)
      }

  @Test
  fun streetNames_whenTheGeocoderFails_stayEmptyWithoutError() =
      runTest(testDispatcher) {
        signIn()
        alertRepository.publishAlert(alert())
        sightingRepository.reportSighting(sighting(status = SightingStatus.PENDING))
        val addressRepository =
            FakeAddressRepository().apply { failure = NoSuchElementException("no street") }
        val viewModel = viewModel("alert-1", addressRepository)
        advanceUntilIdle()

        // Without a street, the card shows the coordinates, and nothing fails
        assertTrue(viewModel.uiState.value.streetNames.isEmpty())
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun streetNames_areAskedForOncePerSighting() =
      runTest(testDispatcher) {
        signIn()
        alertRepository.publishAlert(alert())
        sightingRepository.reportSighting(sighting(status = SightingStatus.PENDING))
        val addressRepository = FakeAddressRepository()
        viewModel("alert-1", addressRepository)
        advanceUntilIdle()

        sightingRepository.reportSighting(sighting(id = "s-2", status = SightingStatus.PENDING))
        advanceUntilIdle()

        // The second snapshot asks only for the new sighting's street
        assertEquals(2, addressRepository.streetCalls)
      }

  @Test
  fun streetNames_whenTheGeocoderFails_areNotAskedForAgain() =
      runTest(testDispatcher) {
        signIn()
        alertRepository.publishAlert(alert())
        sightingRepository.reportSighting(sighting(status = SightingStatus.PENDING))
        val addressRepository =
            FakeAddressRepository().apply { failure = NoSuchElementException("no street") }
        viewModel("alert-1", addressRepository)
        advanceUntilIdle()

        sightingRepository.reportSighting(sighting(id = "s-2", status = SightingStatus.PENDING))
        advanceUntilIdle()

        // The failed sighting is not retried on the next snapshot
        assertEquals(2, addressRepository.streetCalls)
      }

  private suspend fun signIn() {
    authRepository.signInWithGoogle("token")
  }

  private fun viewModel(
      alertId: String,
      addressRepository: FakeAddressRepository? = null,
      alertRepository: AlertRepository = this.alertRepository,
      smartLocationRepository: SmartLocationRepository? = null,
  ) =
      MyAlertViewModel(
          alertId = alertId,
          alertRepository = alertRepository,
          sightingRepository = sightingRepository,
          trustRepository = trustRepository,
          authRepository = authRepository,
          now = { NOW },
          addressRepository = addressRepository,
          voteRepository = voteRepository,
          smartLocationRepository = smartLocationRepository,
      )

  // ===================== Smart location =====================

  private val suggestion =
      SmartLocationSuggestion(
          place = Place(PlaceKind.PARK, "Parc", Location(46.211, 6.111), 40, "N"),
          confidence = Confidence.HIGH,
          reason = "Shy cats hide in quiet parks.",
      )

  private val smartLocation = FakeSmartLocationRepository(Result.success(suggestion))

  /** The owner's open alert, loaded, with one confirmed sighting (so a likely area). */
  private suspend fun TestScope.loadedWithConfirmedSighting(
      repository: SmartLocationRepository? = smartLocation,
  ): MyAlertViewModel {
    signIn()
    alertRepository.publishAlert(alert())
    sightingRepository.reportSighting(sighting(status = SightingStatus.CONFIRMED))
    val viewModel = viewModel("alert-1", smartLocationRepository = repository)
    advanceUntilIdle()
    return viewModel
  }

  @Test
  fun smartLocation_noConfirmedSighting_isUnavailable() =
      runTest(testDispatcher) {
        signIn()
        alertRepository.publishAlert(alert())
        sightingRepository.reportSighting(sighting(status = SightingStatus.PENDING))
        val viewModel = viewModel("alert-1", smartLocationRepository = smartLocation)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canAskSmartLocation)
        viewModel.askSmartLocation()
        advanceUntilIdle()

        assertTrue(smartLocation.requests.isEmpty())
        assertEquals(SmartLocationState.Idle, viewModel.uiState.value.smartLocation)
      }

  @Test
  fun smartLocation_ready_thenLoading_thenSuggestion() =
      runTest(testDispatcher) {
        val viewModel = loadedWithConfirmedSighting()
        assertTrue(viewModel.uiState.value.canAskSmartLocation)

        viewModel.askSmartLocation()
        assertEquals(SmartLocationState.Loading, viewModel.uiState.value.smartLocation)
        assertFalse(viewModel.uiState.value.canAskSmartLocation)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(
            SmartLocationState.Suggested(suggestion, basedOn = setOf("sighting-1")),
            state.smartLocation,
        )
        assertFalse(state.isSmartLocationStale)
        assertTrue(state.canAskSmartLocation)
        val (alert, sightings, likelyArea) = smartLocation.requests.single()
        assertEquals("alert-1", alert.id)
        assertEquals(state.sightings, sightings)
        assertEquals(state.likelyArea, likelyArea)
      }

  @Test
  fun smartLocation_doubleTap_asksOnce() =
      runTest(testDispatcher) {
        val viewModel = loadedWithConfirmedSighting()

        viewModel.askSmartLocation()
        viewModel.askSmartLocation()
        advanceUntilIdle()

        assertEquals(1, smartLocation.requests.size)
      }

  @Test
  fun smartLocation_failure_showsAFixedMessage_andCanBeAskedAgain() =
      runTest(testDispatcher) {
        smartLocation.result = Result.failure(IllegalStateException("Quota exceeded for gemini"))
        val viewModel = loadedWithConfirmedSighting()

        viewModel.askSmartLocation()
        advanceUntilIdle()

        assertEquals(
            SmartLocationState.Failed(MyAlertViewModel.SMART_LOCATION_FAILED),
            viewModel.uiState.value.smartLocation,
        )
        assertNull(viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.canAskSmartLocation)
      }

  @Test
  fun smartLocation_newConfirmedSighting_makesTheSuggestionStale() =
      runTest(testDispatcher) {
        val viewModel = loadedWithConfirmedSighting()
        viewModel.askSmartLocation()
        advanceUntilIdle()

        sightingRepository.reportSighting(
            sighting(id = "sighting-2", status = SightingStatus.CONFIRMED)
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isSmartLocationStale)
        assertTrue(state.smartLocation is SmartLocationState.Suggested)
        assertTrue(state.canAskSmartLocation)
      }

  @Test
  fun smartLocation_newPendingSighting_keepsTheSuggestionFresh() =
      runTest(testDispatcher) {
        val viewModel = loadedWithConfirmedSighting()
        viewModel.askSmartLocation()
        advanceUntilIdle()

        sightingRepository.reportSighting(
            sighting(id = "sighting-2", status = SightingStatus.PENDING)
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSmartLocationStale)
      }

  @Test
  fun smartLocation_signedOut_isIgnored() =
      runTest(testDispatcher) {
        val viewModel = loadedWithConfirmedSighting()

        authRepository.signOut()
        viewModel.askSmartLocation()
        advanceUntilIdle()

        assertTrue(smartLocation.requests.isEmpty())
        assertEquals(SmartLocationState.Idle, viewModel.uiState.value.smartLocation)
      }

  @Test
  fun smartLocation_closedAlert_isUnavailable() =
      runTest(testDispatcher) {
        val viewModel = loadedWithConfirmedSighting()
        viewModel.markFound()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canAskSmartLocation)
        viewModel.askSmartLocation()
        advanceUntilIdle()
        assertTrue(smartLocation.requests.isEmpty())
      }

  @Test
  fun smartLocation_withoutARepository_isIgnored() =
      runTest(testDispatcher) {
        val viewModel = loadedWithConfirmedSighting(repository = null)

        viewModel.askSmartLocation()
        advanceUntilIdle()

        assertEquals(SmartLocationState.Idle, viewModel.uiState.value.smartLocation)
      }

  @Test
  fun confirm_dismiss_confirm_countsTheSightingOnceForTrust() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.confirm(sighting.id)
        advanceUntilIdle()
        viewModel.dismiss(sighting.id)
        advanceUntilIdle()
        assertEquals(SightingStatus.DISMISSED, viewModel.uiState.value.sightings.single().status)
        viewModel.confirm(sighting.id)
        advanceUntilIdle()

        assertEquals(SightingStatus.CONFIRMED, viewModel.uiState.value.sightings.single().status)
        assertEquals(mapOf(sighting.id to Verdict.CONFIRMED), trustRepository.verdicts)
        assertEquals(
            TrustScore.INITIAL.after(Verdict.CONFIRMED),
            trustRepository.getTrust(sighting.reporterId).getOrThrow(),
        )
      }

  @Test
  fun dismiss_doesNotChangeTheReporterTrust() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.dismiss(sighting.id)
        advanceUntilIdle()

        assertEquals(SightingStatus.DISMISSED, viewModel.uiState.value.sightings.single().status)
        assertTrue(trustRepository.verdicts.isEmpty())
        assertEquals(TrustScore.INITIAL, trustRepository.getTrust(sighting.reporterId).getOrThrow())
      }

  @Test
  fun dismiss_failureWithoutMessage_showsTheDismissError() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        sightingRepository.statusFailure = IllegalStateException()

        viewModel.dismiss(sighting.id)
        advanceUntilIdle()

        assertEquals(MyAlertViewModel.DISMISS_FAILED, viewModel.uiState.value.errorMessage)
        assertEquals(SightingStatus.PENDING, viewModel.uiState.value.sightings.single().status)
      }

  @Test
  fun confirm_trustFailure_showsErrorAndChangesNothing() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING).copy(seenAtMillis = NOW + HOUR)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        trustRepository.failure = IllegalStateException()

        viewModel.confirm(sighting.id)
        advanceUntilIdle()

        assertEquals(MyAlertViewModel.CONFIRM_FAILED, viewModel.uiState.value.errorMessage)
        assertEquals(SightingStatus.PENDING, viewModel.uiState.value.sightings.single().status)
        assertEquals(alert, alertRepository.getAlertById(alert.id).getOrThrow())
        assertTrue(trustRepository.verdicts.isEmpty())
      }

  @Test
  fun confirm_newerSighting_movesTheAlertLastSeenPlace() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING).copy(seenAtMillis = NOW + HOUR)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.confirm(sighting.id)
        advanceUntilIdle()

        val moved = alert.copy(lastKnownLocation = sighting.location, lastSeenAtMillis = NOW + HOUR)
        assertEquals(moved, viewModel.uiState.value.alert)
        assertEquals(moved, alertRepository.getAlertById(alert.id).getOrThrow())
      }

  @Test
  fun confirm_olderSighting_keepsTheAlertLastSeenPlace() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert().copy(lastSeenAtMillis = NOW + 2 * HOUR)
        val sighting = sighting(status = SightingStatus.PENDING).copy(seenAtMillis = NOW + HOUR)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.confirm(sighting.id)
        advanceUntilIdle()

        assertEquals(SightingStatus.CONFIRMED, viewModel.uiState.value.sightings.single().status)
        assertEquals(alert, viewModel.uiState.value.alert)
        assertEquals(alert, alertRepository.getAlertById(alert.id).getOrThrow())
      }

  @Test
  fun dismiss_newerSighting_keepsTheAlertLastSeenPlace() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING).copy(seenAtMillis = NOW + HOUR)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()

        viewModel.dismiss(sighting.id)
        advanceUntilIdle()

        assertEquals(alert, alertRepository.getAlertById(alert.id).getOrThrow())
      }

  @Test
  fun confirm_statusFailure_doesNotMoveTheAlert() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING).copy(seenAtMillis = NOW + HOUR)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        sightingRepository.statusFailure = IllegalStateException("offline")

        viewModel.confirm(sighting.id)
        advanceUntilIdle()

        assertEquals(alert, alertRepository.getAlertById(alert.id).getOrThrow())
        assertEquals("offline", viewModel.uiState.value.errorMessage)
      }

  @Test
  fun confirm_lastSeenFailure_showsError() =
      runTest(testDispatcher) {
        signIn()
        val alert = alert()
        val sighting = sighting(status = SightingStatus.PENDING).copy(seenAtMillis = NOW + HOUR)
        alertRepository.publishAlert(alert)
        sightingRepository.reportSighting(sighting)
        val viewModel = viewModel(alert.id)
        advanceUntilIdle()
        alertRepository.failure = IllegalStateException()

        viewModel.confirm(sighting.id)
        advanceUntilIdle()

        assertEquals(MyAlertViewModel.LAST_SEEN_UPDATE_FAILED, viewModel.uiState.value.errorMessage)
        assertEquals(alert, viewModel.uiState.value.alert)
      }

  private fun alert(ownerId: String = OWNER_ID) =
      Alert(
          id = "alert-1",
          petId = "pet-1",
          ownerId = ownerId,
          lastKnownLocation = Location(latitude = 46.2, longitude = 6.1),
          lostAtMillis = NOW,
          petName = "Luna",
          petSpecies = Species.CAT,
      )

  private fun sighting(
      id: String = "sighting-1",
      status: SightingStatus,
      reporterId: String = "reporter-1",
  ) =
      Sighting(
          id = id,
          reporterId = reporterId,
          location = Location(latitude = 46.21, longitude = 6.11),
          seenAtMillis = NOW,
          species = Species.CAT,
          alertId = "alert-1",
          status = status,
      )

  private companion object {
    const val OWNER_ID = "fake_uid_from_token"
    const val NOW = 1_700_000_000_000L
    const val HOUR = 60 * 60 * 1000L
  }
}
