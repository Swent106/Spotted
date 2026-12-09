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
  fun load_prefillsLastConfirmedSightingAndComputesValues() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(Location(46.01, 6.02), state.foundLocation)
        assertEquals(2 * HOUR, state.durationMillis)
        assertEquals(1.903, state.distanceKm!!, 0.01)
      }

  @Test
  fun submit_savesFoundDetailsAndComputedValues() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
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
        clock += HOUR
        viewModel.submit()
        clock += HOUR
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isClosed)
        assertTrue(state.sent)
        val closed = alerts.getAlertById(ALERT_ID).getOrThrow()
        assertEquals(FoundHow.APP_SIGHTING, closed?.found?.how)
        assertEquals(FoundCondition.FINE, closed?.found?.condition)
        assertEquals(3 * HOUR, closed?.found?.durationMillis)
        assertEquals(closed?.found?.durationMillis, state.durationMillis)
        assertEquals(1.903, closed?.found?.distanceKm!!, 0.01)
      }

  @Test
  fun missingLostLocation_hasMissingDistanceButKeepsDuration() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert().copy(lostLocation = null))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.distanceKm)
        assertEquals(2 * HOUR, viewModel.uiState.value.durationMillis)
      }

  @Test
  fun skip_closesWithoutFoundDetails() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.skip()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isClosed)
        assertTrue(viewModel.uiState.value.sent)
        val closed = alerts.getAlertById(ALERT_ID).getOrThrow()
        assertEquals(FoundDetails(), closed?.found)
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
        assertFalse(viewModel.uiState.value.canSkip)
      }

  @Test
  fun load_nonOwner_showsNotOwner() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert(ownerId = "someone-else"))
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
        alerts.publishAlert(alert())
        alerts.failure = IllegalStateException("offline")
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.alert)
        assertEquals("offline", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
      }

  @Test
  fun load_alreadyClosed_setsClosedWithoutEnablingActions() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert().copy(status = AlertStatus.CLOSED, closedAtMillis = NOW - HOUR))
        val gated = GatedCloseRepository(alerts)
        val viewModel =
            FoundFormViewModel(
                alertId = ALERT_ID,
                alertRepository = gated,
                authRepository = auth,
                now = { NOW },
            )
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isClosed)
        // Closed before the form opened: not sent from here, so no celebration
        assertFalse(viewModel.uiState.value.sent)
        assertFalse(viewModel.uiState.value.canSubmit)
        assertFalse(viewModel.uiState.value.canSkip)
        viewModel.submit()
        viewModel.skip()
        advanceUntilIdle()
        assertEquals(0, gated.closeCalls)
      }

  @Test
  fun load_signedOut_showsNotOwner() =
      runTest(dispatcher) {
        alerts.publishAlert(alert())
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(FoundFormViewModel.NOT_OWNER, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.canSubmit)
        assertFalse(viewModel.uiState.value.canSkip)
      }

  @Test
  fun setLocation_updatesFoundLocationAndDistance() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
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
  fun submitAndSkipWhileSubmitting_areIgnored() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
        val gated = GatedCloseRepository(alerts)
        val viewModel =
            FoundFormViewModel(
                alertId = ALERT_ID,
                alertRepository = gated,
                authRepository = auth,
                now = { NOW },
            )
        advanceUntilIdle()

        viewModel.submit()
        viewModel.submit()
        viewModel.skip()
        runCurrent()

        assertEquals(1, gated.closeCalls)
        assertTrue(viewModel.uiState.value.isSubmitting)
        gated.gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isClosed)
      }

  @Test
  fun submit_failureKeepsFormOpenAndShowsError() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
        val viewModel = viewModel()
        advanceUntilIdle()
        alerts.failure = IllegalStateException("close failed")

        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isClosed)
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals("close failed", viewModel.uiState.value.errorMessage)
      }

  @Test
  fun skip_failureKeepsFormOpenAndUsesFallbackError() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
        val viewModel = viewModel()
        advanceUntilIdle()
        alerts.failure = IllegalStateException()

        viewModel.skip()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isClosed)
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals(FoundFormViewModel.CLOSE_FAILED, viewModel.uiState.value.errorMessage)
      }

  @Test
  fun submitBeforeLoad_isIgnored() =
      runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.submit()
        viewModel.skip()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isClosed)
        assertFalse(viewModel.uiState.value.isSubmitting)
      }

  private class GatedCloseRepository(private val delegate: FakeAlertRepository) :
      AlertRepository by delegate {
    val gate = CompletableDeferred<Unit>()
    var closeCalls = 0

    override suspend fun closeAlert(alertId: String, found: FoundDetails): Result<Unit> {
      closeCalls++
      gate.await()
      return delegate.closeAlert(alertId, found)
    }
  }

  private fun viewModel(): FoundFormViewModel =
      FoundFormViewModel(
          alertId = ALERT_ID,
          alertRepository = alerts,
          authRepository = auth,
          now = { NOW },
      )

  private fun alert(ownerId: String = auth.currentUser.value?.uid ?: ""): Alert =
      Alert(
          id = ALERT_ID,
          petId = "pet-1",
          ownerId = ownerId,
          lastKnownLocation = Location(46.01, 6.02),
          lostAtMillis = NOW - 2 * HOUR,
          status = AlertStatus.OPEN,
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
