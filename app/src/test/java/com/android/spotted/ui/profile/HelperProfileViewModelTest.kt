// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.profile

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.fakes.FakeThanksRepository
import com.android.spotted.model.fakes.FakeTrustRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.thanks.Thanks
import com.android.spotted.model.thanks.ThanksRepository
import com.android.spotted.model.trust.TrustLevel
import com.android.spotted.model.trust.TrustRepository
import com.android.spotted.model.trust.TrustScore
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
class HelperProfileViewModelTest {

  private lateinit var userRepository: FakeUserRepository
  private lateinit var authRepository: FakeAuthRepository
  private lateinit var uid: String

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    userRepository = FakeUserRepository()
    authRepository = FakeAuthRepository()
    uid = authRepository.signInWithGoogle("token").getOrThrow().uid
    userRepository.saveUser(
        UserProfile(
            uid = uid,
            name = "Rayen",
            email = "rayen@example.com",
            homeArea = "Lausanne",
            username = "rayen",
        )
    )
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  /** A ViewModel as the screen shows it: loaded once. */
  private fun viewModel() = HelperProfileViewModel(userRepository, authRepository).apply { load() }

  @Test
  fun init_loadsTheNameUsernameAndArea() {
    val state = viewModel().uiState.value

    assertEquals("Rayen", state.name)
    assertEquals("rayen", state.username)
    assertEquals("Lausanne", state.homeArea)
    assertFalse(state.isLoading)
  }

  @Test
  fun init_whenTheProfileCannotBeLoaded_showsAnError() {
    userRepository.failure = IllegalStateException("offline")

    assertEquals(HelperProfileViewModel.LOAD_FAILED, viewModel().uiState.value.errorMessage)
  }

  @Test
  fun badges_followThePetsBroughtHome() {
    assertFalse(HelperProfileUiState(petsBroughtHome = 0).hasFirstFind)
    assertTrue(HelperProfileUiState(petsBroughtHome = 1).hasFirstFind)
    assertFalse(HelperProfileUiState(petsBroughtHome = 4).hasFiveConfirmed)
    assertTrue(HelperProfileUiState(petsBroughtHome = 5).hasFiveConfirmed)
  }

  // ===================== Trust level =====================

  /** A loaded ViewModel whose user has [trust] stored. */
  private fun viewModelWithTrust(trust: TrustScore): HelperProfileViewModel {
    val trustRepository = FakeTrustRepository(trusts = mapOf(uid to trust))
    return viewModelWith(trustRepository)
  }

  private fun viewModelWith(trustRepository: FakeTrustRepository) =
      HelperProfileViewModel(userRepository, authRepository, trustRepository = trustRepository)
          .apply { load() }

  @Test
  fun trustLevel_fewJudgedSightings_isNew() {
    val state = viewModelWithTrust(TrustScore(score = 0.9, judged = 2)).uiState.value

    assertEquals(TrustLevel.NEW, state.trustLevel)
  }

  @Test
  fun trustLevel_lowScore_isLow() {
    val state = viewModelWithTrust(TrustScore(score = 0.2, judged = 5)).uiState.value

    assertEquals(TrustLevel.LOW, state.trustLevel)
  }

  @Test
  fun trustLevel_middleScore_isTrusted() {
    val state = viewModelWithTrust(TrustScore(score = 0.5, judged = 5)).uiState.value

    assertEquals(TrustLevel.TRUSTED, state.trustLevel)
  }

  @Test
  fun trustLevel_highScore_isVeryTrusted() {
    val state = viewModelWithTrust(TrustScore(score = 0.9, judged = 10)).uiState.value

    assertEquals(TrustLevel.VERY_TRUSTED, state.trustLevel)
  }

  @Test
  fun trustLevel_userNeverJudged_isNew() {
    val state = viewModelWith(FakeTrustRepository()).uiState.value

    assertEquals(TrustLevel.NEW, state.trustLevel)
  }

  @Test
  fun trustLevel_readFails_profileStillLoads_withoutLevelOrError() {
    val trustRepository = FakeTrustRepository().apply { failure = IllegalStateException("offline") }

    val state = viewModelWith(trustRepository).uiState.value

    assertEquals("Rayen", state.name)
    assertEquals("rayen", state.username)
    assertEquals("Lausanne", state.homeArea)
    assertNull(state.trustLevel)
    assertNull(state.errorMessage)
  }

  @Test
  fun trustLevel_withoutTrustRepository_isNull() {
    assertNull(viewModel().uiState.value.trustLevel)
  }

  @Test
  fun trustLevel_readSucceedsThenReloadFails_isNull() {
    val trustRepository = FakeTrustRepository(trusts = mapOf(uid to TrustScore(0.9, 10)))
    val viewModel = viewModelWith(trustRepository)
    assertEquals(TrustLevel.VERY_TRUSTED, viewModel.uiState.value.trustLevel)

    trustRepository.failure = IllegalStateException("offline")
    viewModel.load()

    assertNull(viewModel.uiState.value.trustLevel)
  }

  @Test
  fun trustLevel_olderReadFinishingLast_isIgnored() {
    val trustRepository = ControlledTrustRepository()
    val viewModel =
        HelperProfileViewModel(userRepository, authRepository, trustRepository = trustRepository)
    viewModel.load()
    viewModel.load()
    val (older, latest) = trustRepository.pendingReads

    latest.complete(Result.success(TrustScore(0.9, 10)))
    older.complete(Result.success(TrustScore(0.2, 5)))

    assertEquals(TrustLevel.VERY_TRUSTED, viewModel.uiState.value.trustLevel)
  }

  // ===================== Thanks count =====================

