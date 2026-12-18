// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.notifications

import androidx.lifecycle.viewmodel.MutableCreationExtras
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.User
import com.android.spotted.model.fakes.FakeNotificationRepository
import com.android.spotted.model.fakes.FakeNotifier
import com.android.spotted.model.fakes.FakeThanksRepository
import com.android.spotted.model.fakes.ScriptedPreferencesRepository
import com.android.spotted.model.notification.FakeNotificationPreferencesRepository
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.model.notification.SightingNotification
import com.android.spotted.model.thanks.Thanks
import com.android.spotted.model.thanks.ThanksRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SightingNotifierViewModelTest {

  private val auth = SwitchableAuthRepository()
  private val repository = FakeNotificationRepository()
  private val notifier = FakeNotifier()
  private val preferences = FakeNotificationPreferencesRepository()
  private val thanks = FakeThanksRepository()
  private var nowMillis = millisAt(hour = 12, minute = 0)

  @Before
  fun setUp() {
    // Unconfined: every emission of the fakes reaches the notifier before the next line runs
    Dispatchers.setMain(UnconfinedTestDispatcher())
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun viewModel() =
      SightingNotifierViewModel(
          auth,
          repository,
          notifier,
          preferences,
          { nowMillis },
          ZoneOffset.UTC,
          thanks,
      )

  @Test
  fun followsTheSignedInState_andWatchesNobodyWhenSignedOut() {
    val state = viewModel().uiState

    assertFalse(state.value.isSignedIn)
    assertTrue(repository.observedOwners.isEmpty())

    auth.currentUser.value = ALICE
    assertTrue(state.value.isSignedIn)
    assertEquals(listOf(ALICE.uid), repository.observedOwners)

    auth.currentUser.value = null
    assertFalse(state.value.isSignedIn)
  }

  @Test
  fun notifiesOnlySightingsArrivingAfterTheFirstList_eachOnce() {
    repository.setPending(ALICE.uid, listOf(FIRST))
    auth.currentUser.value = ALICE
    viewModel()
    assertTrue("already pending at launch", notifier.sightings.isEmpty())

    repository.setPending(ALICE.uid, listOf(SECOND, FIRST))
    assertEquals(listOf(SECOND), notifier.sightings)

    // A sighting reviewed by the owner leaves the list: nothing new to say, and no repeat
    repository.setPending(ALICE.uid, listOf(SECOND))
    repository.setPending(ALICE.uid, listOf(SECOND, FIRST))
    assertEquals(listOf(SECOND), notifier.sightings)
  }

  @Test
  fun anEmptyFirstList_makesTheFirstSightingNews() {
    auth.currentUser.value = ALICE
    viewModel()

    repository.setPending(ALICE.uid, listOf(FIRST, SECOND))

    assertEquals(listOf(FIRST, SECOND), notifier.sightings)
  }

  @Test
  fun aFailureNotifiesNothing_andForgetsNothing() {
    repository.setPending(ALICE.uid, listOf(FIRST))
    auth.currentUser.value = ALICE
    viewModel()

    repository.setFailure(ALICE.uid, RuntimeException("offline"))
    assertTrue(notifier.sightings.isEmpty())

    repository.setPending(ALICE.uid, listOf(SECOND, FIRST))
    assertEquals(listOf(SECOND), notifier.sightings)
  }

  @Test
  fun whenTheFirstReadFails_theNextListIsTheStartingPoint() {
    repository.setFailure(ALICE.uid, RuntimeException("offline"))
    auth.currentUser.value = ALICE
    viewModel()

    repository.setPending(ALICE.uid, listOf(FIRST))
    assertTrue(notifier.sightings.isEmpty())

    repository.setPending(ALICE.uid, listOf(SECOND, FIRST))
    assertEquals(listOf(SECOND), notifier.sightings)
  }

  @Test
  fun switchingUser_stopsWatchingThePreviousOne_andStartsOver() {
    repository.setPending(BOB.uid, listOf(BOBS))
    auth.currentUser.value = ALICE
    viewModel()

    auth.currentUser.value = BOB
    assertTrue("Bob's sighting was already pending", notifier.sightings.isEmpty())

    repository.setPending(ALICE.uid, listOf(FIRST))
    assertTrue("Alice is signed out", notifier.sightings.isEmpty())

    repository.setPending(BOB.uid, listOf(SECOND, BOBS))
    assertEquals(listOf(SECOND), notifier.sightings)
  }

  @Test
  fun withSightingsTurnedOff_nothingIsNotified_andTurningThemBackOnDoesNotReplayThem() = runTest {
    preferences.savePreferences(ALICE.uid, NotificationPreferences(newSightingOnMyAlert = false))
    auth.currentUser.value = ALICE
    viewModel()

    repository.setPending(ALICE.uid, listOf(FIRST))
    assertTrue("sightings are turned off", notifier.sightings.isEmpty())

    preferences.savePreferences(ALICE.uid, NotificationPreferences())
    repository.setPending(ALICE.uid, listOf(SECOND, FIRST))
    assertEquals(listOf(SECOND), notifier.sightings)
  }

  @Test
  fun turningOtherTypesOff_stillNotifiesSightings() = runTest {
    preferences.savePreferences(
        ALICE.uid,
        NotificationPreferences(lostPetNearHome = false, thanksReceived = false),
    )
    auth.currentUser.value = ALICE
    viewModel()

    repository.setPending(ALICE.uid, listOf(FIRST))

    assertEquals(listOf(FIRST), notifier.sightings)
    assertTrue(notifier.silentIds.isEmpty())
  }

  @Test
  fun duringQuietHours_sightingsArePostedSilently_andNormallyOnceTheyEnd() = runTest {
    preferences.savePreferences(ALICE.uid, NIGHTS_QUIET)
    auth.currentUser.value = ALICE
    viewModel()

    nowMillis = millisAt(hour = 23, minute = 30)
    repository.setPending(ALICE.uid, listOf(FIRST))
    nowMillis = millisAt(hour = 7, minute = 0)
    repository.setPending(ALICE.uid, listOf(SECOND, FIRST))

    assertEquals(listOf(FIRST, SECOND), notifier.sightings)
    assertEquals(listOf(FIRST.sightingId), notifier.silentIds)
  }

  @Test
  fun unreadablePreferences_notifyNormally() {
    preferences.failure = RuntimeException("offline")
    auth.currentUser.value = ALICE
    viewModel()

    repository.setPending(ALICE.uid, listOf(FIRST))

    assertEquals(listOf(FIRST), notifier.sightings)
    assertTrue(notifier.silentIds.isEmpty())
  }

  @Test
  fun sightingsTurnedOff_thenAFailedRead_stillNotifiesNothing() {
    val scripted = ScriptedPreferencesRepository()
    auth.currentUser.value = ALICE
    SightingNotifierViewModel(auth, repository, notifier, scripted, { nowMillis }, ZoneOffset.UTC)

    scripted.send(Result.success(NotificationPreferences(newSightingOnMyAlert = false)))
    scripted.send(Result.failure(RuntimeException("offline")))
    repository.setPending(ALICE.uid, listOf(FIRST))

    assertTrue("the failed read keeps them off", notifier.sightings.isEmpty())
  }

  @Test
  fun preferencesThatThrowWhenRead_stillLetSightingsBeNotified() {
    auth.currentUser.value = ALICE
    SightingNotifierViewModel(
        auth,
        repository,
        notifier,
        ThrowingPreferencesRepository(),
        { nowMillis },
        ZoneOffset.UTC,
    )

    repository.setPending(ALICE.uid, listOf(FIRST))

    assertEquals(listOf(FIRST), notifier.sightings)
  }

  @Test
  fun switchingUser_followsTheNewUsersPreferences() = runTest {
    preferences.savePreferences(ALICE.uid, NotificationPreferences(newSightingOnMyAlert = false))
    auth.currentUser.value = ALICE
    viewModel()

    auth.currentUser.value = BOB
    repository.setPending(BOB.uid, listOf(BOBS))

    assertEquals("Alice's switch is not Bob's", listOf(BOBS), notifier.sightings)
  }

  // ===================== Thanks received (#667) =====================

  @Test
  fun aNewThanks_isNotifiedOnce() = runTest {
    auth.currentUser.value = ALICE
    viewModel()

    thanks.thank(THANKS_MILO)

    assertEquals(listOf(THANKS_MILO), notifier.thanks)
    assertTrue(notifier.silentIds.isEmpty())

    // Another thanks: only that one is news
    thanks.thank(THANKS_LUNA)
    assertEquals(listOf(THANKS_MILO, THANKS_LUNA), notifier.thanks)
  }

  @Test
  fun thanksAlreadyReceivedWhenTheAppStarts_areNotNotified() = runTest {
    thanks.thank(THANKS_MILO)
    auth.currentUser.value = ALICE
    viewModel()

    assertTrue("already received at launch", notifier.thanks.isEmpty())

    // A restart, with the same thanks still there: nothing again
    viewModel()
    assertTrue(notifier.thanks.isEmpty())
  }

  @Test
  fun withThanksTurnedOff_nothingIsNotified() = runTest {
    preferences.savePreferences(ALICE.uid, NotificationPreferences(thanksReceived = false))
    auth.currentUser.value = ALICE
    viewModel()

    thanks.thank(THANKS_MILO)
    assertTrue("thanks are turned off", notifier.thanks.isEmpty())

    // Turned back on: the earlier thanks is not replayed, a new one is notified
    preferences.savePreferences(ALICE.uid, NotificationPreferences())
    thanks.thank(THANKS_LUNA)
    assertEquals(listOf(THANKS_LUNA), notifier.thanks)
  }

  @Test
  fun withSightingsTurnedOff_thanksAreStillNotified() = runTest {
    preferences.savePreferences(ALICE.uid, NotificationPreferences(newSightingOnMyAlert = false))
    auth.currentUser.value = ALICE
    viewModel()

    thanks.thank(THANKS_MILO)

    assertEquals(listOf(THANKS_MILO), notifier.thanks)
  }

  @Test
  fun duringQuietHours_thanksArePostedSilently() = runTest {
    preferences.savePreferences(ALICE.uid, NIGHTS_QUIET)
    auth.currentUser.value = ALICE
    viewModel()

    nowMillis = millisAt(hour = 23, minute = 30)
    thanks.thank(THANKS_MILO)

    assertEquals(listOf(THANKS_MILO), notifier.thanks)
    assertEquals(listOf(THANKS_MILO.id), notifier.silentIds)
  }

  @Test
  fun thanksToSomeoneElse_areNotNotified() = runTest {
    auth.currentUser.value = ALICE
    viewModel()

    thanks.thank(THANKS_MILO.copy(helperId = BOB.uid))

    assertTrue(notifier.thanks.isEmpty())
  }

  @Test
  fun unreadableThanks_notifyNothing_andSightingsGoOn() {
    thanks.failure = RuntimeException("offline")
    auth.currentUser.value = ALICE
    viewModel()

    repository.setPending(ALICE.uid, listOf(FIRST))

    assertTrue(notifier.thanks.isEmpty())
    assertEquals(listOf(FIRST), notifier.sightings)
  }

  @Test
  fun thanksThatThrowWhenRead_stillLetSightingsBeNotified() {
    auth.currentUser.value = ALICE
    SightingNotifierViewModel(
        auth,
        repository,
        notifier,
        preferences,
        { nowMillis },
        ZoneOffset.UTC,
        ThrowingThanksRepository(),
    )

    repository.setPending(ALICE.uid, listOf(FIRST))

    assertEquals(listOf(FIRST), notifier.sightings)
  }

  @Test
  fun factory_buildsTheViewModel() {
    // The Factory uses the real Firebase singletons, which don't exist in a unit test
    val collection = mock<CollectionReference>()
    val firestore = mock<FirebaseFirestore> { on { collection(any()) } doReturn collection }
    val firebaseAuth = mock<FirebaseAuth>()
    mockStatic(FirebaseAuth::class.java).use { authStatic ->
      mockStatic(FirebaseFirestore::class.java).use { firestoreStatic ->
        authStatic.`when`<FirebaseAuth> { FirebaseAuth.getInstance() }.thenReturn(firebaseAuth)
        firestoreStatic
            .`when`<FirebaseFirestore> { FirebaseFirestore.getInstance() }
            .thenReturn(firestore)

        val vm =
            SightingNotifierViewModel.Factory(notifier)
                .create(SightingNotifierViewModel::class.java, MutableCreationExtras())

        // Not the signed-in state: the auth singleton is shared with the other test classes
        assertNotNull(vm.uiState.value)
      }
    }
  }

  /** Preferences whose reading throws instead of returning a failure. */
  private class ThrowingPreferencesRepository : NotificationPreferencesRepository {
    override suspend fun getPreferences(uid: String) = error("broken")

    override fun observePreferences(uid: String): Flow<Result<NotificationPreferences>> = flow {
      error("broken")
    }

    override suspend fun savePreferences(
        uid: String,
        preferences: NotificationPreferences,
        before: NotificationPreferences?,
    ): Result<Unit> = error("broken")
  }

  /** Thanks whose reading throws instead of returning a failure. */
  private class ThrowingThanksRepository : ThanksRepository by FakeThanksRepository() {
    override fun observeThanksReceived(helperId: String): Flow<Result<List<Thanks>>> = flow {
      error("broken")
    }
  }

  /** [AuthRepository] whose signed-in user is set directly by the test. */
  private class SwitchableAuthRepository : AuthRepository {
    override val currentUser = MutableStateFlow<User?>(null)

    override suspend fun signInWithGoogle(idToken: String) = Result.success(ALICE)

    override suspend fun signOut(): Result<Unit> {
      currentUser.value = null
      return Result.success(Unit)
    }

    override suspend fun deleteAccount() = signOut()
  }

  private companion object {
    val NIGHTS_QUIET =
        NotificationPreferences(quietHours = QuietHours(startMinute = 22 * 60, endMinute = 7 * 60))

    /** A time on 30 Nov 2026 in UTC, the zone the ViewModel is given. */
    fun millisAt(hour: Int, minute: Int) =
        LocalDateTime.of(2026, 11, 30, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    val ALICE = User(uid = "alice", email = "alice@example.com")
    val BOB = User(uid = "bob", email = "bob@example.com")

    fun seen(sightingId: String) =
        SightingNotification(
            sightingId = sightingId,
            alertId = "alert",
            petName = "Milo",
            sightingPhotoUrl = null,
            seenAtMillis = 100L,
        )

    val FIRST = seen("first")
    val SECOND = seen("second")
    val BOBS = seen("bobs")

    /** Bob thanks Alice for her sighting on his alert. */
    val THANKS_MILO =
        Thanks(
            alertId = "milo-alert",
            ownerId = "bob",
            helperId = "alice",
            sightingId = "s1",
            petName = "Milo",
            thankedAtMillis = 100L,
        )
    val THANKS_LUNA =
        THANKS_MILO.copy(alertId = "luna-alert", petName = "Luna", thankedAtMillis = 200L)
  }
}
