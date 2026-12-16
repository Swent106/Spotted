// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeBlockRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.fakes.FakeTrustRepository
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
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The reporter's short name on each sighting of My alert (#678). */
@OptIn(ExperimentalCoroutinesApi::class)
class MyAlertReporterNamesTest {
  private val testDispatcher = StandardTestDispatcher()
  private val alertRepository = FakeAlertRepository(now = { NOW })
  private val sightingRepository = FakeSightingRepository()
  private val authRepository = FakeAuthRepository()
  private val blockRepository = FakeBlockRepository()
  private val users = FakeUserRepository()

  /** [users], counting the short names read, and failing for the uids in [failingFor]. */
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
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun viewModel(userRepository: UserRepository = this.userRepository) =
      MyAlertViewModel(
          alertId = ALERT.id,
          alertRepository = alertRepository,
          sightingRepository = sightingRepository,
          trustRepository = FakeTrustRepository(sightings = sightingRepository),
          authRepository = authRepository,
          now = { NOW },
          blockRepository = blockRepository,
          userRepository = userRepository,
      )

  /** The owner on their alert, with [sightings] reported, and marc and sofia's profiles saved. */
  private suspend fun TestScope.ownerWith(
      vararg sightings: Sighting,
      userRepository: UserRepository = this@MyAlertReporterNamesTest.userRepository,
  ): MyAlertViewModel {
    authRepository.signInWithGoogle("token")
    alertRepository.publishAlert(ALERT)
    users.saveUser(profile(MARC, "Marc Dupont"))
    users.saveUser(profile(SOFIA, "Sofia Rossi"))
    sightings.forEach { sightingRepository.reportSighting(it) }
    val viewModel = viewModel(userRepository)
    advanceUntilIdle()
    return viewModel
  }

  private fun MyAlertViewModel.names() = uiState.value.reporterNames

  @Test
  fun eachReporter_getsTheirOwnShortName() =
      runTest(testDispatcher) {
        val viewModel = ownerWith(sighting("s-1", MARC), sighting("s-2", SOFIA))

        assertEquals(mapOf(MARC to "Marc D.", SOFIA to "Sofia R."), viewModel.names())
      }

  @Test
  fun reporterWithoutShortName_hasNoEntry_andTheSightingIsShown() =
      runTest(testDispatcher) {
        val withoutProfile = sighting("s-3", "deleted-account")
        val viewModel = ownerWith(sighting("s-1", MARC), withoutProfile)

        assertEquals(mapOf(MARC to "Marc D."), viewModel.names())
        assertEquals(2, viewModel.uiState.value.sightings.size)
      }

  @Test
  fun failedRead_leavesOutOnlyThatName_withoutError() =
      runTest(testDispatcher) {
        failingFor += SOFIA
        val viewModel = ownerWith(sighting("s-1", MARC), sighting("s-2", SOFIA))

        assertEquals(mapOf(MARC to "Marc D."), viewModel.names())
        assertEquals(2, viewModel.uiState.value.sightings.size)
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun eachReporter_isReadOnce_evenWithSeveralSightingsAndSnapshots() =
      runTest(testDispatcher) {
        val viewModel = ownerWith(sighting("s-1", MARC), sighting("s-2", MARC))

        sightingRepository.reportSighting(sighting("s-3", MARC))
        sightingRepository.setSightingStatus("s-1", SightingStatus.DISMISSED)
        advanceUntilIdle()

        assertEquals(listOf(MARC), readNames)
        assertEquals(mapOf(MARC to "Marc D."), viewModel.names())
      }

  @Test
  fun failedRead_isTriedAgainWithTheNextSightings() =
      runTest(testDispatcher) {
        failingFor += MARC
        val viewModel = ownerWith(sighting("s-1", MARC))
        assertEquals(emptyMap<String, String>(), viewModel.names())

        failingFor.clear()
        sightingRepository.reportSighting(sighting("s-2", SOFIA))
        advanceUntilIdle()

        assertEquals(mapOf(MARC to "Marc D.", SOFIA to "Sofia R."), viewModel.names())
        assertEquals(listOf(MARC, MARC, SOFIA), readNames.sorted())
      }

  @Test
  fun blockedReporter_losesTheirName_andGetsItBackOnceUnblocked() =
      runTest(testDispatcher) {
        val viewModel = ownerWith(sighting("s-1", MARC), sighting("s-2", SOFIA))

        blockRepository.block(OWNER, MARC)
        advanceUntilIdle()
        assertEquals(mapOf(SOFIA to "Sofia R."), viewModel.names())

        // Renamed meanwhile: read again, not the name from before the block
        users.saveUser(profile(MARC, "Marco Dupont"))
        blockRepository.unblock(OWNER, MARC)
        advanceUntilIdle()
        assertEquals(mapOf(MARC to "Marco D.", SOFIA to "Sofia R."), viewModel.names())
      }

  @Test
  fun nameRead_whileTheReporterIsBlocked_isIgnored() =
      runTest(testDispatcher) {
        val answer = CompletableDeferred<Result<String?>>()
        val slow =
            object : UserRepository by users {
              override suspend fun getShortName(uid: String) =
                  if (uid == MARC) answer.await() else users.getShortName(uid)
            }
        val viewModel =
            ownerWith(sighting("s-1", MARC), sighting("s-2", SOFIA), userRepository = slow)

        blockRepository.block(OWNER, MARC)
        advanceUntilIdle()
        answer.complete(Result.success("Marc D."))
        advanceUntilIdle()

        assertEquals(mapOf(SOFIA to "Sofia R."), viewModel.names())
      }

  private fun profile(uid: String, name: String) =
      UserProfile(uid = uid, name = name, email = "$uid@example.com", username = uid)

  private fun sighting(id: String, reporterId: String) =
      Sighting(
          id = id,
          reporterId = reporterId,
          location = Location(latitude = 46.21, longitude = 6.11),
          seenAtMillis = NOW,
          species = Species.CAT,
          alertId = ALERT.id,
      )

  private companion object {
    const val OWNER = "fake_uid_from_token"
    const val MARC = "marc"
    const val SOFIA = "sofia"
    const val NOW = 1_700_000_000_000L
    val ALERT =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            ownerId = OWNER,
            lastKnownLocation = Location(latitude = 46.2, longitude = 6.1),
            lostAtMillis = NOW,
            petName = "Luna",
            petSpecies = Species.CAT,
        )
  }
}
