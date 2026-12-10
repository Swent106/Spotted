// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.home

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.Pet.PetRepositoryLocal
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.User
import com.android.spotted.model.distanceKm
import com.android.spotted.model.fakes.FakeAddressRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeBlockRepository
import com.android.spotted.model.fakes.FakeLocationRepository
import com.android.spotted.model.fakes.FakeNotificationRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.formatDistance
import com.android.spotted.model.location.LocationException
import com.android.spotted.model.notification.SightingNotification
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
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

/**
 * Unit tests for [HomeViewModel] with fake repositories and a fixed clock.
 *
 * Covers the list, empty and error states of each section, their independence, the profile header,
 * switching user, signing out and [HomeViewModel.refresh].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

  private val testDispatcher = StandardTestDispatcher()
  private lateinit var authRepository: SwitchableAuthRepository
  private lateinit var userRepository: FakeUserRepository
  private lateinit var petRepository: ControllablePetRepository
  private lateinit var alertRepository: FakeAlertRepository
  private lateinit var blockRepository: FakeBlockRepository

  @Before
  fun setUp() {
    // viewModelScope runs on Dispatchers.Main, which does not exist in unit tests
    Dispatchers.setMain(testDispatcher)
    authRepository = SwitchableAuthRepository()
    userRepository = FakeUserRepository()
    petRepository = ControllablePetRepository()
    alertRepository = FakeAlertRepository()
    blockRepository = FakeBlockRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  // ===================== Test doubles =====================

  /** [AuthRepository] whose signed-in user is set directly by the test. */
  private class SwitchableAuthRepository : AuthRepository {
    override val currentUser = MutableStateFlow<User?>(null)

    override suspend fun signInWithGoogle(idToken: String): Result<User> =
        Result.failure(UnsupportedOperationException())

    override suspend fun signOut(): Result<Unit> {
      currentUser.value = null
      return Result.success(Unit)
    }

    override suspend fun deleteAccount(): Result<Unit> = signOut()
  }

  /** [PetRepositoryLocal] that can fail, and can answer slowly for some owners. */
  private class ControllablePetRepository(
      private val local: PetRepositoryLocal = PetRepositoryLocal()
  ) : PetRepository by local {
    var failure: Throwable? = null
    val slowOwners = mutableSetOf<String>()

    override suspend fun getPetsByOwner(ownerId: String): Result<List<Pet>> {
      if (ownerId in slowOwners) delay(SLOW_MILLIS)
      return failure?.let { Result.failure(it) } ?: local.getPetsByOwner(ownerId)
    }
  }

  // ===================== Helpers =====================

  private fun signIn(user: User) {
    authRepository.currentUser.value = user
  }

  private fun addPets(vararg pets: Pet) = runBlocking { pets.forEach { petRepository.addPet(it) } }

  private fun publish(vararg alerts: Alert) = runBlocking {
    alerts.forEach { alertRepository.publishAlert(it) }
  }

  private fun saveProfile(profile: UserProfile) = runBlocking { userRepository.saveUser(profile) }

  private fun viewModel() =
      HomeViewModel(
          authRepository = authRepository,
          userRepository = userRepository,
          petRepository = petRepository,
          alertRepository = alertRepository,
          searchCenter = CENTER,
          radiusKm = RADIUS_KM,
          now = { NOW },
          blockRepository = blockRepository,
      )

  // ===================== Your pets =====================

  @Test
  fun pets_list_onlyTheSignedInUsersPets() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA, REX)

        val viewModel = viewModel()
        advanceUntilIdle()

        val pets = viewModel.uiState.value.pets
        assertEquals(listOf(LUNA), pets.items)
        assertFalse(pets.isLoading)
        assertNull(pets.errorMessage)
        assertFalse(pets.isEmpty)
      }

  @Test
  fun pets_empty_whenTheUserHasNoPet() =
      runTest(testDispatcher) {
        signIn(ALICE)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.pets.isEmpty)
      }

  @Test
  fun pets_error_whenLoadingFails() =
      runTest(testDispatcher) {
        signIn(ALICE)
        petRepository.failure = Exception("offline")

        val viewModel = viewModel()
        advanceUntilIdle()

        val pets = viewModel.uiState.value.pets
        assertEquals(HomeViewModel.PETS_LOAD_FAILED, pets.errorMessage)
        assertFalse(pets.isLoading)
        assertFalse(pets.isEmpty)
      }

  // ===================== Lost near you =====================

  @Test
  fun lostPets_list_openAlertsInTheRadius_newestFirst_withoutTheUsersOwn() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val older = alert("older", lostAtMillis = 1_000)
        val newer = alert("newer", lostAtMillis = 2_000)
        publish(
            older,
            newer,
            alert("far", location = FAR_AWAY),
            alert("closed", status = AlertStatus.CLOSED),
            alert("mine", ownerId = ALICE.uid),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(newer, older), state.lostPetsNearby.items)
        assertNull(state.lostPetsNearby.errorMessage)
        assertEquals(NOW, state.nowMillis)
        assertFalse(state.isOffline)
      }

  @Test
  fun carouselAlerts_nearestFirst_limitedAndExcludesOwnAndBlockedUsers() =
      runTest(testDispatcher) {
        signIn(ALICE)
        blockRepository.block(ALICE.uid, "blocked-owner")
        val own = alert("mine", ownerId = ALICE.uid)
        val blocked = alert("blocked", ownerId = "blocked-owner")
        val nearby =
            (1..12).map { index ->
              alert(
                  "near-$index",
                  ownerId = "owner-$index",
                  location = Location(CENTER.latitude + index * 0.001, CENTER.longitude),
                  // The nearest alerts are the oldest, so recency sorting cannot pass this test.
                  lostAtMillis = index.toLong(),
              )
            }
        publish(own, blocked, *nearby.toTypedArray())

        val viewModel = viewModelWithLocation(FakeLocationRepository(location = CENTER))
        advanceUntilIdle()

        assertEquals(nearby.take(10), viewModel.uiState.value.carouselAlerts.items)
        // The title counts all 12 nearby alerts, not only the 10 cards
        assertEquals(12, viewModel.uiState.value.lostPetsCount)
        assertNull(viewModel.uiState.value.carouselAlerts.errorMessage)
      }

  @Test
  fun carouselAlerts_blockListFailure_onlyFailsTheCarousel() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val nearby = alert("nearby")
        publish(nearby)
        blockRepository.failure = IllegalStateException("offline")

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(nearby), viewModel.uiState.value.lostPetsNearby.items)
        assertNull(viewModel.uiState.value.lostPetsNearby.errorMessage)
        assertEquals(
            HomeViewModel.LOST_PETS_LOAD_FAILED,
            viewModel.uiState.value.carouselAlerts.errorMessage,
        )
      }

  @Test
  fun lostPetsNearby_forTheMap_hidesBlockedOwners_untilUnblocked() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val nearby = alert("nearby")
        val blocked = alert("blocked", ownerId = "blocked-owner")
        publish(nearby, blocked)
        blockRepository.block(ALICE.uid, "blocked-owner")

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(nearby), viewModel.uiState.value.lostPetsNearby.items)

        blockRepository.unblock(ALICE.uid, "blocked-owner")
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(
            setOf(nearby, blocked),
            viewModel.uiState.value.lostPetsNearby.items.toSet(),
        )
      }

  @Test
  fun lostPets_empty_whenNoAlertIsNearby() =
      runTest(testDispatcher) {
        signIn(ALICE)
        publish(alert("far", location = FAR_AWAY))

        val viewModel = viewModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.lostPetsNearby.isEmpty)
        assertTrue(viewModel.uiState.value.carouselAlerts.isEmpty)
      }

  @Test
  fun lostPets_error_whenLoadingFails() =
      runTest(testDispatcher) {
        signIn(ALICE)
        alertRepository.failure = Exception("offline")

        val viewModel = viewModel()
        advanceUntilIdle()

        val lostPets = viewModel.uiState.value.lostPetsNearby
        assertEquals(HomeViewModel.LOST_PETS_LOAD_FAILED, lostPets.errorMessage)
        assertEquals(
            HomeViewModel.LOST_PETS_LOAD_FAILED,
            viewModel.uiState.value.carouselAlerts.errorMessage,
        )
        assertFalse(lostPets.isEmpty)
        assertFalse(viewModel.uiState.value.isOffline)
      }

  @Test
  fun lostPets_usesCachedAlertsWhenOnlineLoadFails() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val cached = alert("cached")
        alertRepository.failure = Exception("offline")
        alertRepository.cachedAlerts = listOf(cached)

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(cached), state.lostPetsNearby.items)
        assertNull(state.lostPetsNearby.errorMessage)
        assertTrue(state.isOffline)
      }

  @Test
  fun lostPets_keepsErrorWhenCacheFailsOrIsEmpty() =
      runTest(testDispatcher) {
        signIn(ALICE)
        alertRepository.failure = Exception("offline")
        alertRepository.cachedAlertsFailure = Exception("cache unavailable")

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(
            HomeViewModel.LOST_PETS_LOAD_FAILED,
            viewModel.uiState.value.lostPetsNearby.errorMessage,
        )
        assertFalse(viewModel.uiState.value.isOffline)

        alertRepository.cachedAlertsFailure = null
        alertRepository.cachedAlerts = emptyList()
        viewModel.refresh()
        advanceUntilIdle()

        val emptyCacheState = viewModel.uiState.value
        assertEquals(
            HomeViewModel.LOST_PETS_LOAD_FAILED,
            emptyCacheState.lostPetsNearby.errorMessage,
        )
        assertTrue(emptyCacheState.lostPetsNearby.items.isEmpty())
        assertFalse(emptyCacheState.isOffline)
      }

  @Test
  fun lostPets_filtersOwnCachedAlertsBeforeApplyingDisplayLimit() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val ownAlerts =
            listOf(
                alert("mine-newer", ownerId = ALICE.uid, lostAtMillis = 8_000),
                alert("mine-older", ownerId = ALICE.uid, lostAtMillis = 7_000),
            )
        val cachedNearbyAlerts = (1..6).map { alert("cached-$it", lostAtMillis = it * 1_000L) }
        alertRepository.failure = Exception("offline")
        alertRepository.cachedAlerts = ownAlerts + cachedNearbyAlerts

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(cachedNearbyAlerts.takeLast(5).reversed(), state.lostPetsNearby.items)
        assertTrue(state.isOffline)
      }

  @Test
  fun lostPets_retryAfterOfflineCacheShowsOnlineAlerts() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val cached = alert("cached")
        val online = alert("online", lostAtMillis = 2_000)
        alertRepository.cachedAlerts = listOf(cached)
        publish(online)
        alertRepository.failure = Exception("offline")

        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isOffline)

        alertRepository.failure = null
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(online), state.lostPetsNearby.items)
        assertNull(state.lostPetsNearby.errorMessage)
        assertFalse(state.isOffline)
      }

  // ===================== Independent sections =====================

  @Test
  fun alertsFailing_doesNotHideThePets() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        alertRepository.failure = Exception("offline")

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(LUNA), state.pets.items)
        assertNull(state.pets.errorMessage)
        assertEquals(HomeViewModel.LOST_PETS_LOAD_FAILED, state.lostPetsNearby.errorMessage)
      }

  @Test
  fun petsFailing_doesNotHideTheLostPets() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val lost = alert("lost")
        publish(lost)
        petRepository.failure = Exception("offline")

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(lost), state.lostPetsNearby.items)
        assertNull(state.lostPetsNearby.errorMessage)
        assertEquals(HomeViewModel.PETS_LOAD_FAILED, state.pets.errorMessage)
      }

  @Test
  fun slowPets_doNotDelayTheLostPets() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        val lost = alert("lost")
        publish(lost)
        petRepository.slowOwners += ALICE.uid

        val viewModel = viewModel()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(listOf(lost), state.lostPetsNearby.items)
        assertTrue(state.pets.isLoading)
      }

  // ===================== Header =====================

  @Test
  fun profile_givesTheNameAndHomeArea() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals("Alice", viewModel.uiState.value.userName)
        assertEquals("Plainpalais, Geneva", viewModel.uiState.value.homeArea)
      }

  @Test
  fun profileFailing_leavesTheHeaderEmpty_andStillLoadsTheSections() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        userRepository.failure = Exception("offline")

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.userName)
        assertEquals(listOf(LUNA), state.pets.items)
        assertNull(state.errorMessage)
      }

  // ===================== Signed-in user =====================

  @Test
  fun notSignedIn_showsErrorAndLoadsNothing() =
      runTest(testDispatcher) {
        addPets(LUNA)
        publish(alert("lost"))

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(HomeViewModel.NOT_SIGNED_IN, state.errorMessage)
        assertTrue(state.pets.items.isEmpty())
        assertTrue(state.lostPetsNearby.items.isEmpty())
      }

  @Test
  fun signOut_clearsTheUsersData() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE)
        addPets(LUNA)
        val viewModel = viewModel()
        advanceUntilIdle()

        authRepository.signOut()
        advanceUntilIdle()

        assertEquals(
            HomeUiState(errorMessage = HomeViewModel.NOT_SIGNED_IN),
            viewModel.uiState.value,
        )
      }

  @Test
  fun switchingUser_neverShowsThePreviousUsersData() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE)
        addPets(LUNA, REX)
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf(LUNA), viewModel.uiState.value.pets.items)

        petRepository.slowOwners += BOB.uid
        signIn(BOB)
        runCurrent() // Bob's pets are still loading

        // Right after the switch, nothing of Alice is left
        var state = viewModel.uiState.value
        assertTrue(state.pets.items.isEmpty())
        assertTrue(state.pets.isLoading)
        assertEquals("", state.userName)
        assertEquals("", state.homeArea)

        advanceUntilIdle()
        state = viewModel.uiState.value
        assertEquals(listOf(REX), state.pets.items)
      }

  @Test
  fun switchingUser_dropsTheSlowLoadOfThePreviousUser() =
      runTest(testDispatcher) {
        addPets(LUNA, REX)
        petRepository.slowOwners += ALICE.uid
        signIn(ALICE)
        val viewModel = viewModel()
        runCurrent() // Alice's pets are still loading

        signIn(BOB)
        advanceUntilIdle() // Alice's slow load would finish here if it were not cancelled

        assertEquals(listOf(REX), viewModel.uiState.value.pets.items)
      }

  // ===================== My missing pets =====================

  /** [FakeAlertRepository] whose open alerts of an owner can't be loaded. */
  private class FailingOwnAlertsRepository(private val fake: FakeAlertRepository) :
      AlertRepository by fake {
    override suspend fun getOpenAlertsByOwner(ownerId: String): Result<List<Alert>> =
        Result.failure(Exception("offline"))
  }

  private fun lunaMissing(status: AlertStatus = AlertStatus.OPEN) =
      alert("luna-alert", ownerId = ALICE.uid, status = status).copy(petId = LUNA.id)

  @Test
  fun myMissingPets_none_whenTheUserHasNoOpenAlert() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.ownLostPets.isEmpty())
        assertTrue(viewModel.uiState.value.alertByPetId.keys.isEmpty())
      }

  @Test
  fun myMissingPets_openAlert_marksThePetMissing() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        val missing = lunaMissing()
        publish(missing)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(missing), viewModel.uiState.value.ownLostPets)
        assertEquals(setOf(LUNA.id), viewModel.uiState.value.alertByPetId.keys)
      }

  @Test
  fun myMissingPets_closedAlert_isNotShown() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        publish(lunaMissing(status = AlertStatus.CLOSED))

        val viewModel = viewModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.ownLostPets.isEmpty())
        assertTrue(viewModel.uiState.value.alertByPetId.keys.isEmpty())
      }

  @Test
  fun myMissingPets_afterMarkFound_petIsSafeAgain() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        val missing = lunaMissing()
        publish(missing)
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(setOf(LUNA.id), viewModel.uiState.value.alertByPetId.keys)

        alertRepository.closeAlert(missing.id)
        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.alertByPetId.keys.isEmpty())
      }

  @Test
  fun myMissingPets_error_doesNotHideTheOtherSections() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        val theirs = alert("theirs")
        publish(theirs)

        val viewModel =
            HomeViewModel(
                authRepository = authRepository,
                userRepository = userRepository,
                petRepository = petRepository,
                alertRepository = FailingOwnAlertsRepository(alertRepository),
                searchCenter = CENTER,
                radiusKm = RADIUS_KM,
                now = { NOW },
            )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.ownLostPets.isEmpty())
        assertEquals(listOf(LUNA), state.pets.items)
        assertNull(state.pets.errorMessage)
        assertEquals(listOf(theirs), state.lostPetsNearby.items)
        assertNull(state.lostPetsNearby.errorMessage)
        assertNull(state.errorMessage)
      }

  @Test
  fun myMissingPets_switchingUser_neverShowsThePreviousUsersAlerts() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA, REX)
        publish(lunaMissing())
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(setOf(LUNA.id), viewModel.uiState.value.alertByPetId.keys)

        signIn(BOB)
        runCurrent() // Bob's alerts are still loading
        assertTrue(viewModel.uiState.value.ownLostPets.isEmpty())

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.ownLostPets.isEmpty())
        assertTrue(viewModel.uiState.value.alertByPetId.keys.isEmpty())
      }

  // ===================== Refresh =====================

  @Test
  fun refresh_fetchesTheUpdatedListOfLostPets() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val first = alert("first", lostAtMillis = 1_000)
        publish(first)
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf(first), viewModel.uiState.value.lostPetsNearby.items)

        val second = alert("second", lostAtMillis = 2_000)
        publish(second)
        addPets(LUNA)
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(second, first), state.lostPetsNearby.items)
        assertEquals(listOf(LUNA), state.pets.items)
      }

  @Test
  fun refresh_keepsTheItemsShownWhileLoading() =
      runTest(testDispatcher) {
        signIn(ALICE)
        addPets(LUNA)
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.refresh()

        val pets = viewModel.uiState.value.pets
        assertTrue(pets.isLoading)
        assertEquals(listOf(LUNA), pets.items)
      }

  @Test
  fun refresh_failure_keepsTheItemsAndShowsTheError_thenRetrySucceeds() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val first = alert("first")
        publish(first)
        val viewModel = viewModel()
        advanceUntilIdle()

        alertRepository.failure = Exception("offline")
        viewModel.refresh()
        advanceUntilIdle()

        var lostPets = viewModel.uiState.value.lostPetsNearby
        assertEquals(listOf(first), lostPets.items)
        assertEquals(HomeViewModel.LOST_PETS_LOAD_FAILED, lostPets.errorMessage)

        alertRepository.failure = null
        viewModel.refresh()
        advanceUntilIdle()

        lostPets = viewModel.uiState.value.lostPetsNearby
        assertNull(lostPets.errorMessage)
        assertEquals(listOf(first), lostPets.items)
      }

  // ===================== Sightings on the alert cards =====================

  private fun viewModelWithSightings(sightings: FakeSightingRepository) =
      HomeViewModel(
          authRepository = authRepository,
          userRepository = userRepository,
          petRepository = petRepository,
          alertRepository = alertRepository,
          searchCenter = CENTER,
          radiusKm = RADIUS_KM,
          now = { NOW },
          sightingRepository = sightings,
      )

  private fun sighting(id: String, alertId: String, status: SightingStatus) =
      Sighting(
          id = id,
          reporterId = "reporter",
          location = NEARBY,
          seenAtMillis = NOW,
          species = Species.CAT,
          alertId = alertId,
          status = status,
      )

  @Test
  fun sightingCounts_countPendingAndConfirmed_notDismissedOrVotedFalse() =
      runTest(testDispatcher) {
        signIn(ALICE)
        publish(alert("milo"), alert("nala"))
        val sightings = FakeSightingRepository()
        listOf(
                sighting("s1", "milo", SightingStatus.PENDING),
                sighting("s2", "milo", SightingStatus.CONFIRMED),
                sighting("s3", "milo", SightingStatus.DISMISSED),
                sighting("s4", "milo", SightingStatus.VOTED_FALSE),
            )
            .forEach { sightings.reportSighting(it) }

        val viewModel = viewModelWithSightings(sightings)
        advanceUntilIdle()

        // Nala has no sighting yet: 0, so her card can say so
        assertEquals(mapOf("milo" to 2, "nala" to 0), viewModel.uiState.value.sightingCounts)
      }

  @Test
  fun sightingCounts_failure_showsNoCount_andKeepsTheCards() =
      runTest(testDispatcher) {
        signIn(ALICE)
        publish(alert("milo"))
        val sightings = FakeSightingRepository().apply { queryFailure = Exception("offline") }

        val viewModel = viewModelWithSightings(sightings)
        advanceUntilIdle()

        assertEquals(emptyMap<String, Int>(), viewModel.uiState.value.sightingCounts)
        assertEquals(listOf("milo"), viewModel.uiState.value.carouselAlerts.items.map { it.id })
      }

  @Test
  fun sightingCounts_oneAlertFails_theOthersKeepTheirCount() =
      runTest(testDispatcher) {
        signIn(ALICE)
        publish(alert("milo"), alert("nala"))
        val sightings = FakeSightingRepository().apply { queryFailureFor = setOf("milo") }
        sightings.reportSighting(sighting("s1", "nala", SightingStatus.PENDING))

        val viewModel = viewModelWithSightings(sightings)
        advanceUntilIdle()

        // Milo's count failed, so his card shows none; Nala's still shows hers
        assertEquals(mapOf("nala" to 1), viewModel.uiState.value.sightingCounts)
        assertEquals(
            setOf("milo", "nala"),
            viewModel.uiState.value.carouselAlerts.items.map { it.id }.toSet(),
        )
      }

  // ===================== Bell badge =====================

  private fun viewModelWithNotifications(notifications: FakeNotificationRepository) =
      HomeViewModel(
          authRepository = authRepository,
          userRepository = userRepository,
          petRepository = petRepository,
          alertRepository = alertRepository,
          searchCenter = CENTER,
          radiusKm = RADIUS_KM,
          now = { NOW },
          notificationRepository = notifications,
      )

  private fun pending(count: Int) =
      List(count) { SightingNotification("s-$it", "alert-1", "Milo", null, NOW) }

  @Test
  fun badge_countsThePendingSightings_live() =
      runTest(testDispatcher) {
        val notifications = FakeNotificationRepository()
        notifications.setPending(ALICE.uid, pending(2))
        signIn(ALICE)
        val viewModel = viewModelWithNotifications(notifications)
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.pendingSightings)

        notifications.setPending(ALICE.uid, pending(3))
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.pendingSightings)
      }

  @Test
  fun badge_failureKeepsTheLastCount() =
      runTest(testDispatcher) {
        val notifications = FakeNotificationRepository()
        notifications.setPending(ALICE.uid, pending(2))
        signIn(ALICE)
        val viewModel = viewModelWithNotifications(notifications)
        advanceUntilIdle()

        notifications.setFailure(ALICE.uid, IllegalStateException("offline"))
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.pendingSightings)
      }

  @Test
  fun badge_followsTheSignedInUser_andIsClearedOnSignOut() =
      runTest(testDispatcher) {
        val notifications = FakeNotificationRepository()
        notifications.setPending(ALICE.uid, pending(4))
        signIn(ALICE)
        val viewModel = viewModelWithNotifications(notifications)
        advanceUntilIdle()

        signIn(BOB)
        // A late update for Alice must not reach Bob's badge
        notifications.setPending(ALICE.uid, pending(5))
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.pendingSightings)

        notifications.setPending(BOB.uid, pending(1))
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.pendingSightings)

        authRepository.currentUser.value = null
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.pendingSightings)
      }

  @Test
  fun badge_withoutANotificationRepository_staysAtZero() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.pendingSightings)
      }

  private companion object {
    const val NOW = 1_700_000_000_000L
    const val SLOW_MILLIS = 1_000L
    const val RADIUS_KM = 3.0
    val CENTER = Location(latitude = 46.2044, longitude = 6.1432)
    val NEARBY = Location(latitude = 46.2050, longitude = 6.1440)
    val FAR_AWAY = Location(latitude = 47.3769, longitude = 8.5417) // Zurich
    val DEVICE = Location(latitude = 46.2100, longitude = 6.1432) // About 600 m from CENTER

    val ALICE = User(uid = "alice", email = "alice@example.com")
    val BOB = User(uid = "bob", email = "bob@example.com")
    val ALICE_PROFILE =
        UserProfile(
            uid = ALICE.uid,
            name = "Alice",
            email = ALICE.email,
            homeArea = "Plainpalais, Geneva",
        )
    val LUNA = Pet(id = "luna", ownerId = ALICE.uid, name = "Luna", species = Species.DOG)
    val REX = Pet(id = "rex", ownerId = BOB.uid, name = "Rex", species = Species.DOG)

    fun alert(
        id: String,
        ownerId: String = "someone-else",
        location: Location = NEARBY,
        lostAtMillis: Long = 1_000,
        status: AlertStatus = AlertStatus.OPEN,
    ) =
        Alert(
            id = id,
            petId = "pet-$id",
            ownerId = ownerId,
            lastKnownLocation = location,
            lostAtMillis = lostAtMillis,
            status = status,
            petName = id,
            petSpecies = Species.CAT,
        )
  }

  // ===================== Search around the user's home =====================

  private fun viewModelWithAddresses(addressRepository: FakeAddressRepository) =
      HomeViewModel(
          authRepository = authRepository,
          userRepository = userRepository,
          petRepository = petRepository,
          alertRepository = alertRepository,
          searchCenter = CENTER,
          radiusKm = RADIUS_KM,
          now = { NOW },
          addressRepository = addressRepository,
      )

  @Test
  fun lostPets_areSearchedAroundTheSavedHomePin_withTheSavedRadius() =
      runTest(testDispatcher) {
        signIn(ALICE)
        // 10 km around Zurich: a pet 5 km away is in, one in Geneva is not
        saveProfile(ALICE_PROFILE.copy(homeLocation = FAR_AWAY, alertRadiusKm = 10))
        val inZurich = alert("zurich", location = Location(47.4200, 8.5417))
        val inGeneva = alert("geneva", location = NEARBY)
        publish(inZurich, inGeneva)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(inZurich), viewModel.uiState.value.lostPetsNearby.items)
        assertEquals(10, viewModel.uiState.value.alertRadiusKm)
      }

  @Test
  fun lostPets_areSearchedAroundTheHomeArea_whenThereIsNoPin() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE)
        val inZurich = alert("zurich", location = FAR_AWAY)
        val inGeneva = alert("geneva", location = NEARBY)
        publish(inZurich, inGeneva)

        val viewModel = viewModelWithAddresses(FakeAddressRepository(location = FAR_AWAY))
        advanceUntilIdle()

        assertEquals(listOf(inZurich), viewModel.uiState.value.lostPetsNearby.items)
      }

  @Test
  fun lostPets_areSearchedAroundTheDefaultCenter_whenTheHomeAreaIsNotFound() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE)
        val inGeneva = alert("geneva", location = NEARBY)
        publish(inGeneva)
        val addressRepository =
            FakeAddressRepository().apply { failure = NoSuchElementException("unknown place") }

        val viewModel = viewModelWithAddresses(addressRepository)
        advanceUntilIdle()

        assertEquals(listOf(inGeneva), viewModel.uiState.value.lostPetsNearby.items)
      }

  @Test
  fun ownLostPets_areKeptForTheMap_evenFarAway_butNotListedAsNearYou() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val mine = alert("mine", ownerId = ALICE.uid, location = FAR_AWAY)
        val theirs = alert("theirs")
        publish(mine, theirs)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(theirs), viewModel.uiState.value.lostPetsNearby.items)
        assertEquals(listOf(mine), viewModel.uiState.value.ownLostPets)
      }

  @Test
  fun lostPets_areSearchedAroundTheDefaultCenter_whenTheHomeAreaIsBlank() =
      runTest(testDispatcher) {
        signIn(ALICE)
        // No pin and a blank area: the address lookup must not be used, or Zurich would be searched
        saveProfile(ALICE_PROFILE.copy(homeArea = ""))
        val inGeneva = alert("geneva", location = NEARBY)
        publish(inGeneva)

        val viewModel = viewModelWithAddresses(FakeAddressRepository(location = FAR_AWAY))
        advanceUntilIdle()

        assertEquals(listOf(inGeneva), viewModel.uiState.value.lostPetsNearby.items)
      }

  /** Returns the alerts near a place oldest first, the reverse of the repository contract. */
  private class OldestFirstAlertRepository(private val fake: FakeAlertRepository) :
      AlertRepository by fake {
    override suspend fun getOpenAlertsNear(center: Location, radiusKm: Double) =
        fake.getOpenAlertsNear(center, radiusKm).map { it.reversed() }
  }

  @Test
  fun lostPets_areNewestFirst_whateverTheOrderTheRepositoryReturns() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val older = alert("older", lostAtMillis = 1_000)
        val newer = alert("newer", lostAtMillis = 2_000)
        publish(older, newer)

        val viewModel =
            HomeViewModel(
                authRepository = authRepository,
                userRepository = userRepository,
                petRepository = petRepository,
                alertRepository = OldestFirstAlertRepository(alertRepository),
                searchCenter = CENTER,
                radiusKm = RADIUS_KM,
                now = { NOW },
            )
        advanceUntilIdle()

        assertEquals(listOf(newer, older), viewModel.uiState.value.lostPetsNearby.items)
      }

  // ===================== Distance to each lost pet =====================

  private fun viewModelWithLocation(
      locationRepository: FakeLocationRepository,
      addressRepository: FakeAddressRepository? = null,
  ) =
      HomeViewModel(
          authRepository = authRepository,
          userRepository = userRepository,
          petRepository = petRepository,
          alertRepository = alertRepository,
          searchCenter = CENTER,
          radiusKm = RADIUS_KM,
          now = { NOW },
          addressRepository = addressRepository,
          locationRepository = locationRepository,
          blockRepository = blockRepository,
      )

  @Test
  fun distance_isMeasuredFromTheDevicePosition() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE.copy(homeLocation = CENTER))
        publish(alert("geneva", location = NEARBY))

        val viewModel = viewModelWithLocation(FakeLocationRepository(location = DEVICE))
        advanceUntilIdle()

        assertEquals(
            mapOf("geneva" to formatDistance(DEVICE.distanceKm(NEARBY))),
            viewModel.uiState.value.distanceTexts,
        )
      }

  @Test
  fun carouselAlerts_areSortedFromTheSameDeviceOriginAsDistanceLabels() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE.copy(homeLocation = CENTER))
        val nearestToDevice =
            alert("device-near", location = Location(46.2105, 6.1432), lostAtMillis = 1)
        val nearestToHome =
            alert("home-near", location = Location(46.2050, 6.1432), lostAtMillis = 2)
        publish(nearestToDevice, nearestToHome)

        val viewModel = viewModelWithLocation(FakeLocationRepository(location = DEVICE))
        advanceUntilIdle()

        assertEquals(
            listOf(nearestToDevice, nearestToHome),
            viewModel.uiState.value.carouselAlerts.items,
        )
        assertEquals(
            formatDistance(DEVICE.distanceKm(nearestToDevice.lastKnownLocation)),
            viewModel.uiState.value.distanceTexts[nearestToDevice.id],
        )
      }

  @Test
  fun distance_permissionDenied_isMeasuredFromTheHomePin() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE.copy(homeLocation = CENTER))
        publish(alert("geneva", location = NEARBY))
        val locationRepository =
            FakeLocationRepository(location = DEVICE).apply {
              failure = LocationException.PermissionDenied()
            }

        val viewModel = viewModelWithLocation(locationRepository)
        advanceUntilIdle()

        assertEquals(
            mapOf("geneva" to formatDistance(CENTER.distanceKm(NEARBY))),
            viewModel.uiState.value.distanceTexts,
        )
      }

  @Test
  fun distance_noFix_isMeasuredFromTheHomeArea_whenThereIsNoPin() =
      runTest(testDispatcher) {
        signIn(ALICE)
        saveProfile(ALICE_PROFILE)
        val inZurich = alert("zurich", location = Location(47.3800, 8.5417))
        publish(inZurich)
        val locationRepository =
            FakeLocationRepository().apply { failure = LocationException.Unavailable() }

        val viewModel =
            viewModelWithLocation(locationRepository, FakeAddressRepository(location = FAR_AWAY))
        advanceUntilIdle()

        assertEquals(
            mapOf("zurich" to formatDistance(FAR_AWAY.distanceKm(inZurich.lastKnownLocation))),
            viewModel.uiState.value.distanceTexts,
        )
      }

  @Test
  fun distance_noPositionAndNoHome_showsTheLostPetsWithoutDistance() =
      runTest(testDispatcher) {
        signIn(ALICE)
        val inGeneva = alert("geneva", location = NEARBY)
        publish(inGeneva)
        val locationRepository =
            FakeLocationRepository().apply { failure = LocationException.Unavailable() }

        val viewModel = viewModelWithLocation(locationRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(inGeneva), state.lostPetsNearby.items)
        assertTrue(state.distanceTexts.isEmpty())
      }
}
