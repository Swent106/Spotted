// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.network.NetworkMonitorAndroid
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.data.settings.SettingsRepositoryDataStore
import com.android.spotted.data.settings.settingsDataStore
import com.android.spotted.data.sighting.PendingSightingRepositoryProvider
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.auth.User
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.settings.SettingsRepository
import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.model.sighting.PendingSightingRepository
import com.android.spotted.model.user.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * App-wide ViewModel: the start screen, the connection, the changes waiting for the server, and the
 * theme.
 *
 * @property settingsRepository gives the theme picked in Settings, and every later change to it.
 * @property petRepository tells which of the user's pets have changes waiting for the server; null
 *   counts none.
 * @property pendingSightingRepository the sightings queued on the phone; null counts none.
 */
class MainViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val networkMonitor: NetworkMonitor,
    private val settingsRepository: SettingsRepository,
    private val petRepository: PetRepository? = null,
    private val pendingSightingRepository: PendingSightingRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  /** Collects [NetworkMonitor.onlineChanges] while the app is in the foreground; null otherwise. */
  private var networkJob: Job? = null

  /**
   * Counts the changes waiting for the server while the app is in the foreground; null otherwise.
   */
  private var pendingJob: Job? = null

  /** Hides "Everything is synced" after [SYNCED_SHOWN_MILLIS]; null when it isn't shown. */
  private var syncedJob: Job? = null

  /** The user whose changes are counted, so another user's never mix with theirs. */
  private var countedUid: String? = null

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

  /**
   * Starts watching the connection and counting the changes waiting for the server. Called when the
   * app comes to the foreground.
   */
  fun startWatchingNetwork() {
    if (networkJob != null) return
    networkJob = viewModelScope.launch {
      networkMonitor.onlineChanges.collect { online -> updateSync { it.copy(isOnline = online) } }
    }
    pendingJob = viewModelScope.launch {
      authRepository.currentUser
          .map { it?.uid }
          .distinctUntilChanged()
          .flatMapLatest { uid ->
            if (uid == null) flowOf(null to 0) else pendingChangesOf(uid).map { uid to it }
          }
          .collect { (uid, count) -> onPendingChanges(uid, count) }
    }
  }

  /**
   * Stops watching the connection and the changes, so neither the platform nor Firestore is
   * listened to in the background. The last known values are kept until watching starts again.
   */
  fun stopWatchingNetwork() {
    networkJob?.cancel()
    networkJob = null
    pendingJob?.cancel()
    pendingJob = null
  }

  /**
   * How many of [uid]'s changes wait for the server: the sum of one count per kind of change. A
   * count that can't be read counts 0 until it can, then keeps its last value: it never hides the
   * others.
   */
  @OptIn(ExperimentalCoroutinesApi::class)
  private fun pendingChangesOf(uid: String): Flow<Int> {
    val counts: List<Flow<Int>> =
        listOfNotNull(
                petRepository?.observePetsByOwner(uid)?.mapNotNull { pets ->
                  pets.getOrNull()?.count { it.syncPending }
                },
                // The queue is the phone's, so it may hold sightings of a user who signed out
                pendingSightingRepository?.observeQueue()?.mapNotNull { queue ->
                  queue.getOrNull()?.count { it.sighting.reporterId == uid }
                },
            )
            .map { count -> count.onStart { emit(0) } }
    return if (counts.isEmpty()) flowOf(0) else combine(counts) { it.sum() }.distinctUntilChanged()
  }

  private fun onPendingChanges(uid: String?, count: Int) {
    if (uid != countedUid) {
      // Another user (or none): nothing of the previous one is shown as theirs
      countedUid = uid
      syncedJob?.cancel()
      _uiState.update { it.copy(pendingChanges = 0, hasOfflineChanges = false, justSynced = false) }
    }
    updateSync { it.copy(pendingChanges = count) }
  }

  /**
   * Applies [change], then works out what the banner tells about the changes:
   * - changes waiting while offline are "made offline", until they have all reached the server;
   * - when the last of them does, online, "Everything is synced" shows for [SYNCED_SHOWN_MILLIS];
   * - going offline hides it at once.
   *
   * Changes saved online reach the server in a moment, so they never count as made offline.
   */
  private fun updateSync(change: (MainUiState) -> MainUiState) {
    val old = _uiState.value
    val new = change(old)
    val allSent = new.isOnline && new.hasOfflineChanges && new.pendingChanges == 0
    val synced =
        when {
          allSent -> new.copy(hasOfflineChanges = false, justSynced = true)
          !new.isOnline ->
              new.copy(
                  // Nothing left (e.g. a queued sighting deleted): nothing will be "sent"
                  hasOfflineChanges = new.pendingChanges > 0,
                  justSynced = false,
              )
          else -> new
        }
    _uiState.value = synced
    if (allSent) {
      syncedJob?.cancel()
      syncedJob = viewModelScope.launch {
        delay(SYNCED_SHOWN_MILLIS)
        _uiState.update { it.copy(justSynced = false) }
      }
    } else if (!synced.justSynced) {
      syncedJob?.cancel()
      syncedJob = null
    }
  }

  companion object {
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
                petRepository =
                    PetRepositoryFirestore(photoRepository = PhotoRepositoryFirestore(application)),
                pendingSightingRepository = PendingSightingRepositoryProvider.get(application),
            )
                as T
          }
        }

    /** How long "Everything is synced" stays. */
    const val SYNCED_SHOWN_MILLIS = 3_000L
  }
}
