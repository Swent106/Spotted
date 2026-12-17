// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FoundFormViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private lateinit var alerts: FakeAlertRepository
  private lateinit var auth: FakeAuthRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    alerts = FakeAlertRepository(now = { NOW })
    auth = FakeAuthRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun load_closedAlertWithoutDetails_prefillsAndEnablesSend() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(Location(46.01, 6.02), state.foundLocation)
        // Lost 2 h before NOW, closed 1 h before NOW: lost for 1 h, whatever the time now
        assertEquals(HOUR, state.durationMillis)
        assertEquals(1.903, state.distanceKm!!, 0.01)
        assertNull(state.errorMessage)
        assertTrue(state.canSubmit)
        assertTrue(state.canSkip)
      }

  @Test
  fun submit_savesDetailsOnTheClosedAlert_andKeepsItsClosing() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        var clock = NOW
        val viewModel =
            FoundFormViewModel(
                alertId = ALERT_ID,
                alertRepository = alerts,
                authRepository = auth,
                now = { clock },
            )
        advanceUntilIdle()

        viewModel.setHow(FoundHow.APP_SIGHTING)
        viewModel.setCondition(FoundCondition.FINE)
        clock += 5 * HOUR
        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sent)
        assertFalse(viewModel.uiState.value.canSubmit)
        val saved = alerts.getAlertById(ALERT_ID).getOrThrow()!!
        assertEquals(
            FoundDetails(
                location = Location(46.01, 6.02),
                how = FoundHow.APP_SIGHTING,
                condition = FoundCondition.FINE,
                distanceKm = saved.found.distanceKm,
                // Counted until the alert closed, not until the form was sent 5 h later
                durationMillis = HOUR,
            ),
            saved.found,
        )
        assertEquals(1.903, saved.found.distanceKm!!, 0.01)
        assertEquals(AlertStatus.CLOSED, saved.status)
        assertEquals(NOW - HOUR, saved.closedAtMillis)
      }

  @Test
  fun submit_neverClosesTheAlertItself() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        val spy = SpyRepository(alerts)
        val viewModel =
            FoundFormViewModel(
                alertId = ALERT_ID,
                alertRepository = spy,
                authRepository = auth,
                now = { NOW },
            )
        advanceUntilIdle()
        spy.gate.complete(Unit)

        viewModel.submit()
        advanceUntilIdle()

        // #666: "Yes, Milo is home" closes the alert, the form only adds its details
        assertEquals(0, spy.closeCalls)
        assertEquals(1, spy.addCalls)
      }

  @Test
  fun closedWithoutClosingTime_countsTheDurationUntilNow() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert().copy(closedAtMillis = null))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(2 * HOUR, viewModel.uiState.value.durationMillis)
      }

  @Test
  fun missingLostLocation_hasMissingDistanceButKeepsDuration() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert().copy(lostLocation = null))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.distanceKm)
        assertEquals(HOUR, viewModel.uiState.value.durationMillis)
      }

  @Test
  fun load_openAlert_isRefusedAndNothingIsWritten() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert().copy(status = AlertStatus.OPEN, closedAtMillis = null))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(FoundFormViewModel.STILL_OPEN, viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.canSubmit)
        viewModel.submit()
        advanceUntilIdle()
        val alert = alerts.getAlertById(ALERT_ID).getOrThrow()!!
        assertEquals(AlertStatus.OPEN, alert.status)
        assertEquals(FoundDetails(), alert.found)
      }

  @Test
  fun load_detailsAlreadySaved_isRefusedAndKeepsThem() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        val first = FoundDetails(how = FoundHow.TAG_SCAN)
        alerts.publishAlert(closedAlert().copy(found = first))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(FoundFormViewModel.ALREADY_SAVED, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.canSubmit)
        // Leaving is always possible
        assertTrue(viewModel.uiState.value.canSkip)
        viewModel.setHow(FoundHow.OTHER)
        viewModel.submit()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.sent)
        assertEquals(first, alerts.getAlertById(ALERT_ID).getOrThrow()?.found)
      }

  @Test
  fun load_missingAlert_showsNotFound() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.alert)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(FoundFormViewModel.ALERT_NOT_FOUND, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.canSubmit)
      }

  @Test
  fun load_nonOwner_showsNotOwner() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert(ownerId = "someone-else"))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.foundLocation)
        assertEquals(FoundFormViewModel.NOT_OWNER, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.canSubmit)
      }

  @Test
  fun load_repositoryFailure_showsLoadError() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        alerts.failure = IllegalStateException("offline")
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.alert)
        assertEquals(FoundFormViewModel.LOAD_FAILED, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
      }

  @Test
  fun load_signedOut_showsNotOwner() =
      runTest(dispatcher) {
        alerts.publishAlert(closedAlert())
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(FoundFormViewModel.NOT_OWNER, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.canSubmit)
      }

  @Test
  fun setLocation_updatesFoundLocationAndDistance() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        val viewModel = viewModel()
        advanceUntilIdle()

        val location = Location(47.0, 7.0)
        viewModel.setLocation(location)

        assertEquals(location, viewModel.uiState.value.foundLocation)
        assertEquals(135.0, viewModel.uiState.value.distanceKm!!, 0.1)
      }

  @Test
  fun setLocationBeforeLoad_isIgnored() =
      runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.setLocation(Location(47.0, 7.0))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.foundLocation)
      }

  @Test
  fun submitWhileSubmitting_isIgnored_andSkipWaits() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        val spy = SpyRepository(alerts)
        val viewModel =
            FoundFormViewModel(
                alertId = ALERT_ID,
                alertRepository = spy,
                authRepository = auth,
                now = { NOW },
            )
        advanceUntilIdle()

        viewModel.submit()
        viewModel.submit()
        runCurrent()

        assertEquals(1, spy.addCalls)
        assertTrue(viewModel.uiState.value.isSubmitting)
        assertFalse(viewModel.uiState.value.canSkip)
        spy.gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sent)
      }

  @Test
  fun submit_failureKeepsFormOpenAndShowsError() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        val viewModel = viewModel()
        advanceUntilIdle()
        alerts.failure = IllegalStateException("save failed")

        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.sent)
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertTrue(viewModel.uiState.value.canSubmit)
        assertEquals(FoundFormViewModel.SAVE_FAILED, viewModel.uiState.value.errorMessage)
      }

  @Test
  fun submit_failureWithoutMessage_usesFallbackError() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(closedAlert())
        val viewModel = viewModel()
        advanceUntilIdle()
        alerts.failure = IllegalStateException()

        viewModel.submit()
        advanceUntilIdle()

        assertEquals(FoundFormViewModel.SAVE_FAILED, viewModel.uiState.value.errorMessage)
      }

  @Test
  fun submitBeforeLoad_isIgnored() =
      runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.sent)
        assertFalse(viewModel.uiState.value.isSubmitting)
      }

  /** Counts the writes; [addFoundDetails] waits for [gate], so a save stays in flight. */
  private class SpyRepository(private val delegate: FakeAlertRepository) :
      AlertRepository by delegate {
    val gate = CompletableDeferred<Unit>()
    var closeCalls = 0
    var addCalls = 0

    override suspend fun closeAlert(alertId: String, found: FoundDetails): Result<Unit> {
      closeCalls++
      return delegate.closeAlert(alertId, found)
    }

    override suspend fun addFoundDetails(alertId: String, found: FoundDetails): Result<Unit> {
      addCalls++
      gate.await()
      return delegate.addFoundDetails(alertId, found)
    }
  }

  private fun viewModel(): FoundFormViewModel =
      FoundFormViewModel(
          alertId = ALERT_ID,
          alertRepository = alerts,
          authRepository = auth,
          now = { NOW },
      )

  /** Closed by "Yes, Milo is home" 1 h before NOW, without found details yet. */
  private fun closedAlert(ownerId: String = auth.currentUser.value?.uid ?: ""): Alert =
      Alert(
          id = ALERT_ID,
          petId = "pet-1",
          ownerId = ownerId,
          lastKnownLocation = Location(46.01, 6.02),
          lostAtMillis = NOW - 2 * HOUR,
          status = AlertStatus.CLOSED,
          closedAtMillis = NOW - HOUR,
          petName = "Milo",
          petSpecies = Species.CAT,
          lostLocation = Location(46.0, 6.0),
      )

  private companion object {
    const val ALERT_ID = "alert-1"
    const val HOUR = 3_600_000L
    const val NOW = 10 * HOUR
  }
}
