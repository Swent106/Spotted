// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.FakePetRepository
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.User
import com.android.spotted.model.fakes.FakeNetworkMonitor
import com.android.spotted.model.fakes.FakePendingSightingRepository
import com.android.spotted.model.settings.FakeSettingsRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sync.Synced
import com.android.spotted.model.user.FakeUserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Checks the sync status of [MainViewModel]: how many changes wait for the server, and what the
 * banner says about them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelSyncTest {

  /** [AuthRepository] whose user a test sets directly, so it can switch users. */
  private class SwitchableAuthRepository : AuthRepository {
    override val currentUser = MutableStateFlow<User?>(null)

    override suspend fun signInWithGoogle(idToken: String) = Result.failure<User>(Exception())

    override suspend fun signOut(): Result<Unit> =
        Result.success(Unit).also { currentUser.value = null }

    override suspend fun deleteAccount(): Result<Unit> = signOut()
  }

  /** [PetRepository] whose observed pets, per owner, a test sets directly. */
  private class SyncingPetRepository : PetRepository by FakePetRepository() {
    val byOwner = MutableStateFlow<Map<String, Result<List<Synced<Pet>>>>>(emptyMap())

    val isObserved: Boolean
      get() = byOwner.subscriptionCount.value > 0

    override fun observePetsByOwner(ownerId: String): Flow<Result<List<Synced<Pet>>>> =
        byOwner.map {
          it[ownerId] ?: Result.success(emptyList())
        }

    /** [ownerId] has [pending] pets waiting for the server and [synced] already on it. */
    fun set(ownerId: String, pending: Int, synced: Int = 0) {
      val pets =
          List(pending) { Synced(pet("p$it", ownerId), syncPending = true) } +
              List(synced) { Synced(pet("s$it", ownerId), syncPending = false) }
      byOwner.update { it + (ownerId to Result.success(pets)) }
    }

    fun fail(ownerId: String) {
      byOwner.update { it + (ownerId to Result.failure(IllegalStateException("denied"))) }
    }
  }

  private val dispatcher = UnconfinedTestDispatcher()
  private val auth = SwitchableAuthRepository()
  private val network = FakeNetworkMonitor(online = true)
  private val pets = SyncingPetRepository()
  private val sightings = FakePendingSightingRepository()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun viewModel(watching: Boolean = true): MainViewModel =
      MainViewModel(
              auth,
              FakeUserRepository(),
              network,
              FakeSettingsRepository(),
              petRepository = pets,
              pendingSightingRepository = sightings,
          )
          .also { if (watching) it.startWatchingNetwork() }

  private val MainViewModel.banner: SyncBanner
    get() = uiState.value.syncBanner

  private fun signIn(uid: String) {
    auth.currentUser.value = User(uid, "$uid@example.com")
  }

  // ===================== Count =====================

  @Test
  fun countsTheUsersPendingPets_andTheirQueuedSightings_only() = runTest {
    signIn(ALICE)
    pets.set(ALICE, pending = 2, synced = 3)
    pets.set(BOB, pending = 4)
    sightings.add(sighting("a1", ALICE))
    sightings.add(sighting("b1", BOB))

    val viewModel = viewModel()
    assertEquals(3, viewModel.uiState.value.pendingChanges)

    // Follows the changes as they reach the server
    pets.set(ALICE, pending = 0, synced = 5)
    assertEquals(1, viewModel.uiState.value.pendingChanges)
  }

  @Test
  fun inTheBackground_nothingIsObserved_andItStopsWhenWatchingStops() = runTest {
    signIn(ALICE)
    val viewModel = viewModel(watching = false)
    assertFalse(pets.isObserved)

    viewModel.startWatchingNetwork()
    assertTrue(pets.isObserved)

    viewModel.stopWatchingNetwork()
    assertFalse(pets.isObserved)
  }

  @Test
  fun petsThatCantBeRead_neverHideTheSightings_andAfterAValueKeepTheirLastCount() = runTest {
    signIn(ALICE)
    pets.fail(ALICE)
    sightings.add(sighting("a1", ALICE))
    val viewModel = viewModel()
    assertEquals(1, viewModel.uiState.value.pendingChanges)

    pets.set(ALICE, pending = 2)
    pets.fail(ALICE)

    assertEquals(3, viewModel.uiState.value.pendingChanges)
  }

  @Test
  fun anotherUser_startsFromTheirOwnCount_withoutSynced() = runTest {
    network.online = false
    signIn(ALICE)
    pets.set(ALICE, pending = 2)
    pets.set(BOB, pending = 1)
    val viewModel = viewModel()
    network.online = true
    assertEquals(SyncBanner.Sending(2), viewModel.banner)

    signIn(BOB)

    // Bob's change was saved online for all we know: it is not "being sent", and Alice's are not
    // "synced"
    assertEquals(1, viewModel.uiState.value.pendingChanges)
    assertEquals(SyncBanner.Hidden, viewModel.banner)
  }

  @Test
  fun signingOut_countsNothing() = runTest {
    network.online = false
    signIn(ALICE)
    pets.set(ALICE, pending = 2)
    val viewModel = viewModel()

    auth.signOut()

    assertEquals(0, viewModel.uiState.value.pendingChanges)
    assertEquals(SyncBanner.Offline(0), viewModel.banner)
  }

  // ===================== Banner =====================

  @Test
  fun changesMadeOffline_areCounted_thenSent_thenSyncedForThreeSeconds() = runTest {
    network.online = false
    signIn(ALICE)
    val viewModel = viewModel()
    pets.set(ALICE, pending = 1)
    sightings.add(sighting("a1", ALICE))
    assertEquals(SyncBanner.Offline(2), viewModel.banner)

    network.online = true
    assertEquals(SyncBanner.Sending(2), viewModel.banner)

    pets.set(ALICE, pending = 0, synced = 1)
    assertEquals(SyncBanner.Sending(1), viewModel.banner)

    sightings.delete("a1") // sent: the sender removes it from the queue
    assertEquals(SyncBanner.Synced, viewModel.banner)

    advanceTimeBy(MainViewModel.SYNCED_SHOWN_MILLIS - 1)
    runCurrent()
    assertEquals(SyncBanner.Synced, viewModel.banner)

    advanceTimeBy(1)
    runCurrent()
    assertEquals(SyncBanner.Hidden, viewModel.banner)
  }

  @Test
  fun changesSavedOnline_neverShowSendingNorSynced() = runTest {
    signIn(ALICE)
    val viewModel = viewModel()

    pets.set(ALICE, pending = 1)
    assertEquals(SyncBanner.Hidden, viewModel.banner)

    pets.set(ALICE, pending = 0, synced = 1)
    assertEquals(SyncBanner.Hidden, viewModel.banner)
  }

  @Test
  fun aChangeSavedOnline_stillWaitingWhenTheConnectionDrops_countsAsMadeOffline() = runTest {
    signIn(ALICE)
    val viewModel = viewModel()
    pets.set(ALICE, pending = 1)

    network.online = false
    network.online = true

    assertEquals(SyncBanner.Sending(1), viewModel.banner)
  }

  @Test
  fun goingOfflineWhileSynced_showsOfflineAtOnce_syncedDoesNotComeBack_butNewChangesAreSent() =
      runTest {
        network.online = false
        signIn(ALICE)
        val viewModel = viewModel()
        pets.set(ALICE, pending = 1)
        network.online = true
        pets.set(ALICE, pending = 0, synced = 1)
        assertEquals(SyncBanner.Synced, viewModel.banner)

        network.online = false
        assertEquals(SyncBanner.Offline(0), viewModel.banner)

        network.online = true
        assertEquals(SyncBanner.Hidden, viewModel.banner)

        // A new change offline is sent again
        network.online = false
        pets.set(ALICE, pending = 1)
        network.online = true
        assertEquals(SyncBanner.Sending(1), viewModel.banner)
      }

  @Test
  fun aQueuedSightingDeletedOffline_isNotShownAsSynced() = runTest {
    network.online = false
    signIn(ALICE)
    val viewModel = viewModel()
    sightings.add(sighting("a1", ALICE))

    sightings.delete("a1")
    network.online = true

    assertEquals(SyncBanner.Hidden, viewModel.banner)
  }

  private companion object {
    const val ALICE = "alice"
    const val BOB = "bob"

    fun pet(id: String, ownerId: String) = Pet(id, ownerId, "Milo", Species.DOG)

    fun sighting(id: String, reporterId: String) =
        Sighting(
            id = id,
            reporterId = reporterId,
            location = Location(46.52, 6.63),
            seenAtMillis = 0L,
            species = Species.DOG,
        )
  }
}
