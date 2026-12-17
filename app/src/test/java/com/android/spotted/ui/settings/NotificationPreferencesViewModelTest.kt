// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.MutableCreationExtras
import com.android.spotted.data.notification.NotificationPreferencesRepositoryFirestore
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.auth.User
import com.android.spotted.model.notification.FakeNotificationPreferencesRepository
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import com.android.spotted.model.notification.QuietHours
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationPreferencesViewModelTest {

  private lateinit var auth: FakeAuthRepository
  private lateinit var uid: String
  private lateinit var repository: FakeNotificationPreferencesRepository

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    auth = FakeAuthRepository()
    uid = auth.signInWithGoogle("token").getOrThrow().uid
    repository = FakeNotificationPreferencesRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun createViewModel(
      prefsRepository: NotificationPreferencesRepository = repository,
      authRepository: AuthRepository = auth,
  ) = NotificationPreferencesViewModel(authRepository, prefsRepository)

  private suspend fun savedPreferences() = repository.getPreferences(uid).getOrThrow()

  // ===================== Loading =====================

  @Test
  fun neverSaved_showsEverythingOn_andCanEdit() {
    val state = createViewModel().uiState.value

    assertEquals(NotificationPreferences(), state.preferences)
    assertFalse(state.isLoading)
    assertNull(state.loadErrorMessage)
    assertTrue(state.canEdit)
  }

  @Test
  fun savedPreferences_areShown() {
    val stored =
        NotificationPreferences(
            lostPetNearHome = false,
            thanksReceived = false,
            quietHours = QuietHours(23 * 60, 6 * 60),
        )
    repository = FakeNotificationPreferencesRepository(mapOf(uid to stored))

    assertEquals(stored, createViewModel().uiState.value.preferences)
  }

  @Test
  fun loadFailure_showsTheError_andCannotEdit() {
    repository.failure = RuntimeException("offline")

    val state = createViewModel().uiState.value

    assertEquals(NotificationPreferencesViewModel.LOAD_FAILED, state.loadErrorMessage)
    assertFalse(state.isLoading)
    assertFalse(state.canEdit)
  }

  @Test
  fun signedOut_showsTheError_andSavesNothing() = runTest {
    auth.signOut()
    val viewModel = createViewModel()

    viewModel.onThanksReceivedChanged(false)

    assertEquals(
        NotificationPreferencesViewModel.LOAD_FAILED,
        viewModel.uiState.value.loadErrorMessage,
    )
    assertEquals(0, repository.saveCalls)
  }

  @Test
  fun signingOutAfterLoading_stopsEditing() = runTest {
    val viewModel = createViewModel()

    auth.signOut()

    assertFalse(viewModel.uiState.value.canEdit)
  }

  @Test
  fun stillLoading_ignoresChanges() = runTest {
    // Never answers: the preferences are never read
    val silent =
        object : NotificationPreferencesRepository by repository {
          override fun observePreferences(uid: String) =
              emptyFlow<Result<NotificationPreferences>>()
        }
    val viewModel = createViewModel(silent)

    viewModel.onLostPetNearHomeChanged(false)

    assertTrue(viewModel.uiState.value.isLoading)
    assertEquals(0, repository.saveCalls)
  }

  // ===================== Switches =====================

  @Test
  fun eachSwitch_savesItsType_andShowsIt() = runTest {
    val viewModel = createViewModel()

    viewModel.onLostPetNearHomeChanged(false)
    viewModel.onNewSightingOnMyAlertChanged(false)
    viewModel.onThanksReceivedChanged(false)

    val expected =
        NotificationPreferences(
            newSightingOnMyAlert = false,
            lostPetNearHome = false,
            thanksReceived = false,
        )
    assertEquals(expected, savedPreferences())
    assertEquals(expected, viewModel.uiState.value.preferences)
    assertEquals(3, repository.saveCalls)
  }

  @Test
  fun aSwitchChangedOnAnotherPhone_notSeenYet_isKept_whenThisPhoneChangesAnother() = runTest {
    // This phone hasn't received the other phone's change yet (offline): it shows what it loaded
    val notSynced =
        object : NotificationPreferencesRepository by repository {
          override fun observePreferences(uid: String) =
              flowOf(Result.success(NotificationPreferences()))
        }
    val viewModel = createViewModel(notSynced)
    repository.savePreferences(uid, NotificationPreferences(lostPetNearHome = false))

    viewModel.onThanksReceivedChanged(false)

    assertEquals(
        NotificationPreferences(lostPetNearHome = false, thanksReceived = false),
        savedPreferences(),
    )
  }

  @Test
  fun failedSave_keepsTheSavedValue_andShowsTheError_untilTheNextSave() = runTest {
    val viewModel = createViewModel()
    repository.failure = RuntimeException("offline")

    viewModel.onThanksReceivedChanged(false)

    // The switch didn't move
    assertTrue(viewModel.uiState.value.preferences.thanksReceived)
    assertEquals(
        NotificationPreferencesViewModel.SAVE_FAILED,
        viewModel.uiState.value.saveErrorMessage,
    )

    repository.failure = null
    viewModel.onThanksReceivedChanged(false)

    assertNull(viewModel.uiState.value.saveErrorMessage)
    assertFalse(viewModel.uiState.value.preferences.thanksReceived)
  }

  @Test
  fun quickChanges_buildOnTheOneStillBeingSaved() = runTest {
    val controlled = ControlledRepository(repository)
    val viewModel = createViewModel(controlled)

    viewModel.onLostPetNearHomeChanged(false) // still being saved
    viewModel.onThanksReceivedChanged(false)
    controlled.finish(0, succeed = true)
    controlled.finish(1, succeed = true)

    // The second change didn't undo the first one
    assertEquals(
        NotificationPreferences(lostPetNearHome = false, thanksReceived = false),
        savedPreferences(),
    )
  }

  @Test
  fun anOlderSaveFailing_whileANewerOneRuns_doesNotDropTheNewerChange() = runTest {
    val controlled = ControlledRepository(repository)
    val viewModel = createViewModel(controlled)

    viewModel.onLostPetNearHomeChanged(false) // save 0: will fail
    viewModel.onThanksReceivedChanged(false) // save 1: still running
    controlled.finish(0, succeed = false)
    // Must build on save 1, not on what was saved before it
    viewModel.onNewSightingOnMyAlertChanged(false) // save 2
    controlled.finish(1, succeed = true)
    controlled.finish(2, succeed = true)

    assertEquals(
        NotificationPreferences(
            newSightingOnMyAlert = false,
            lostPetNearHome = false,
            thanksReceived = false,
        ),
        savedPreferences(),
    )
    // The last save worked, and it carried the failed change too: no error
    assertNull(viewModel.uiState.value.saveErrorMessage)
  }

  @Test
  fun theLastSaveFailing_showsTheError_andTheNextChangeStartsFromWhatIsSaved() = runTest {
    val controlled = ControlledRepository(repository)
    val viewModel = createViewModel(controlled)

    viewModel.onLostPetNearHomeChanged(false) // save 0: works
    viewModel.onThanksReceivedChanged(false) // save 1: fails
    controlled.finish(0, succeed = true)
    controlled.finish(1, succeed = false)

    assertEquals(
        NotificationPreferencesViewModel.SAVE_FAILED,
        viewModel.uiState.value.saveErrorMessage,
    )

    viewModel.onNewSightingOnMyAlertChanged(false) // save 2
    controlled.finish(2, succeed = true)

    // Thanks stays on: its save failed, so the next change starts from what is saved
    assertEquals(
        NotificationPreferences(newSightingOnMyAlert = false, lostPetNearHome = false),
        savedPreferences(),
    )
    assertNull(viewModel.uiState.value.saveErrorMessage)
  }

  // ===================== Changing user =====================

  @Test
  fun anotherUserSigningInDuringASave_doesNotGetThePreviousUsersChanges() = runTest {
    val users = SwitchableAuthRepository(USER_A)
    val controlled = ControlledRepository(repository)
    val viewModel = createViewModel(controlled, users)

    viewModel.onLostPetNearHomeChanged(false) // A's save: still running
    users.switchTo(USER_B)
    viewModel.onThanksReceivedChanged(false) // B's change
    controlled.finish(0, succeed = true)
    controlled.finish(1, succeed = true)

    // B only has their own change; A's went to A
    assertEquals(
        NotificationPreferences(thanksReceived = false),
        repository.getPreferences(USER_B).getOrThrow(),
    )
    assertEquals(
        NotificationPreferences(lostPetNearHome = false),
        repository.getPreferences(USER_A).getOrThrow(),
    )
    assertEquals(
        NotificationPreferences(thanksReceived = false),
        viewModel.uiState.value.preferences,
    )
  }

  @Test
  fun aPreviousUsersFailedSave_showsNoErrorToTheNextUser() = runTest {
    val users = SwitchableAuthRepository(USER_A)
    val controlled = ControlledRepository(repository)
    val viewModel = createViewModel(controlled, users)

    viewModel.onLostPetNearHomeChanged(false) // A's save
    users.switchTo(USER_B)
    controlled.finish(0, succeed = false)

    assertNull(viewModel.uiState.value.saveErrorMessage)
    assertTrue(viewModel.uiState.value.canEdit)
  }

  @Test
  fun changingUser_reloadsBeforeAnythingCanBeChanged() = runTest {
    val users = SwitchableAuthRepository(USER_A)
    repository =
        FakeNotificationPreferencesRepository(
            mapOf(USER_A to NotificationPreferences(lostPetNearHome = false))
        )
    val silentForB =
        object : NotificationPreferencesRepository by repository {
          override fun observePreferences(uid: String) =
              if (uid == USER_B) emptyFlow() else repository.observePreferences(uid)
        }
    val viewModel = createViewModel(silentForB, users)
    assertFalse(viewModel.uiState.value.preferences.lostPetNearHome)

    users.switchTo(USER_B) // B's preferences never arrive

    // A's preferences are no longer shown, and nothing can be saved for B from them
    assertTrue(viewModel.uiState.value.isLoading)
    assertEquals(NotificationPreferences(), viewModel.uiState.value.preferences)
    viewModel.onThanksReceivedChanged(false)
    assertEquals(0, repository.saveCalls)
  }

  // ===================== Quiet hours =====================

  @Test
  fun turningQuietHoursOn_savesTheDefaultTimes_andOffRemovesThem() = runTest {
    val viewModel = createViewModel()

    viewModel.onQuietHoursEnabledChanged(true)
    assertEquals(
        NotificationPreferencesViewModel.DEFAULT_QUIET_HOURS,
        savedPreferences().quietHours,
    )
    assertEquals(
        QuietHours(22 * 60, 7 * 60),
        viewModel.uiState.value.preferences.quietHours,
    )

    viewModel.onQuietHoursEnabledChanged(false)
    assertNull(savedPreferences().quietHours)
  }

  @Test
  fun turningQuietHoursOnAgain_keepsTimesAlreadySaved() = runTest {
    val custom = QuietHours(23 * 60, 6 * 60)
    repository =
        FakeNotificationPreferencesRepository(
            mapOf(uid to NotificationPreferences(quietHours = custom))
        )
    val viewModel = createViewModel()

    viewModel.onQuietHoursEnabledChanged(true)

    assertEquals(custom, savedPreferences().quietHours)
  }

  @Test
  fun changingStartAndEnd_savesThem() = runTest {
    val viewModel = createViewModel()
    viewModel.onQuietHoursEnabledChanged(true)

    viewModel.onQuietHoursStartChanged(21 * 60 + 30)
    viewModel.onQuietHoursEndChanged(8 * 60)

    assertEquals(QuietHours(21 * 60 + 30, 8 * 60), savedPreferences().quietHours)
    assertNull(viewModel.uiState.value.quietHoursErrorMessage)
  }

  @Test
  fun sameStartAndEnd_isRefused_andSavesNothing_untilAValidTime() = runTest {
    val viewModel = createViewModel()
    viewModel.onQuietHoursEnabledChanged(true)
    val savesBefore = repository.saveCalls

    // The default end is 07:00
    viewModel.onQuietHoursStartChanged(7 * 60)

    assertEquals(
        NotificationPreferencesViewModel.QUIET_HOURS_SAME_TIME,
        viewModel.uiState.value.quietHoursErrorMessage,
    )
    assertEquals(savesBefore, repository.saveCalls)
    assertEquals(
        NotificationPreferencesViewModel.DEFAULT_QUIET_HOURS,
        savedPreferences().quietHours,
    )

    viewModel.onQuietHoursStartChanged(6 * 60)

    assertNull(viewModel.uiState.value.quietHoursErrorMessage)
    assertEquals(QuietHours(6 * 60, 7 * 60), savedPreferences().quietHours)
  }

  @Test
  fun turningQuietHoursOff_clearsTheirError() = runTest {
    val viewModel = createViewModel()
    viewModel.onQuietHoursEnabledChanged(true)
    viewModel.onQuietHoursEndChanged(22 * 60)

    viewModel.onQuietHoursEnabledChanged(false)

    assertNull(viewModel.uiState.value.quietHoursErrorMessage)
  }

  @Test
  fun changingTimes_whileQuietHoursAreOff_isIgnored() = runTest {
    val viewModel = createViewModel()

    viewModel.onQuietHoursStartChanged(21 * 60)
    viewModel.onQuietHoursEndChanged(6 * 60)

    assertEquals(0, repository.saveCalls)
    assertNull(savedPreferences().quietHours)
  }

  // ===================== Factory =====================

  @Test
  fun factory_usesTheSharedAuthRepository_andFirestore() {
    val firebaseAuth: FirebaseAuth = mock { on { currentUser } doReturn null }
    val collection = mock<CollectionReference>()
    val firestore = mock<FirebaseFirestore> { on { collection(any()) } doReturn collection }
    mockStatic(FirebaseAuth::class.java).use { authStatic ->
      mockStatic(FirebaseFirestore::class.java).use { firestoreStatic ->
        authStatic.`when`<FirebaseAuth> { FirebaseAuth.getInstance() }.thenReturn(firebaseAuth)
        firestoreStatic
            .`when`<FirebaseFirestore> { FirebaseFirestore.getInstance() }
            .thenReturn(firestore)

        // Kept in a store and cleared at the end, like a closed screen: otherwise its scope would
        // keep following the app-wide auth repository after this test, into the next ones
        val store = ViewModelStore()
        try {
          val created =
              ViewModelProvider.create(
                      store,
                      NotificationPreferencesViewModel.Factory,
                      MutableCreationExtras(),
                  )[NotificationPreferencesViewModel::class.java]

          assertSame(AuthRepositoryProvider.authRepository, privateField(created, "authRepository"))
          assertTrue(
              privateField(created, "preferencesRepository")
                  is NotificationPreferencesRepositoryFirestore
          )
        } finally {
          store.clear()
        }
      }
    }
  }

  /** The private field [name] of [owner]: the repositories are private. */
  private fun privateField(owner: Any, name: String): Any? =
      owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner)

  /** [delegate], whose saves wait for [gate] when it is set. */
  /**
   * [delegate] whose saves each wait until the test calls [finish] with their index (0 for the
   * first save), so overlapping saves can end in any order, each working or failing.
   */
  private class ControlledRepository(private val delegate: FakeNotificationPreferencesRepository) :
      NotificationPreferencesRepository by delegate {
    private val outcomes = mutableListOf<CompletableDeferred<Boolean>>()

    override suspend fun savePreferences(
        uid: String,
        preferences: NotificationPreferences,
        before: NotificationPreferences?,
    ): Result<Unit> {
      val outcome = CompletableDeferred<Boolean>().also { outcomes += it }
      return if (outcome.await()) delegate.savePreferences(uid, preferences, before)
      else Result.failure(RuntimeException("offline"))
    }

    /** Ends save number [index]: it is stored if [succeed], otherwise it fails. */
    fun finish(index: Int, succeed: Boolean) {
      outcomes[index].complete(succeed)
    }
  }

  /** An [AuthRepository] whose signed-in user the test can change. */
  private class SwitchableAuthRepository(uid: String) : AuthRepository {
    override val currentUser = MutableStateFlow<User?>(User(uid, "$uid@spotted.test"))

    /** Signs the current user out and [uid] in. */
    fun switchTo(uid: String) {
      currentUser.value = User(uid, "$uid@spotted.test")
    }

    override suspend fun signInWithGoogle(idToken: String) = Result.success(currentUser.value!!)

    override suspend fun signOut() = Result.success(Unit).also { currentUser.value = null }

    override suspend fun deleteAccount() = Result.success(Unit)
  }

  private companion object {
    const val USER_A = "user-a"
    const val USER_B = "user-b"
  }
}
