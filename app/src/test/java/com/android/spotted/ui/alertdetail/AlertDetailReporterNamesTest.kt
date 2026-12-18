// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import com.android.spotted.model.user.UserRepository
import java.io.IOException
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The reporter's short name on each sighting of Alert detail (#678). */
@OptIn(ExperimentalCoroutinesApi::class)
class AlertDetailReporterNamesTest {
  private val testDispatcher = StandardTestDispatcher()
  private val alertRepository = FakeAlertRepository()
  private val sightingRepository = FakeSightingRepository()
  private val users = FakeUserRepository()

  /** [users], recording the short names read, and failing for the uids in [failingFor]. */
  private val readNames = mutableListOf<String>()
  private val failingFor = mutableSetOf<String>()
  private val userRepository =
      object : UserRepository by users {
        override suspend fun getShortName(uid: String): Result<String?> {
          readNames += uid
          if (uid in failingFor) return Result.failure(IOException("offline"))
          return users.getShortName(uid)
        }
      }

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(testDispatcher)
    users.saveUser(profile(MARC, "Marc Dupont"))
    users.saveUser(profile(SOFIA, "Sofia Rossi"))
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun viewModel(userRepository: UserRepository = this.userRepository) =
      AlertDetailViewModel(
          alertRepository,
          userRepository = userRepository,
          sightingRepository = sightingRepository,
      )

  /** Publishes [alertId] with [sightings], then opens it. */
  private suspend fun publish(alertId: String, vararg sightings: Sighting) {
    alertRepository.publishAlert(alert(alertId))
    sightings.forEach { sightingRepository.reportSighting(it.copy(alertId = alertId)) }
  }

  @Test
  fun eachReporter_getsTheirOwnShortName() =
      runTest(testDispatcher) {
        publish("alert-1", sighting("s-1", MARC), sighting("s-2", SOFIA))
        val viewModel = viewModel()

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals(
            mapOf(MARC to "Marc D.", SOFIA to "Sofia R."),
            viewModel.uiState.value.reporterNames,
        )
      }

  @Test
  fun reporterWithoutShortName_orWhoseReadFails_hasNoEntry_andNoError() =
      runTest(testDispatcher) {
        failingFor += SOFIA
        publish(
            "alert-1",
            sighting("s-1", MARC),
            sighting("s-2", SOFIA),
            sighting("s-3", "deleted-account"),
        )
        val viewModel = viewModel()

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(mapOf(MARC to "Marc D."), state.reporterNames)
        assertEquals(3, state.sightings.size)
        assertNull(state.sightingsErrorMessage)
        assertNull(state.errorMessage)
      }

  @Test
  fun eachReporter_isReadOnce_andOnlyForTheSightingsShown() =
      runTest(testDispatcher) {
        publish(
            "alert-1",
            sighting("s-1", MARC),
            sighting("s-2", MARC),
            // Only the owner sees these two, so their reporters' names are not needed
            sighting("s-3", SOFIA, SightingStatus.DISMISSED),
            sighting("s-4", "voted-false", SightingStatus.VOTED_FALSE),
        )
        val viewModel = viewModel()

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals(listOf(MARC), readNames)
        assertEquals(mapOf(MARC to "Marc D."), viewModel.uiState.value.reporterNames)
      }

  @Test
  fun anotherAlertOpenedMeanwhile_ignoresTheLateName() =
      runTest(testDispatcher) {
        val answer = CompletableDeferred<Result<String?>>()
        val slow =
            object : UserRepository by users {
              override suspend fun getShortName(uid: String) =
                  if (uid == MARC) answer.await() else users.getShortName(uid)
            }
        publish("alert-1", sighting("s-1", MARC))
        publish("alert-2", sighting("s-2", SOFIA))
        val viewModel = viewModel(slow)

        viewModel.loadAlert("alert-1")
        runCurrent()
        viewModel.loadAlert("alert-2")
        advanceUntilIdle()
        answer.complete(Result.success("Marc D."))
        advanceUntilIdle()

        assertEquals(mapOf(SOFIA to "Sofia R."), viewModel.uiState.value.reporterNames)
      }

  private fun profile(uid: String, name: String) =
      UserProfile(uid = uid, name = name, email = "$uid@example.com", username = uid)

  private fun sighting(
      id: String,
      reporterId: String,
      status: SightingStatus = SightingStatus.PENDING,
  ) =
      Sighting(
          id = id,
          reporterId = reporterId,
          location = Location(latitude = 46.21, longitude = 6.11),
          seenAtMillis = 1_000L,
          species = Species.CAT,
          status = status,
      )

  private fun alert(id: String) =
      Alert(
          id = id,
          petId = "pet-$id",
          ownerId = "owner-1",
          lastKnownLocation = Location(latitude = 46.2, longitude = 6.1),
          lostAtMillis = 1_700_000_000_000L,
          petName = "Luna",
          petSpecies = Species.CAT,
      )

  private companion object {
    const val MARC = "marc"
    const val SOFIA = "sofia"
  }
}
