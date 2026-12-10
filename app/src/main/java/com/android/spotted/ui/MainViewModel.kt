// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.android.spotted.data.network.NetworkMonitorAndroid
import com.android.spotted.data.settings.SettingsRepositoryDataStore
import com.android.spotted.data.settings.settingsDataStore
import com.android.spotted.data.sighting.PendingSightingRepositoryProvider
import com.android.spotted.data.sync.SyncStatusRepositoryFirestore
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.auth.User
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.settings.SettingsRepository
import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.model.sync.FakeSyncStatusRepository
import com.android.spotted.model.sync.SyncStatusRepository
import com.android.spotted.model.user.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * App-wide ViewModel: the start screen, the connection and the theme.
 *
 * @property settingsRepository gives the theme picked in Settings, and every later change to it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val networkMonitor: NetworkMonitor,
    private val settingsRepository: SettingsRepository,
    private val syncStatus: SyncStatusRepository = FakeSyncStatusRepository(),
) : ViewModel() {

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  /** Collects [NetworkMonitor.onlineChanges] while the app is in the foreground; null otherwise. */
  private var networkJob: Job? = null

  /** Hides a refusal after a few seconds. */
  private var rejectionJob: Job? = null

  init {
    // combine waits for both first values: the destination stays LOADING until the theme is read
    // too, so the splash screen hides any flash of the wrong theme. A theme that can't be read
    // falls back to SYSTEM, so it never stops the app from starting (catch lets cancellation
    // through)
    val themeMode = settingsRepository.themeMode.catch { emit(ThemeMode.SYSTEM) }
    viewModelScope.launch {
      combine(authRepository.currentUser.map(::startDestinationOf), themeMode) {
              destination,
              themeMode ->
            destination to themeMode
          }
          .collect { (destination, themeMode) ->
            _uiState.update { it.copy(destination = destination, themeMode = themeMode) }
          }
    }
    viewModelScope.launch {
      authRepository.currentUser
          .flatMapLatest { user -> user?.let { syncStatus.pendingChanges(it.uid) } ?: flowOf(0) }
          .catch { emit(0) }
          .collect { count ->
            _uiState.update {
              it.copy(pendingChanges = count, catchingUp = it.catchingUp && count > 0)
            }
          }
    }
    viewModelScope.launch {
      syncStatus.rejections.collect { rejection ->
        _uiState.update { it.copy(rejection = rejection) }
        rejectionJob?.cancel()
        rejectionJob = launch {
          delay(REFUSAL_MILLIS)
          _uiState.update { it.copy(rejection = null) }
        }
      }
    }
  }

  /** Sign in when signed out, Home when the profile exists, Personal info otherwise. */
  private suspend fun startDestinationOf(user: User?): StartDestination {
    if (user == null) return StartDestination.SIGNIN
    val profileResult = userRepository.getUser(user.uid)
    return if (profileResult.isSuccess && profileResult.getOrNull() != null) {
      StartDestination.HOME
    } else {
      StartDestination.PERSONAL_INFO
    }
  }

  /** Starts watching the connection. Called when the app comes to the foreground. */
  fun startWatchingNetwork() {
    if (networkJob != null) return
    networkJob = viewModelScope.launch {
      networkMonitor.onlineChanges.collect { online ->
        _uiState.update {
          // Back online with changes waiting: say they are being sent, until none is left
          val reconnected = online && !it.isOnline && it.pendingChanges > 0
          it.copy(isOnline = online, catchingUp = online && (it.catchingUp || reconnected))
        }
      }
    }
  }

  /**
   * Stops watching the connection, so the platform is not listened to in the background. The last
   * known value is kept until watching starts again.
   */
  fun stopWatchingNetwork() {
    networkJob?.cancel()
    networkJob = null
  }

  companion object {
    /** How long a refusal stays in the banner. */
    const val REFUSAL_MILLIS = 6_000L

    val Factory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
          @Suppress("UNCHECKED_CAST")
          override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            val application = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
            return MainViewModel(
                authRepository = AuthRepositoryProvider.authRepository,
                userRepository = UserRepositoryFirestore(),
                networkMonitor = NetworkMonitorAndroid(application),
                // The app's single DataStore, shared with SettingsViewModel
                settingsRepository = SettingsRepositoryDataStore(application.settingsDataStore),
                syncStatus =
                    SyncStatusRepositoryFirestore(
                        PendingSightingRepositoryProvider.get(application)
                    ),
            )
                as T
          }
        }
  }
}
