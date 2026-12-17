// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.moderation.BlockRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.data.settings.SettingsRepositoryDataStore
import com.android.spotted.data.settings.settingsDataStore
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.settings.SettingsRepository
import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.model.user.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel of the Settings screen: picking the theme, counting the blocked users, signing out and
 * deleting the account.
 *
 * Both clear the signed-in user, so MainViewModel sends the app back to Sign in; this ViewModel
 * does not navigate itself.
 *
 * @property authRepository gives the signed-in user, signs out and deletes the account.
 * @property userRepository deletes the user's profile with the account.
 * @property petRepository deletes the user's pets with the account.
 * @property alertRepository deletes the user's alerts with the account.
 * @property settingsRepository gives and saves the theme.
 * @property blockRepository counts the users the user blocked; without it, no count is shown.
 */
class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val petRepository: PetRepository,
    private val alertRepository: AlertRepository,
    private val settingsRepository: SettingsRepository,
    private val blockRepository: BlockRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(SettingsUiState())
  val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

  /**
   * The theme being saved, or null when no save is running. The state only shows a theme once it is
   * saved, so a quick second tap is compared with this one, not with the state.
   */
  private var requestedThemeMode: ThemeMode? = null

  /** The save started by the last tap; a new tap cancels it, so the last tap always wins. */
  private var saveThemeJob: Job? = null

  init {
    // The repository is the only source of the theme: a saved choice comes back through here
    viewModelScope.launch {
      settingsRepository.themeMode.collect { mode -> _uiState.update { it.copy(themeMode = mode) } }
    }
    observeBlockedCount()
  }

  /**
   * Keeps [SettingsUiState.blockedCount] up to date, e.g. after an unblock in the Blocked users
   * list. A failed read shows no number rather than a wrong "0".
   */
  private fun observeBlockedCount() {
    val repository = blockRepository ?: return
    val uid = authRepository.currentUser.value?.uid ?: return
    viewModelScope.launch {
      repository.observeBlocked(uid).collect { result ->
        _uiState.update { it.copy(blockedCount = result.getOrNull()?.size) }
      }
    }
  }

  /**
   * Saves [mode] as the app's theme; MainViewModel applies it as soon as it is saved. Quick taps
   * end with the last one saved: each tap cancels the save still running. Picking the theme already
   * saved or being saved saves nothing, but clears the error. A failed save keeps the previous
   * theme and shows [THEME_SAVE_FAILED]; the next successful save clears it.
   */
  fun onThemeSelected(mode: ThemeMode) {
    if (mode == (requestedThemeMode ?: _uiState.value.themeMode)) {
      _uiState.update { it.copy(themeErrorMessage = null) }
      return
    }
    requestedThemeMode = mode
    saveThemeJob?.cancel()
    saveThemeJob = viewModelScope.launch {
      val result = settingsRepository.setThemeMode(mode)
      // Done: the next tap is compared with the saved theme again
      requestedThemeMode = null
      _uiState.update {
        it.copy(themeErrorMessage = if (result.isSuccess) null else THEME_SAVE_FAILED)
      }
    }
  }

  /**
   * Signs out; the profile is kept for the next sign-in. Ignored while already leaving.
   *
   * @param clearCredentials forgets the chosen Google account; it runs after the buttons are
   *   disabled, so nothing else can start while it runs.
   */
  fun signOut(clearCredentials: suspend () -> Unit = {}) {
    if (_uiState.value.isLeaving) return
    _uiState.update { it.copy(isLeaving = true, errorMessage = null) }
    viewModelScope.launch {
      clearCredentials()
      authRepository.signOut().onFailure {
        _uiState.update { it.copy(isLeaving = false, errorMessage = SIGN_OUT_FAILED) }
      }
    }
  }

  /** Asks the user to confirm before [deleteAccount]; deletes nothing. */
  fun requestDeleteAccount() {
    if (_uiState.value.isLeaving) return
    _uiState.update { it.copy(isDeleteConfirmationVisible = true) }
  }

  /** Hides the confirmation; deletes nothing. */
  fun cancelDeleteAccount() {
    _uiState.update { it.copy(isDeleteConfirmationVisible = false) }
  }

  /**
   * Deletes the user's alerts, pets and profile, then their account, so the next sign-in starts
   * from a new, empty profile. If Firebase refuses to delete the account (signed in too long ago),
   * the profile is already gone, so the user is signed out instead: the next sign-in still asks for
   * a new profile. Ignored while already leaving.
   *
   * @param clearCredentials forgets the chosen Google account; it runs after the buttons are
   *   disabled, so Sign out can't be tapped meanwhile.
   */
  fun deleteAccount(clearCredentials: suspend () -> Unit = {}) {
    if (_uiState.value.isLeaving) return
    val user = authRepository.currentUser.value ?: return
    _uiState.update {
      it.copy(isLeaving = true, errorMessage = null, isDeleteConfirmationVisible = false)
    }
    viewModelScope.launch {
      clearCredentials()
      // Alerts and pets first: otherwise they would come back with the next profile of this
      // Google account. Alerts before pets, as an alert points to its pet
      val dataDeleted =
          alertRepository.deleteAlertsByOwner(user.uid).isSuccess &&
              deleteAllPetsOf(user.uid) &&
              userRepository.deleteUser(user.uid).isSuccess
      if (!dataDeleted) {
        _uiState.update { it.copy(isLeaving = false, errorMessage = DELETE_FAILED) }
        return@launch
      }
      authRepository.deleteAccount().onFailure {
        authRepository.signOut().onFailure {
          _uiState.update { it.copy(isLeaving = false, errorMessage = SIGN_OUT_FAILED) }
        }
      }
    }
  }

  /** Deletes every pet of [uid]; false if one of them couldn't be loaded or deleted. */
  private suspend fun deleteAllPetsOf(uid: String): Boolean {
    val pets =
        petRepository.getPetsByOwner(uid).getOrElse {
          return false
        }
    return pets.all { petRepository.deletePet(it.id).isSuccess }
  }

  companion object {
    const val SIGN_OUT_FAILED = "Couldn't sign you out. Please try again."
    const val DELETE_FAILED = "Couldn't delete your account. Please try again."
    const val THEME_SAVE_FAILED = "Couldn't save the theme. Please try again."

    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
        val photoRepository = PhotoRepositoryFirestore(application)
        SettingsViewModel(
            authRepository = AuthRepositoryProvider.authRepository,
            userRepository = UserRepositoryFirestore(),
            petRepository = PetRepositoryFirestore(photoRepository = photoRepository),
            alertRepository = AlertRepositoryFirestore(),
            // The app's single DataStore, shared with MainViewModel
            settingsRepository = SettingsRepositoryDataStore(application.settingsDataStore),
            blockRepository = BlockRepositoryFirestore(),
        )
      }
    }
  }
}