  /** A loaded ViewModel whose thanks are read from [thanksRepository]. */
  private fun viewModelWith(thanksRepository: ThanksRepository) =
      HelperProfileViewModel(userRepository, authRepository, thanksRepository = thanksRepository)
          .apply { load() }

  /** Thanks for [helperId] on the alert [alertId], from another owner. */
  private fun thanks(alertId: String, helperId: String = uid) =
      Thanks(
          alertId = alertId,
          ownerId = "owner",
          helperId = helperId,
          sightingId = "sighting-$alertId",
          petName = "Milo",
          thankedAtMillis = 1_000L,
      )

  @Test
  fun thanksCount_countsOnlyTheThanksTheUserReceived() = runTest {
    val thanksRepository = FakeThanksRepository()
    thanksRepository.thank(thanks("alert-1"))
    thanksRepository.thank(thanks("alert-2"))
    thanksRepository.thank(thanks("alert-3", helperId = "someone-else"))

    assertEquals(2, viewModelWith(thanksRepository).uiState.value.thanksCount)
  }

  @Test
  fun thanksCount_neverThanked_isZero() {
    assertEquals(0, viewModelWith(FakeThanksRepository()).uiState.value.thanksCount)
  }

  @Test
  fun thanksCount_readFails_profileStillLoads_withoutCountOrError() {
    val thanksRepository =
        FakeThanksRepository().apply { failure = IllegalStateException("offline") }

    val state = viewModelWith(thanksRepository).uiState.value

    assertEquals("Rayen", state.name)
    assertNull(state.thanksCount)
    assertNull(state.errorMessage)
  }

  @Test
  fun thanksCount_withoutThanksRepository_isNull() {
    assertNull(viewModel().uiState.value.thanksCount)
  }

  @Test
  fun thanksCount_isReadAgainOnEachLoad() = runTest {
    val thanksRepository = FakeThanksRepository()
    val viewModel = viewModelWith(thanksRepository)
    assertEquals(0, viewModel.uiState.value.thanksCount)

    thanksRepository.thank(thanks("alert-1"))
    viewModel.load()

    assertEquals(1, viewModel.uiState.value.thanksCount)
  }

  @Test
  fun thanksCount_olderReadFinishingLast_isIgnored() {
    val thanksRepository = ControlledThanksRepository()
    val viewModel =
        HelperProfileViewModel(userRepository, authRepository, thanksRepository = thanksRepository)
    viewModel.load()
    viewModel.load()
    val (older, latest) = thanksRepository.pendingCounts

    latest.complete(Result.success(4))
    older.complete(Result.success(1))

    assertEquals(4, viewModel.uiState.value.thanksCount)
  }

  /** [ThanksRepository] whose counts finish only when the test completes them, in any order. */
  private class ControlledThanksRepository : ThanksRepository {
    val pendingCounts = mutableListOf<CompletableDeferred<Result<Int>>>()

    override suspend fun getThanksCount(helperId: String): Result<Int> =
        CompletableDeferred<Result<Int>>().also { pendingCounts += it }.await()

    override suspend fun thank(thanks: Thanks): Result<Unit> = error("Not used by the profile")

    override suspend fun getThanksForAlert(alertId: String): Result<List<Thanks>> =
        error("Not used by the profile")

    override fun observeThanksReceived(helperId: String): Flow<Result<List<Thanks>>> =
        error("Not used by the profile")
  }

  // ===================== Sightings count =====================

  private fun sighting(id: String, reporterId: String = uid) =
      Sighting(id, reporterId, Location(46.2, 6.1), seenAtMillis = 0L, species = Species.CAT)

  private fun viewModelWithSightings(sightingRepository: FakeSightingRepository) =
      HelperProfileViewModel(
              userRepository,
              authRepository,
              sightingRepository = sightingRepository,
          )
          .apply { load() }

  @Test
  fun sightingsCount_followsTheUsersSightingsLive() = runTest {
    val sightings = FakeSightingRepository()
    sightings.reportSighting(sighting("a"))
    val viewModel = viewModelWithSightings(sightings)
    assertEquals(1, viewModel.uiState.value.sightingsCount)

    sightings.reportSighting(sighting("b"))

    assertEquals(2, viewModel.uiState.value.sightingsCount)
  }

  @Test
  fun sightingsCount_leavesOutOtherUsersSightings() = runTest {
    val sightings = FakeSightingRepository()
    sightings.reportSighting(sighting("mine"))
    // Two of theirs, so counting their sightings or everyone's gives a different number
    sightings.reportSighting(sighting("theirs-1", reporterId = "someone-else"))
    sightings.reportSighting(sighting("theirs-2", reporterId = "someone-else"))

    assertEquals(1, viewModelWithSightings(sightings).uiState.value.sightingsCount)
  }

  @Test
  fun sightingsCount_whenReadingFails_staysUnknown() {
    val sightings = FakeSightingRepository().apply { observeFailure = IllegalStateException("x") }

    assertNull(viewModelWithSightings(sightings).uiState.value.sightingsCount)
  }

  /** [TrustRepository] whose reads finish only when the test completes them, in any order. */
  private class ControlledTrustRepository : TrustRepository {
    val pendingReads = mutableListOf<CompletableDeferred<Result<TrustScore>>>()

    override suspend fun getTrust(uid: String): Result<TrustScore> =
        CompletableDeferred<Result<TrustScore>>().also { pendingReads += it }.await()

    override suspend fun confirmSighting(sightingId: String): Result<Unit> =
        error("Not used by the profile")

    override suspend fun restoreSighting(sightingId: String): Result<Unit> =
        error("Not used by the profile")
  }
}
