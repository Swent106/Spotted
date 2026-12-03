// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
        assertTrue(state.distanceKm != null)
      }

  @Test
  fun submit_savesFoundDetailsAndComputedValues() =
      runTest(dispatcher) {
        auth.signInWithGoogle("token")
        alerts.publishAlert(alert())
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.setHow(FoundHow.APP_SIGHTING)
        viewModel.setCondition(FoundCondition.FINE)
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isClosed)
        val closed = alerts.getAlertById(ALERT_ID).getOrThrow()
        assertEquals(FoundHow.APP_SIGHTING, closed?.found?.how)
        assertEquals(FoundCondition.FINE, closed?.found?.condition)
        assertEquals(2 * HOUR, closed?.found?.durationMillis)
        assertEquals(state.distanceKm, closed?.found?.distanceKm)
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
        val closed = alerts.getAlertById(ALERT_ID).getOrThrow()
        assertEquals(FoundDetails(), closed?.found)
      }

  private fun viewModel(): FoundFormViewModel =
      FoundFormViewModel(
          alertId = ALERT_ID,
          alertRepository = alerts,
          authRepository = auth,
          now = { NOW },
      )

  private fun alert(): Alert =
      Alert(
          id = ALERT_ID,
          petId = "pet-1",
          ownerId = OWNER_ID,
          lastKnownLocation = Location(46.01, 6.02),
          lostAtMillis = NOW - 2 * HOUR,
          status = AlertStatus.OPEN,
          petName = "Milo",
          petSpecies = Species.CAT,
          lostLocation = Location(46.0, 6.0),
      )

  private companion object {
    const val ALERT_ID = "alert-1"
    const val OWNER_ID = "fake_uid_from_token"
    const val HOUR = 3_600_000L
    const val NOW = 10 * HOUR
  }
}
