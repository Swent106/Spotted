// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.MutableCreationExtras
import com.android.spotted.data.settings.LanguageRepositoryAppCompat
import com.android.spotted.data.settings.SettingsRepositoryDataStore
import com.android.spotted.data.settings.settingsDataStore
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepositoryLocal
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.auth.User
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.settings.AppLanguage
import com.android.spotted.model.settings.FakeLanguageRepository
import com.android.spotted.model.settings.FakeSettingsRepository
import com.android.spotted.model.settings.SettingsRepository
import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

  private lateinit var authRepository: ControllableAuthRepository
  private lateinit var user: User
  private val userRepository = FakeUserRepository()
  private val petRepository = PetRepositoryLocal()
  private val alertRepository = FakeAlertRepository()
  private var settingsRepository = CountingSettingsRepository()
  private var languageRepository = FakeLanguageRepository()

  /** Where the Factory test's mocked app keeps its files. */
  @get:Rule val settingsFolder = TemporaryFolder()

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    authRepository = ControllableAuthRepository()
    user = authRepository.signInWithGoogle("token").getOrThrow()
    userRepository.saveUser(
        UserProfile(uid = user.uid, name = "Rayen", email = "rayen@example.com", username = "rayen")
    )
  }

  @After
  fun tearDown() {
    // Before resetting Main: the cleared scopes still need it to finish
    clearFactoryViewModels()
    Dispatchers.resetMain()
  }

  /**
   * [FakeAuthRepository] whose sign-out can fail with [signOutFailure] or wait for [signOutGate],
   * and whose account deletion can fail with [deleteAccountFailure] or wait for
   * [deleteAccountGate].
   */
  private class ControllableAuthRepository(
      private val fake: FakeAuthRepository = FakeAuthRepository()
  ) : AuthRepository by fake {
    var signOutFailure: Throwable? = null
    var signOutGate: CompletableDeferred<Unit>? = null
    var signOutCalls = 0

    override suspend fun signOut(): Result<Unit> {
      signOutCalls++
      signOutGate?.await()
      signOutFailure?.let {
        return Result.failure(it)
      }
      return fake.signOut()
    }

    var deleteAccountFailure: Throwable? = null
    var deleteAccountGate: CompletableDeferred<Unit>? = null
    var deleteAccountCalls = 0

    override suspend fun deleteAccount(): Result<Unit> {
      deleteAccountCalls++
      deleteAccountGate?.await()
      deleteAccountFailure?.let {
        return Result.failure(it)
      }
      return fake.deleteAccount()
    }
  }

  /**
   * [FakeSettingsRepository] that counts the calls to [setThemeMode]. When [nextSaveGate] is set,
   * the next save waits for it before writing, like a slow disk.
   */
  private class CountingSettingsRepository(
      val fake: FakeSettingsRepository = FakeSettingsRepository()
  ) : SettingsRepository by fake {
    var setThemeModeCalls = 0
    var nextSaveGate: CompletableDeferred<Unit>? = null

    override suspend fun setThemeMode(mode: ThemeMode): Result<Unit> {
      setThemeModeCalls++
      val gate = nextSaveGate
      nextSaveGate = null
      gate?.await()
      return fake.setThemeMode(mode)
    }
  }

  private fun viewModel() =
      SettingsViewModel(
          authRepository,
          userRepository,
          petRepository,
          alertRepository,
          settingsRepository,
          languageRepository,
      )

  // ===================== Initial state =====================

  @Test
  fun initialState_isNotLeaving_andHasNoError() {
    assertEquals(SettingsUiState(isLeaving = false, errorMessage = null), viewModel().uiState.value)
  }

  // ===================== Language =====================

  @Test
  fun initialState_showsTheLanguageInUse() {
    languageRepository = FakeLanguageRepository(AppLanguage.FRENCH)

    assertEquals(AppLanguage.FRENCH, viewModel().uiState.value.language)
  }

  @Test
  fun refreshLanguage_showsALanguageChangedOutsideTheApp() {
    val vm = viewModel()
    // Changed in Android's app settings, not through this ViewModel
    languageRepository.setLanguage(AppLanguage.FRENCH)

    vm.refreshLanguage()

    assertEquals(AppLanguage.FRENCH, vm.uiState.value.language)
  }

  @Test
  fun onLanguageSelected_switchesTheApp_andShowsTheNewLanguage() {
    val vm = viewModel()

    vm.onLanguageSelected(AppLanguage.FRENCH)

    assertEquals(AppLanguage.FRENCH, languageRepository.language)
    assertEquals(AppLanguage.FRENCH, vm.uiState.value.language)
    assertNull(vm.uiState.value.languageErrorMessage)
  }

  @Test
  fun onLanguageSelected_backToSystem_followsThePhoneAgain() {
    languageRepository = FakeLanguageRepository(AppLanguage.ENGLISH)
    val vm = viewModel()

    vm.onLanguageSelected(AppLanguage.SYSTEM)

    assertEquals(AppLanguage.SYSTEM, languageRepository.language)
    assertEquals(AppLanguage.SYSTEM, vm.uiState.value.language)
  }

  @Test
  fun onLanguageSelected_languageInUse_changesNothing() {
    languageRepository = FakeLanguageRepository(AppLanguage.FRENCH)
    val vm = viewModel()

    vm.onLanguageSelected(AppLanguage.FRENCH)

    // Switching would redraw every screen for nothing
    assertEquals(0, languageRepository.setLanguageCalls)
  }

  @Test
  fun onLanguageSelected_refused_keepsTheLanguage_andShowsTheError() {
    languageRepository.failure = IllegalStateException("refused")
    val vm = viewModel()

    vm.onLanguageSelected(AppLanguage.FRENCH)

    assertEquals(AppLanguage.SYSTEM, vm.uiState.value.language)
    assertEquals(SettingsViewModel.LANGUAGE_SAVE_FAILED, vm.uiState.value.languageErrorMessage)
  }

  @Test
  fun onLanguageSelected_afterARefusal_clearsTheError() {
    languageRepository.failure = IllegalStateException("refused")
    val vm = viewModel()
    vm.onLanguageSelected(AppLanguage.FRENCH)

    languageRepository.failure = null
    vm.onLanguageSelected(AppLanguage.FRENCH)

    assertEquals(AppLanguage.FRENCH, vm.uiState.value.language)
    assertNull(vm.uiState.value.languageErrorMessage)
  }

  @Test
  fun onLanguageSelected_languageInUse_clearsTheError() {
    languageRepository.failure = IllegalStateException("refused")
    val vm = viewModel()
    vm.onLanguageSelected(AppLanguage.FRENCH)

    vm.onLanguageSelected(AppLanguage.SYSTEM)

    assertNull(vm.uiState.value.languageErrorMessage)
  }

  // ===================== Sign out: success =====================

  @Test
  fun signOut_success_clearsTheSignedInUser_withoutError() {
    val viewModel = viewModel()

    viewModel.signOut()

    assertNull(authRepository.currentUser.value)
    assertNull(viewModel.uiState.value.errorMessage)
    assertEquals(1, authRepository.signOutCalls)
  }

  // ===================== Sign out: failure =====================

  @Test
  fun signOut_failure_keepsTheUserSignedIn_andShowsAnError() {
    authRepository.signOutFailure = Exception("offline")
    val viewModel = viewModel()

    viewModel.signOut()

    assertEquals(user, authRepository.currentUser.value)
    assertEquals(SettingsViewModel.SIGN_OUT_FAILED, viewModel.uiState.value.errorMessage)
  }

  @Test
  fun signOut_failure_reenablesTheButtonForARetry() {
    authRepository.signOutFailure = Exception("offline")
    val viewModel = viewModel()

    viewModel.signOut()

    assertFalse(viewModel.uiState.value.isLeaving)
  }

  @Test
  fun signOut_retryAfterAFailure_clearsTheErrorAndSignsOut() {
    authRepository.signOutFailure = Exception("offline")
    val viewModel = viewModel()
    viewModel.signOut()
    authRepository.signOutFailure = null

    viewModel.signOut()

    assertNull(authRepository.currentUser.value)
    assertNull(viewModel.uiState.value.errorMessage)
    assertEquals(2, authRepository.signOutCalls)
  }

  // ===================== Sign out: in progress =====================

  @Test
  fun signOut_whileInProgress_isLeaving() {
    authRepository.signOutGate = CompletableDeferred()
    val viewModel = viewModel()

    viewModel.signOut()

    assertTrue(viewModel.uiState.value.isLeaving)
    assertEquals(user, authRepository.currentUser.value)
  }

  @Test
  fun signOut_whileInProgress_clearsThePreviousError() {
    authRepository.signOutFailure = Exception("offline")
    val viewModel = viewModel()
    viewModel.signOut()
    authRepository.signOutFailure = null
    authRepository.signOutGate = CompletableDeferred()

    viewModel.signOut()

    assertTrue(viewModel.uiState.value.isLeaving)
    assertNull(viewModel.uiState.value.errorMessage)
  }

  @Test
  fun signOut_tappedTwiceWhileInProgress_signsOutOnce() {
    val gate = CompletableDeferred<Unit>()
    authRepository.signOutGate = gate
    val viewModel = viewModel()

    viewModel.signOut()
    viewModel.signOut()
    gate.complete(Unit)

    assertEquals(1, authRepository.signOutCalls)
    assertNull(authRepository.currentUser.value)
  }

  // ===================== Delete account: confirmation =====================

  @Test
  fun requestDeleteAccount_showsTheConfirmationAndDeletesNothing() = runTest {
    addRexAndHisAlert()
    val viewModel = viewModel()

    viewModel.requestDeleteAccount()

    assertTrue(viewModel.uiState.value.isDeleteConfirmationVisible)
    assertFalse(viewModel.uiState.value.isLeaving)
    assertNothingDeleted()
  }

  @Test
  fun cancelDeleteAccount_hidesTheConfirmationAndDeletesNothing() = runTest {
    addRexAndHisAlert()
    val viewModel = viewModel()
    viewModel.requestDeleteAccount()

    viewModel.cancelDeleteAccount()

    assertFalse(viewModel.uiState.value.isDeleteConfirmationVisible)
    assertNothingDeleted()
  }

  @Test
  fun requestDeleteAccount_whileDeletingTheAccount_showsNoConfirmation() {
    authRepository.deleteAccountGate = CompletableDeferred()
    val viewModel = viewModel()
    viewModel.deleteAccount()

    viewModel.requestDeleteAccount()

    assertTrue(viewModel.uiState.value.isLeaving)
    assertFalse(viewModel.uiState.value.isDeleteConfirmationVisible)
  }

  @Test
  fun requestDeleteAccount_whileSigningOut_showsNoConfirmation() {
    authRepository.signOutGate = CompletableDeferred()
    val viewModel = viewModel()
    viewModel.signOut()

    viewModel.requestDeleteAccount()

    assertFalse(viewModel.uiState.value.isDeleteConfirmationVisible)
  }

  // ===================== Delete account: success =====================

  @Test
  fun deleteAccount_deletesTheProfileAndTheAccount() = runTest {
    viewModel().deleteAccount()

    assertNull(authRepository.currentUser.value)
    assertTrue(userRepository.getUser(user.uid).isFailure)
    assertEquals(1, authRepository.deleteAccountCalls)
  }

  @Test
  fun deleteAccount_alsoDeletesThePetsAndAlerts_soTheNextProfileStartsEmpty() = runTest {
    addRexAndHisAlert()
    val someoneElses = Pet(id = "milo", ownerId = "other", name = "Milo", species = Species.CAT)
    petRepository.addPet(someoneElses)

    viewModel().deleteAccount()

    assertEquals(emptyList<Pet>(), petRepository.getPetsByOwner(user.uid).getOrThrow())
    assertEquals(listOf(someoneElses), petRepository.getPetsByOwner("other").getOrThrow())
    assertEquals(emptyList<Alert>(), alertRepository.publishedAlerts)
  }

  @Test
  fun deleteAccount_afterTheConfirmation_hidesIt() {
    val viewModel = viewModel()
    viewModel.requestDeleteAccount()

    viewModel.deleteAccount()

    assertFalse(viewModel.uiState.value.isDeleteConfirmationVisible)
    assertNull(authRepository.currentUser.value)
  }

  // ===================== Delete account: failure =====================

  @Test
  fun deleteAccount_whenTheAccountCannotBeDeleted_stillSignsOut() = runTest {
    authRepository.deleteAccountFailure = IllegalStateException("Recent login required")

    viewModel().deleteAccount()

    assertNull(authRepository.currentUser.value)
    assertTrue(userRepository.getUser(user.uid).isFailure)
    assertEquals(1, authRepository.signOutCalls)
  }

  @Test
  fun deleteAccount_whenNeitherDeleteNorSignOutWork_showsTheSignOutError() {
    authRepository.deleteAccountFailure = IllegalStateException("Recent login required")
    authRepository.signOutFailure = Exception("offline")
    val viewModel = viewModel()

    viewModel.deleteAccount()

    assertEquals(SettingsViewModel.SIGN_OUT_FAILED, viewModel.uiState.value.errorMessage)
    assertFalse(viewModel.uiState.value.isLeaving)
  }

  @Test
  fun deleteAccount_whenTheProfileCannotBeDeleted_staysSignedInWithAnError() {
    val viewModel = viewModel()
    viewModel.requestDeleteAccount()
    userRepository.failure = IllegalStateException("offline")

    viewModel.deleteAccount()

    assertEquals(SettingsViewModel.DELETE_FAILED, viewModel.uiState.value.errorMessage)
    assertFalse(viewModel.uiState.value.isDeleteConfirmationVisible)
    // Not leaving any more: the user can try again
    assertFalse(viewModel.uiState.value.isLeaving)
    assertEquals(user, authRepository.currentUser.value)
    assertEquals(0, authRepository.deleteAccountCalls)
  }

  @Test
  fun deleteAccount_whenTheAlertsCannotBeDeleted_deletesNothingElse() = runTest {
    addRexAndHisAlert()
    alertRepository.failure = IllegalStateException("offline")
    val viewModel = viewModel()

    viewModel.deleteAccount()

    assertEquals(SettingsViewModel.DELETE_FAILED, viewModel.uiState.value.errorMessage)
    // Alerts go first: the profile and Rex must still be there, or they'd come back without them
    alertRepository.failure = null
    assertNothingDeleted()
    assertEquals(0, authRepository.deleteAccountCalls)
  }

  // ===================== Clearing the Google account =====================

  @Test
  fun signOut_clearsTheGoogleAccountBeforeSigningOut() {
    var signOutCallsWhenCleared = -1

    viewModel().signOut { signOutCallsWhenCleared = authRepository.signOutCalls }

    assertEquals(0, signOutCallsWhenCleared)
    assertNull(authRepository.currentUser.value)
  }

  @Test
  fun deleteAccount_clearsTheGoogleAccountBeforeDeleting() {
    var deleteCallsWhenCleared = -1

    viewModel().deleteAccount { deleteCallsWhenCleared = authRepository.deleteAccountCalls }

    assertEquals(0, deleteCallsWhenCleared)
    assertNull(authRepository.currentUser.value)
  }

  @Test
  fun signOut_whileClearingTheGoogleAccountForTheDeletion_isIgnored() = runTest {
    addRexAndHisAlert()
    val clearing = CompletableDeferred<Unit>()
    val viewModel = viewModel()
    viewModel.deleteAccount { clearing.await() }

    // Already leaving: the buttons are disabled before Credential Manager answers
    assertTrue(viewModel.uiState.value.isLeaving)
    viewModel.signOut()
    clearing.complete(Unit)

    assertEquals(0, authRepository.signOutCalls)
    assertEquals(1, authRepository.deleteAccountCalls)
    assertTrue(userRepository.getUser(user.uid).isFailure)
    assertEquals(emptyList<Pet>(), petRepository.getPetsByOwner(user.uid).getOrThrow())
  }

  // ===================== Delete account: in progress =====================

  @Test
  fun deleteAccount_tappedTwiceWhileInProgress_deletesOnce() {
    val gate = CompletableDeferred<Unit>()
    authRepository.deleteAccountGate = gate
    val viewModel = viewModel()

    viewModel.deleteAccount()
    viewModel.deleteAccount()
    gate.complete(Unit)

    assertEquals(1, authRepository.deleteAccountCalls)
    assertNull(authRepository.currentUser.value)
  }

  @Test
  fun deleteAccount_whileSigningOut_deletesNothing() = runTest {
    addRexAndHisAlert()
    authRepository.signOutGate = CompletableDeferred()
    val viewModel = viewModel()
    viewModel.signOut()

    viewModel.deleteAccount()

    assertNothingDeleted()
  }

  @Test
  fun signOut_whileDeletingTheAccount_doesNotSignOut() {
    authRepository.deleteAccountGate = CompletableDeferred()
    val viewModel = viewModel()
    viewModel.deleteAccount()

    viewModel.signOut()

    assertEquals(0, authRepository.signOutCalls)
  }

  private suspend fun addRexAndHisAlert() {
    petRepository.addPet(Pet(id = "rex", ownerId = user.uid, name = "Rex", species = Species.DOG))
    alertRepository.publishAlert(
        Alert(
            id = "alert-rex",
            petId = "rex",
            ownerId = user.uid,
            lastKnownLocation = Location(46.52, 6.63),
            lostAtMillis = 0L,
            petName = "Rex",
            petSpecies = Species.DOG,
        )
    )
  }

  /** The account, profile, pet and alert added by [addRexAndHisAlert] are all still there. */
  private suspend fun assertNothingDeleted() {
    assertEquals(user, authRepository.currentUser.value)
    assertTrue(userRepository.getUser(user.uid).isSuccess)
    assertEquals(listOf("rex"), petRepository.getPetsByOwner(user.uid).getOrThrow().map { it.id })
    assertEquals(listOf("alert-rex"), alertRepository.publishedAlerts.map { it.id })
  }

  // ===================== Theme =====================

  @Test
  fun themeMode_withNothingSaved_isSystem_withoutError() {
    val state = viewModel().uiState.value

    assertEquals(ThemeMode.SYSTEM, state.themeMode)
    assertNull(state.themeErrorMessage)
  }

  @Test
  fun themeMode_isTheSavedTheme() {
    settingsRepository = CountingSettingsRepository(FakeSettingsRepository(ThemeMode.DARK))

    assertEquals(ThemeMode.DARK, viewModel().uiState.value.themeMode)
  }

  @Test
  fun themeMode_followsAThemeSavedElsewhere() = runTest {
    val viewModel = viewModel()

    settingsRepository.fake.setThemeMode(ThemeMode.LIGHT)

    assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
  }

  @Test
  fun onThemeSelected_savesTheTheme_andShowsItAsSelected() = runTest {
    val viewModel = viewModel()

    viewModel.onThemeSelected(ThemeMode.DARK)

    assertEquals(ThemeMode.DARK, settingsRepository.themeMode.first())
    assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
    assertEquals(1, settingsRepository.setThemeModeCalls)
  }

  @Test
  fun onThemeSelected_eachPick_isSaved() = runTest {
    val viewModel = viewModel()

    viewModel.onThemeSelected(ThemeMode.DARK)
    viewModel.onThemeSelected(ThemeMode.LIGHT)
    viewModel.onThemeSelected(ThemeMode.SYSTEM)

    assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)
    assertEquals(3, settingsRepository.setThemeModeCalls)
  }

  @Test
  fun onThemeSelected_theThemeAlreadySelected_savesNothing() {
    settingsRepository = CountingSettingsRepository(FakeSettingsRepository(ThemeMode.LIGHT))
    val viewModel = viewModel()

    viewModel.onThemeSelected(ThemeMode.LIGHT)

    assertEquals(0, settingsRepository.setThemeModeCalls)
    assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
  }

  @Test
  fun onThemeSelected_failure_keepsThePreviousTheme_andShowsAThemeError() {
    settingsRepository.fake.failure = Exception("disk full")
    val viewModel = viewModel()

    viewModel.onThemeSelected(ThemeMode.DARK)

    val state = viewModel.uiState.value
    assertEquals(ThemeMode.SYSTEM, state.themeMode)
    assertEquals(SettingsViewModel.THEME_SAVE_FAILED, state.themeErrorMessage)
    // The Account section's error is for signing out and deleting only
    assertNull(state.errorMessage)
  }

  @Test
  fun onThemeSelected_successAfterAFailure_clearsTheThemeError() {
    settingsRepository.fake.failure = Exception("disk full")
    val viewModel = viewModel()
    viewModel.onThemeSelected(ThemeMode.DARK)
    settingsRepository.fake.failure = null

    viewModel.onThemeSelected(ThemeMode.DARK)

    assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
    assertNull(viewModel.uiState.value.themeErrorMessage)
  }

  @Test
  fun onThemeSelected_backToTheSavedThemeWhileASaveIsRunning_savesTheLastTap() = runTest {
    val slowSave = CompletableDeferred<Unit>()
    settingsRepository.nextSaveGate = slowSave
    val viewModel = viewModel()

    // Saved: SYSTEM. DARK is still being written when SYSTEM is tapped
    viewModel.onThemeSelected(ThemeMode.DARK)
    viewModel.onThemeSelected(ThemeMode.SYSTEM)
    slowSave.complete(Unit)

    assertEquals(ThemeMode.SYSTEM, settingsRepository.themeMode.first())
    assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)
  }

  @Test
  fun onThemeSelected_twoQuickTaps_theSlowFirstSaveDoesNotWin() = runTest {
    val slowSave = CompletableDeferred<Unit>()
    settingsRepository.nextSaveGate = slowSave
    val viewModel = viewModel()

    viewModel.onThemeSelected(ThemeMode.DARK)
    viewModel.onThemeSelected(ThemeMode.LIGHT)
    // The DARK save would finish last: it was cancelled, so it writes nothing
    slowSave.complete(Unit)

    assertEquals(ThemeMode.LIGHT, settingsRepository.themeMode.first())
    assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
    assertNull(viewModel.uiState.value.themeErrorMessage)
  }

  @Test
  fun onThemeSelected_sameThemeTwiceWhileItIsSaved_savesOnce() {
    settingsRepository.nextSaveGate = CompletableDeferred()
    val viewModel = viewModel()

    viewModel.onThemeSelected(ThemeMode.DARK)
    viewModel.onThemeSelected(ThemeMode.DARK)

    assertEquals(1, settingsRepository.setThemeModeCalls)
  }

  @Test
  fun onThemeSelected_theSavedThemeAfterAFailure_clearsTheThemeError() {
    settingsRepository.fake.failure = Exception("disk full")
    val viewModel = viewModel()
    viewModel.onThemeSelected(ThemeMode.DARK)

    // SYSTEM is still the saved theme: nothing to save, but the error no longer applies
    viewModel.onThemeSelected(ThemeMode.SYSTEM)

    assertNull(viewModel.uiState.value.themeErrorMessage)
    assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)
    assertEquals(1, settingsRepository.setThemeModeCalls)
  }

  @Test
  fun onThemeSelected_whileSigningOut_isStillSaved() {
    authRepository.signOutGate = CompletableDeferred()
    val viewModel = viewModel()
    viewModel.signOut()

    viewModel.onThemeSelected(ThemeMode.DARK)

    assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
    assertTrue(viewModel.uiState.value.isLeaving)
  }

  // ===================== Factory =====================

  /** The stores of the ViewModels built by [createWithFactory], and the jobs of their scopes. */
  private val factoryViewModels = mutableListOf<Pair<ViewModelStore, Job>>()

  /**
   * Clears the ViewModels built by [createWithFactory] and waits for their scopes to end. Their
   * real DataStore reads the theme on Dispatchers.IO: left running, a read could end after
   * Dispatchers.resetMain() and crash whichever test runs next.
   */
  private fun clearFactoryViewModels() = runBlocking {
    factoryViewModels.forEach { (store, job) ->
      store.clear()
      withTimeout(SCOPE_END_TIMEOUT_MILLIS) { job.join() }
    }
    factoryViewModels.clear()
  }

  /**
   * Builds the ViewModel through its Factory. The Firebase singletons would crash in a unit test
   * (the repositories read them when they are created), so they are mocked; the mocked app keeps
   * the settings file in [settingsFolder]. The ViewModel is kept in a store, cleared after the
   * test, like a closed screen.
   */
  private fun createWithFactory(): Pair<SettingsViewModel, Application> {
    val firebaseAuth: FirebaseAuth = mock { on { currentUser } doReturn null }
    val collection = mock<CollectionReference>()
    val firestore = mock<FirebaseFirestore> { on { collection(any()) } doReturn collection }
    val application = mock<Application> { on { filesDir } doReturn settingsFolder.root }
    // The settings DataStore is created from the application context
    whenever(application.applicationContext).thenReturn(application)
    mockStatic(FirebaseAuth::class.java).use { firebaseAuthStatic ->
      mockStatic(FirebaseFirestore::class.java).use { firestoreStatic ->
        firebaseAuthStatic
            .`when`<FirebaseAuth> { FirebaseAuth.getInstance() }
            .thenReturn(firebaseAuth)
        firestoreStatic
            .`when`<FirebaseFirestore> { FirebaseFirestore.getInstance() }
            .thenReturn(firestore)
        // The photo repository, used to delete the pets' photos, needs the app
        val extras =
            MutableCreationExtras().apply {
              set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, application)
            }
        val store = ViewModelStore()
        val created =
            ViewModelProvider.create(store, SettingsViewModel.Factory, extras)[
                    SettingsViewModel::class.java]
        factoryViewModels += store to created.viewModelScope.coroutineContext.job
        return created to application
      }
    }
  }

  /** The private field [name] of [owner]: the repositories are private. */
  private fun privateField(owner: Any, name: String): Any? =
      owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner)

  @Test
  fun factory_usesTheSharedAuthRepository() {
    val (created, _) = createWithFactory()

    // The app-wide instance, not a new one
    assertSame(AuthRepositoryProvider.authRepository, privateField(created, "authRepository"))
  }

  @Test
  fun factory_usesTheAppsSingleSettingsDataStore() {
    val (created, application) = createWithFactory()

    // A second DataStore on the same file would crash the app: MainViewModel uses this one too
    val settingsRepository = privateField(created, "settingsRepository")
    assertTrue(settingsRepository is SettingsRepositoryDataStore)
    assertSame(application.settingsDataStore, privateField(settingsRepository!!, "dataStore"))
  }

  @Test
  fun factory_switchesTheLanguageThroughAppCompat() {
    val (created, _) = createWithFactory()

    assertTrue(privateField(created, "languageRepository") is LanguageRepositoryAppCompat)
  }

  private companion object {
    /** How long a cleared ViewModel's scope may take to end, its DataStore read included. */
    const val SCOPE_END_TIMEOUT_MILLIS = 5_000L
  }
}
