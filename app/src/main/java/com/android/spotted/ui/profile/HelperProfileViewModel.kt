// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.moderation.BlockRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.data.thanks.ThanksRepositoryFirestore
import com.android.spotted.data.trust.TrustRepositoryFirestore
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.thanks.ThanksRepository
import com.android.spotted.model.trust.TrustRepository
import com.android.spotted.model.user.UserRepository
import com.android.spotted.ui.components.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Helper profile: the signed-in user's name, area, trust level and how many times owners thanked
 * them. Signing out and deleting the account live in Settings.
 *
 * @property userRepository reads the user's profile.
 * @property authRepository gives the signed-in user.
 * @property trustRepository reads the user's trust level; without it, no level is shown.
 * @property blockRepository the user's block list, and unblocking; without it, the list is empty.
 * @property thanksRepository counts the thanks the user received; without it, no count is shown.
 * @property sightingRepository counts the user's sightings; without it, no count is shown.
 */
class HelperProfileViewModel(
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val photoRepository: PhotoRepository? = null,
    private val trustRepository: TrustRepository? = null,
    private val blockRepository: BlockRepository? = null,
    private val thanksRepository: ThanksRepository? = null,
    private val sightingRepository: SightingRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(HelperProfileUiState())
  val uiState: StateFlow<HelperProfileUiState> = _uiState.asStateFlow()

  /** Id of the latest trust read; an older read finishing after it is ignored. */
  private var trustRequestId = 0L

  /** Follows the block list of the signed-in user; replaced when [load] runs again. */
  private var blockedJob: Job? = null
  /** Id of the latest thanks count read; an older read finishing after it is ignored. */
  private var thanksRequestId = 0L

  /** The live count of the user's sightings; restarted by each [load]. */
  private var sightingsJob: Job? = null

  /**
   * Loads the signed-in user's profile. The screen calls it each time it is shown, so changes made
   * in the profile form appear when coming back.
   */
  fun load() {
    val user = authRepository.currentUser.value ?: return
    _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    viewModelScope.launch {
      userRepository
          .getUser(user.uid)
          .fold(
              onSuccess = { profile ->
                _uiState.update {
                  it.copy(
                      name = profile.name,
                      username = profile.username,
                      homeArea = profile.homeArea,
                      photoUrl = photoRepository?.profilePhotoUrl(user.uid),
                      isLoading = false,
                  )
                }
              },
              onFailure = {
                _uiState.update { it.copy(isLoading = false, errorMessage = LOAD_FAILED) }
              },
          )
    }
    loadTrustLevel(user.uid)
    loadThanksCount(user.uid)
    observeSightingsCount(user.uid)
    observeBlocked(user.uid)
  }

  /** Keeps [HelperProfileUiState.blockedUserIds] up to date, e.g. after a block elsewhere. */
  private fun observeBlocked(uid: String) {
    val repository = blockRepository ?: return
    blockedJob?.cancel()
    blockedJob = viewModelScope.launch {
      repository.observeBlocked(uid).collect { result ->
        result.fold(
            onSuccess = { blocked ->
              _uiState.update {
                it.copy(blockedUserIds = blocked.sorted(), blockedErrorMessage = null)
              }
            },
            onFailure = { _uiState.update { it.copy(blockedErrorMessage = BLOCKED_LOAD_FAILED) } },
        )
      }
    }
  }

  /** Unblocks [blockedUserId]: their alerts and sightings show again. */
  fun unblock(blockedUserId: String) {
    val repository = blockRepository ?: return
    val uid = authRepository.currentUser.value?.uid ?: return
    _uiState.update { it.copy(blockedErrorMessage = null) }
    viewModelScope.launch {
      repository.unblock(uid, blockedUserId).onFailure {
        _uiState.update { it.copy(blockedErrorMessage = UNBLOCK_FAILED) }
      }
    }
  }

  /**
   * Reads the trust level apart from the profile, so a failed read never hides the profile. The
   * level is extra information: if the read fails, none is shown and no error either.
   *
   * Only the latest read updates the state: an older one finishing last (e.g. after another user
   * signed in) is ignored.
   */
  private fun loadTrustLevel(uid: String) {
    val repository = trustRepository ?: return
    val requestId = ++trustRequestId
    viewModelScope.launch {
      val trust = repository.getTrust(uid).getOrNull()
      if (requestId == trustRequestId) {
        _uiState.update { it.copy(trust = trust) }
      }
    }
  }

  /**
   * Reads how many times the user was thanked, apart from the profile and like the trust level: if
   * the read fails, no count is shown and no error either. Only the latest read updates the state.
   */
  private fun loadThanksCount(uid: String) {
    val repository = thanksRepository ?: return
    val requestId = ++thanksRequestId
    viewModelScope.launch {
      val count = repository.getThanksCount(uid).getOrNull()
      if (requestId == thanksRequestId) {
        _uiState.update { it.copy(thanksCount = count) }
      }
    }
  }

  /**
   * Follows how many sightings the user reported, live. If reading them fails, the count stays
   * null, so the card shows no number rather than a wrong "0".
   */
  private fun observeSightingsCount(uid: String) {
    val repository = sightingRepository ?: return
    sightingsJob?.cancel()
    sightingsJob = viewModelScope.launch {
      repository.observeSightingsByReporter(uid).collect { result ->
        _uiState.update { it.copy(sightingsCount = result.getOrNull()?.size) }
      }
    }
  }

  companion object {
    val LOAD_FAILED = UiText(R.string.helper_profile_load_failed)
    val BLOCKED_LOAD_FAILED = UiText(R.string.helper_profile_blocked_load_failed)
    val UNBLOCK_FAILED = UiText(R.string.helper_profile_unblock_failed)
    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val photoRepository =
            PhotoRepositoryFirestore(
                this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
            )
        HelperProfileViewModel(
            userRepository = UserRepositoryFirestore(),
            authRepository = AuthRepositoryProvider.authRepository,
            photoRepository = photoRepository,
            trustRepository = TrustRepositoryFirestore(),
            blockRepository = BlockRepositoryFirestore(),
            thanksRepository = ThanksRepositoryFirestore(),
            sightingRepository = SightingRepositoryFirestore(),
        )
      }
    }
  }
}
