// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeNetworkMonitor
import com.android.spotted.model.settings.FakeSettingsRepository
import com.android.spotted.model.settings.SettingsRepository
import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.model.sync.FakeSyncStatusRepository
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class MainViewModelTest {

  private val testDispatcher = UnconfinedTestDispatcher()
  private lateinit var authRepository: FakeAuthRepository
  private lateinit var userRepository: FakeUserRepository
  private lateinit var network: FakeNetworkMonitor
  private lateinit var settingsRepository: SettingsRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    authRepository = FakeAuthRepository()
    userRepository = FakeUserRepository()
    network = FakeNetworkMonitor(online = true)
    settingsRepository = FakeSettingsRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun whileTheProfileIsRead_startDestinationIsLoading() = runTest {
    authRepository.signInWithGoogle("fake_token")
    Dispatchers.setMain(StandardTestDispatcher())

    // The collection has not run yet: the start screen is still unknown
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(StartDestination.LOADING, viewModel.uiState.value.destination)
  }

  @Test
  fun whenNotSignedIn_startDestinationIsSignIn() = runTest {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(StartDestination.SIGNIN, viewModel.uiState.value.destination)
  }

  @Test
  fun whenSignedInWithoutProfile_startDestinationIsPersonalInfo() = runTest {
    authRepository.signInWithGoogle("fake_token")

    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(StartDestination.PERSONAL_INFO, viewModel.uiState.value.destination)
  }

  @Test
  fun whenSignedInWithProfile_startDestinationIsHome() = runTest {
    val signInResult = authRepository.signInWithGoogle("fake_token")
    val user = signInResult.getOrThrow()

    val profile =
        UserProfile(
            uid = user.uid,
            name = "Test User",
            phone = "1234567890",
            email = user.email,
            homeArea = "Lausanne",
        )
    userRepository.saveUser(profile)

    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(StartDestination.HOME, viewModel.uiState.value.destination)
  }

  @Test
  fun beforeWatching_isOnlineAndNetworkIsNotWatched() {
    network.online = false

    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertTrue(viewModel.uiState.value.isOnline)
    assertFalse(network.isWatched)
  }

  @Test
  fun whenWatchingOnline_isOnline() {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    viewModel.startWatchingNetwork()

    assertTrue(viewModel.uiState.value.isOnline)
    assertTrue(network.isWatched)
  }

  @Test
  fun whenWatchingOffline_isOffline() {
    network.online = false
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    viewModel.startWatchingNetwork()

    assertFalse(viewModel.uiState.value.isOnline)
  }

  @Test
  fun whenConnectionDropsThenComesBack_isOnlineFollowsIt() {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)
    viewModel.startWatchingNetwork()

    network.online = false
    assertFalse(viewModel.uiState.value.isOnline)

    network.online = true
    assertTrue(viewModel.uiState.value.isOnline)
  }

  @Test
  fun afterStopWatching_networkIsNotWatchedAndLastValueIsKept() {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)
    viewModel.startWatchingNetwork()
    network.online = false

    viewModel.stopWatchingNetwork()
    network.online = true

    assertFalse(network.isWatched)
    assertFalse(viewModel.uiState.value.isOnline)
  }

  @Test
  fun whenWatchingStartsAgain_isOnlineIsTheCurrentValue() {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)
    viewModel.startWatchingNetwork()
    viewModel.stopWatchingNetwork()
    network.online = false

    viewModel.startWatchingNetwork()

    assertFalse(viewModel.uiState.value.isOnline)
    assertTrue(network.isWatched)
  }

  @Test
  fun startingTwice_watchesOnlyOnce() {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    viewModel.startWatchingNetwork()
    viewModel.startWatchingNetwork()
    viewModel.stopWatchingNetwork()

    assertFalse(network.isWatched)
  }

  @Test
  fun connectivityChanges_doNotChangeTheStartDestination() {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)
    viewModel.startWatchingNetwork()

    network.online = false

    assertEquals(StartDestination.SIGNIN, viewModel.uiState.value.destination)
  }

  // ===================== Theme =====================

  /** [SettingsRepository] whose theme is not read until the test calls [read]. */
  private class SlowSettingsRepository : SettingsRepository {
    private val savedTheme = MutableSharedFlow<ThemeMode>()

    override val themeMode: Flow<ThemeMode> = savedTheme

    override suspend fun setThemeMode(mode: ThemeMode): Result<Unit> = Result.success(Unit)

    /** Finishes reading the saved theme, which is [mode]. */
    suspend fun read(mode: ThemeMode) = savedTheme.emit(mode)
  }

  @Test
  fun whileTheThemeIsRead_startDestinationIsLoading_evenWhenTheUserIsKnown() {
    // Signed out: the start screen is known at once, the theme is not
    settingsRepository = SlowSettingsRepository()

    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(StartDestination.LOADING, viewModel.uiState.value.destination)
  }

  @Test
  fun onceTheThemeIsRead_startDestinationAndThemeAreShownTogether() = runTest {
    val slowRepository = SlowSettingsRepository()
    settingsRepository = slowRepository
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    slowRepository.read(ThemeMode.DARK)

    assertEquals(StartDestination.SIGNIN, viewModel.uiState.value.destination)
    assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
  }

  @Test
  fun withNothingSaved_themeModeIsSystem() {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)
  }

  @Test
  fun aSavedTheme_isReadAtStart() {
    settingsRepository = FakeSettingsRepository(initialThemeMode = ThemeMode.LIGHT)

    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
  }

  @Test
  fun whenTheThemeIsChanged_themeModeFollowsIt_andTheStartDestinationStays() = runTest {
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    settingsRepository.setThemeMode(ThemeMode.DARK)
    assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)

    settingsRepository.setThemeMode(ThemeMode.LIGHT)
    assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
    assertEquals(StartDestination.SIGNIN, viewModel.uiState.value.destination)
  }

  @Test
  fun whenTheUserSignsIn_theThemeIsKept() = runTest {
    settingsRepository = FakeSettingsRepository(initialThemeMode = ThemeMode.DARK)
    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    authRepository.signInWithGoogle("fake_token")

    assertEquals(StartDestination.PERSONAL_INFO, viewModel.uiState.value.destination)
    assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
  }

  @Test
  fun whenTheThemeCannotBeRead_theAppStartsWithTheSystemTheme() {
    settingsRepository =
        object : SettingsRepository {
          override val themeMode: Flow<ThemeMode> = flow { throw IllegalStateException("corrupt") }

          override suspend fun setThemeMode(mode: ThemeMode): Result<Unit> = Result.success(Unit)
        }

    val viewModel = MainViewModel(authRepository, userRepository, network, settingsRepository)

    assertEquals(StartDestination.SIGNIN, viewModel.uiState.value.destination)
    assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)
  }

  @Test
  fun pendingChanges_waitingOffline_sendingOnline_thenNothing() =
      runTest(testDispatcher) {
        authRepository.signInWithGoogle("fake_token")
        val pending = MutableStateFlow(2)
        val viewModel =
            MainViewModel(
                authRepository,
                userRepository,
                network,
                settingsRepository,
                FakeSyncStatusRepository(pending),
            )
        network.online = false
        viewModel.startWatchingNetwork()
        assertEquals(SyncBanner.Waiting(2), viewModel.uiState.value.syncBanner)

        network.online = true
        assertEquals(SyncBanner.Sending(2), viewModel.uiState.value.syncBanner)

        pending.value = 1
        assertEquals(SyncBanner.Sending(1), viewModel.uiState.value.syncBanner)

        pending.value = 0
        assertNull(viewModel.uiState.value.syncBanner)
        viewModel.stopWatchingNetwork()
      }

  @Test
  fun aSaveMadeOnline_showsNoBanner() =
      runTest(testDispatcher) {
        authRepository.signInWithGoogle("fake_token")
        val pending = MutableStateFlow(0)
        val viewModel =
            MainViewModel(
                authRepository,
                userRepository,
                network,
                settingsRepository,
                FakeSyncStatusRepository(pending),
            )
        viewModel.startWatchingNetwork()

        // Pending for a moment, until the server answers: no banner flashing over the screen
        pending.value = 1
        assertNull(viewModel.uiState.value.syncBanner)

        pending.value = 0
        assertNull(viewModel.uiState.value.syncBanner)
        viewModel.stopWatchingNetwork()
      }

  @Test
  fun aSecondRefusal_restartsTheTime_itShows() =
      runTest(testDispatcher) {
        val rejections = MutableSharedFlow<WriteRejection>()
        val viewModel =
            MainViewModel(
                authRepository,
                userRepository,
                network,
                settingsRepository,
                FakeSyncStatusRepository(rejections = rejections),
            )
        rejections.emit(
            WriteRejection(WriteRejectionReason.PERMISSION_DENIED, "pets/p1", WriteKind.PET)
        )
        advanceTimeBy(MainViewModel.REFUSAL_MILLIS - 1_000)
        rejections.emit(
            WriteRejection(
                WriteRejectionReason.PERMISSION_DENIED,
                "users/u1/blocks/b1",
                WriteKind.BLOCK,
            )
        )

        // Past the first refusal's time, the second one still shows
        advanceTimeBy(2_000)
        assertEquals(SyncBanner.Refused(WriteKind.BLOCK), viewModel.uiState.value.syncBanner)

        advanceTimeBy(MainViewModel.REFUSAL_MILLIS)
        assertNull(viewModel.uiState.value.syncBanner)
      }

  @Test
  fun aRefusedWrite_shows_thenHidesAfterRefusalMillis() =
      runTest(testDispatcher) {
        val rejections = MutableSharedFlow<WriteRejection>()
        val viewModel =
            MainViewModel(
                authRepository,
                userRepository,
                network,
                settingsRepository,
                FakeSyncStatusRepository(rejections = rejections),
            )
        rejections.emit(
            WriteRejection(
                WriteRejectionReason.PERMISSION_DENIED,
                "sightings/s1",
                WriteKind.SIGHTING,
            )
        )
        assertEquals(SyncBanner.Refused(WriteKind.SIGHTING), viewModel.uiState.value.syncBanner)

        advanceTimeBy(MainViewModel.REFUSAL_MILLIS + 1)
        assertNull(viewModel.uiState.value.syncBanner)
      }
}
