// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.thanks

import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeNetworkMonitor
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.fakes.FakeThanksRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.thanks.Thanks
import com.android.spotted.model.thanks.ThanksRepository
import com.android.spotted.ui.components.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
class ThanksViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private lateinit var alertRepository: FakeAlertRepository
  private lateinit var sightingRepository: FakeSightingRepository
  private lateinit var thanksRepository: FakeThanksRepository
  private lateinit var authRepository: FakeAuthRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    alertRepository = FakeAlertRepository()
    sightingRepository = FakeSightingRepository()
    thanksRepository = FakeThanksRepository()
    authRepository = FakeAuthRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  // --- Loading ---

  @Test
  fun load_listsEachConfirmedHelperOnce_withTheirLatestSighting() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-old", "alice", seenAtMillis = NOW - 2 * HOUR))
        report(sighting("s-new", "alice", seenAtMillis = NOW - HOUR, photoUrl = "alice.jpg"))
        report(sighting("s-bob", "bob", seenAtMillis = NOW - 3 * HOUR))

        val state = loadedViewModel().uiState.value

        assertFalse(state.isLoading)
        assertNull(state.loadErrorMessage)
        assertEquals(
            listOf(
                ThankableHelper("alice", "s-new", "alice.jpg", NOW - HOUR, confirmedSightings = 2),
                ThankableHelper("bob", "s-bob", null, NOW - 3 * HOUR, confirmedSightings = 1),
            ),
            state.helpers,
        )
        assertFalse(state.canSubmit)
      }

  @Test
  fun load_skipsUnconfirmedSightingsAndTheOwner() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "pending", status = SightingStatus.PENDING))
        report(sighting("s-2", "dismissed", status = SightingStatus.DISMISSED))
        report(sighting("s-3", "votedFalse", status = SightingStatus.VOTED_FALSE))
        report(sighting("s-4", OWNER_ID))
        report(sighting("s-5", "alice"))

        val helpers = loadedViewModel().uiState.value.helpers

        assertEquals(listOf("alice"), helpers.map { it.helperId })
      }

  @Test
  fun load_noConfirmedSighting_isEmpty() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice", status = SightingStatus.PENDING))

        val state = loadedViewModel().uiState.value

        assertTrue(state.isEmpty)
        assertFalse(state.canSubmit)
      }

  @Test
  fun load_alreadyThankedHelper_isShownThanked() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        report(sighting("s-2", "bob"))
        thanksRepository.thank(thanksFor("alice", "s-1")).getOrThrow()

        val helpers = loadedViewModel().uiState.value.helpers

        assertEquals(
            mapOf("alice" to true, "bob" to false),
            helpers.associate { it.helperId to it.thanked },
        )
      }

  @Test
  fun load_thanksReadFails_stillListsTheHelpers() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        thanksRepository.failure = IllegalStateException("offline")

        val state = loadedViewModel().uiState.value

        assertNull(state.loadErrorMessage)
        assertEquals(listOf("alice"), state.helpers.map { it.helperId })
        assertFalse(state.helpers.single().thanked)
      }

  @Test
  fun load_alertReadFails_showsError() =
      runTest(testDispatcher) {
        givenClosedAlert()
        alertRepository.failure = IllegalStateException("offline")

        assertLoadError(ThanksViewModel.LOAD_FAILED)
      }

  @Test
  fun load_sightingsReadFails_showsError() =
      runTest(testDispatcher) {
        givenClosedAlert()
        sightingRepository.queryFailure = IllegalStateException("offline")

        assertLoadError(ThanksViewModel.LOAD_FAILED)
      }

  @Test
  fun load_missingAlert_showsError() =
      runTest(testDispatcher) {
        signIn()

        assertLoadError(ThanksViewModel.ALERT_NOT_FOUND)
      }

  @Test
  fun retry_afterALoadFailure_loadsTheHelpers() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        sightingRepository.queryFailure = IllegalStateException("offline")
        val viewModel = loadedViewModel()
        assertEquals(ThanksViewModel.LOAD_FAILED, viewModel.uiState.value.loadErrorMessage)

        sightingRepository.queryFailure = null
        viewModel.retry()
        assertTrue(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.loadErrorMessage)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(listOf("alice"), viewModel.uiState.value.helpers.map { it.helperId })
      }

  @Test
  fun retry_onceLoaded_isIgnored() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val viewModel = loadedViewModel()
        viewModel.toggle("alice")

        viewModel.retry()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.helpers.single().selected)
      }

  @Test
  fun load_signedOut_isRefused() =
      runTest(testDispatcher) {
        givenClosedAlert()
        authRepository.signOut()

        assertLoadError(ThanksViewModel.NOT_SIGNED_IN)
      }

  @Test
  fun load_someoneElsesAlert_isRefused() =
      runTest(testDispatcher) {
        givenClosedAlert(ownerId = "someone-else")
        report(sighting("s-1", "alice"))

        assertLoadError(ThanksViewModel.NOT_OWNER)
      }

  @Test
  fun load_openAlert_isRefused() =
      runTest(testDispatcher) {
        givenClosedAlert(status = AlertStatus.OPEN)
        report(sighting("s-1", "alice"))

        assertLoadError(ThanksViewModel.NOT_CLOSED)
      }

  // --- Selecting ---

  @Test
  fun toggle_selectsThenUnselects() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val viewModel = loadedViewModel()

        viewModel.toggle("alice")
        assertTrue(viewModel.uiState.value.helpers.single().selected)
        assertTrue(viewModel.uiState.value.canSubmit)

        viewModel.toggle("alice")
        assertFalse(viewModel.uiState.value.helpers.single().selected)
        assertFalse(viewModel.uiState.value.canSubmit)
      }

  @Test
  fun toggle_thankedHelper_isIgnored() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        thanksRepository.thank(thanksFor("alice", "s-1")).getOrThrow()
        val viewModel = loadedViewModel()

        viewModel.toggle("alice")

        assertFalse(viewModel.uiState.value.helpers.single().selected)
        assertFalse(viewModel.uiState.value.canSubmit)
      }

  // --- Submitting ---

  @Test
  fun submit_thanksOnlyTheSelectedHelpers_andIsDone() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        report(sighting("s-2", "bob"))
        val viewModel = loadedViewModel()

        viewModel.toggle("alice")
        viewModel.submit()
        assertTrue(viewModel.uiState.value.isSubmitting)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSubmitting)
        assertTrue(state.done)
        assertNull(state.submitErrorMessage)
        assertEquals(
            listOf(thanksFor("alice", "s-1")),
            thanksRepository.getThanksForAlert(ALERT_ID).getOrThrow(),
        )
        assertEquals(
            mapOf("alice" to true, "bob" to false),
            state.helpers.associate { it.helperId to it.thanked },
        )
      }

  @Test
  fun submit_whileSubmitting_ignoresASecondSubmitAndToggles() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        report(sighting("s-2", "bob"))
        val repository = FailsFor(thanksRepository, failing = mutableSetOf())
        val viewModel = loadedViewModel(repository)
        viewModel.toggle("alice")

        viewModel.submit()
        assertTrue(viewModel.uiState.value.isSubmitting)
        viewModel.submit()
        viewModel.toggle("alice")
        viewModel.toggle("bob")
        advanceUntilIdle()

        assertEquals(listOf("alice"), repository.thankCalls)
        assertEquals(
            mapOf("alice" to true, "bob" to false),
            viewModel.uiState.value.helpers.associate { it.helperId to it.selected },
        )
      }

  @Test
  fun submit_nothingSelected_doesNothing() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val viewModel = loadedViewModel()

        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.done)
        assertTrue(thanksRepository.getThanksForAlert(ALERT_ID).getOrThrow().isEmpty())
      }

  @Test
  fun submit_failure_keepsTheSelectionAndShowsError_thenRetrySucceeds() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val viewModel = loadedViewModel()
        viewModel.toggle("alice")
        thanksRepository.failure = IllegalStateException("offline")

        viewModel.submit()
        advanceUntilIdle()

        with(viewModel.uiState.value) {
          assertEquals(ThanksViewModel.SUBMIT_FAILED, submitErrorMessage)
          assertFalse(done)
          assertTrue(helpers.single().selected)
          assertFalse(helpers.single().thanked)
          assertTrue(canSubmit)
        }

        thanksRepository.failure = null
        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.done)
        assertNull(viewModel.uiState.value.submitErrorMessage)
      }

  @Test
  fun submit_partialFailure_retriesOnlyTheHelpersThatFailed() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        report(sighting("s-2", "bob"))
        val repository = FailsFor(thanksRepository, failing = mutableSetOf("bob"))
        val viewModel = loadedViewModel(repository)
        viewModel.toggle("alice")
        viewModel.toggle("bob")

        viewModel.submit()
        advanceUntilIdle()

        with(viewModel.uiState.value) {
          assertEquals(ThanksViewModel.SUBMIT_FAILED, submitErrorMessage)
          assertNull(loadErrorMessage)
          assertFalse(done)
          assertEquals(
              mapOf("alice" to true, "bob" to false),
              helpers.associate { it.helperId to it.thanked },
          )
        }

        repository.failing.clear()
        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.done)
        assertEquals(listOf("alice", "bob", "bob"), repository.thankCalls)
      }

  @Test
  fun submit_helperThankedMeanwhile_countsAsThanked() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val viewModel = loadedViewModel()
        viewModel.toggle("alice")
        // Thanked after the screen loaded, e.g. from another device
        thanksRepository.thank(thanksFor("alice", "s-1")).getOrThrow()

        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.done)
        assertNull(viewModel.uiState.value.submitErrorMessage)
        assertTrue(viewModel.uiState.value.helpers.single().thanked)
      }

  // --- Helpers ---

  /** A [ThanksRepository] whose [thank] fails for the helpers in [failing], recording each call. */
  private class FailsFor(
      private val delegate: ThanksRepository,
      val failing: MutableSet<String>,
  ) : ThanksRepository by delegate {
    val thankCalls = mutableListOf<String>()

    override suspend fun thank(thanks: Thanks): Result<Unit> {
      thankCalls += thanks.helperId
      return if (thanks.helperId in failing) Result.failure(IllegalStateException("offline"))
      else delegate.thank(thanks)
    }
  }

  @Test
  fun offline_submitIsDisabledWithReason_andSendsNothing_butPickingStillWorks() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val viewModel = loadedViewModel(network = FakeNetworkMonitor(online = false))

        viewModel.toggle("alice")
        assertTrue(viewModel.uiState.value.helpers.single().selected)
        assertFalse(viewModel.uiState.value.canSubmit)
        assertEquals(R.string.thanks_offline, viewModel.uiState.value.offlineReason)

        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSubmitting)
        assertFalse(viewModel.uiState.value.done)
        assertTrue(thanksRepository.getThanksForAlert(ALERT_ID).getOrThrow().isEmpty())
      }

  @Test
  fun backOnline_submitIsEnabledAndSends_withoutANewViewModel() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val network = FakeNetworkMonitor(online = false)
        val viewModel = loadedViewModel(network = network)
        viewModel.toggle("alice")

        network.online = true
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.canSubmit)
        assertNull(viewModel.uiState.value.offlineReason)
        viewModel.submit()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.done)
        assertEquals(
            listOf(thanksFor("alice", "s-1")),
            thanksRepository.getThanksForAlert(ALERT_ID).getOrThrow(),
        )
      }

  @Test
  fun goingOffline_disablesSubmit() =
      runTest(testDispatcher) {
        givenClosedAlert()
        report(sighting("s-1", "alice"))
        val network = FakeNetworkMonitor(online = true)
        val viewModel = loadedViewModel(network = network)
        viewModel.toggle("alice")
        assertTrue(viewModel.uiState.value.canSubmit)

        network.online = false
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canSubmit)
        assertEquals(R.string.thanks_offline, viewModel.uiState.value.offlineReason)
      }

  private suspend fun signIn() {
    authRepository.signInWithGoogle("token").getOrThrow()
  }

  private suspend fun givenClosedAlert(
      ownerId: String = OWNER_ID,
      status: AlertStatus = AlertStatus.CLOSED,
  ) {
    signIn()
    alertRepository.publishAlert(
        Alert(
            id = ALERT_ID,
            petId = "pet-1",
            ownerId = ownerId,
            lastKnownLocation = Location(latitude = 46.2, longitude = 6.1),
            lostAtMillis = NOW - 24 * HOUR,
            status = status,
            petName = PET_NAME,
            petSpecies = Species.CAT,
        )
    )
  }

  private suspend fun report(sighting: Sighting) {
    sightingRepository.reportSighting(sighting).getOrThrow()
  }

  private fun sighting(
      id: String,
      reporterId: String,
      status: SightingStatus = SightingStatus.CONFIRMED,
      seenAtMillis: Long = NOW,
      photoUrl: String? = null,
  ) =
      Sighting(
          id = id,
          reporterId = reporterId,
          location = Location(latitude = 46.21, longitude = 6.11),
          seenAtMillis = seenAtMillis,
          species = Species.CAT,
          photoUrl = photoUrl,
          alertId = ALERT_ID,
          status = status,
      )

  private fun thanksFor(helperId: String, sightingId: String) =
      Thanks(
          alertId = ALERT_ID,
          ownerId = OWNER_ID,
          helperId = helperId,
          sightingId = sightingId,
          petName = PET_NAME,
          thankedAtMillis = NOW,
      )

  private fun TestScope.loadedViewModel(
      thanks: ThanksRepository = thanksRepository,
      network: FakeNetworkMonitor? = null,
  ): ThanksViewModel {
    val viewModel =
        ThanksViewModel(
            alertId = ALERT_ID,
            alertRepository = alertRepository,
            sightingRepository = sightingRepository,
            thanksRepository = thanks,
            authRepository = authRepository,
            now = { NOW },
            networkMonitor = network,
        )
    advanceUntilIdle()
    return viewModel
  }

  private fun TestScope.assertLoadError(expected: UiText) {
    val state = loadedViewModel().uiState.value
    assertFalse(state.isLoading)
    assertEquals(expected, state.loadErrorMessage)
    assertTrue(state.helpers.isEmpty())
    assertFalse(state.isEmpty)
  }

  private companion object {
    const val OWNER_ID = "fake_uid_from_token"
    const val ALERT_ID = "alert-1"
    const val PET_NAME = "Luna"
    const val NOW = 1_700_000_000_000L
    const val HOUR = 60 * 60 * 1000L
  }
}
