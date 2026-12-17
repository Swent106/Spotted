// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.blocked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.moderation.BlockRepositoryFirestore
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.moderation.BlockedUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "Blocked users": the signed-in user's block list, live, and unblocking after a confirmation.
 *
 * @property blockRepository reads the block list and unblocks.
 * @property authRepository gives the signed-in user; signed out, the list stays empty.
 */
class BlockedUsersViewModel(
    private val blockRepository: BlockRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(BlockedUsersUiState())
  val uiState: StateFlow<BlockedUsersUiState> = _uiState.asStateFlow()

  init {
    observeBlockedUsers()
  }

  /** Follows the block list, so a block or unblock made elsewhere shows at once. */
  private fun observeBlockedUsers() {
    val uid = authRepository.currentUser.value?.uid
    if (uid == null) {
      _uiState.update { it.copy(isLoading = false) }
      return
    }
    viewModelScope.launch {
      blockRepository.observeBlockedUsers(uid).collect { result ->
        result.fold(
            onSuccess = { users ->
              _uiState.update {
                it.copy(
                    users = users.sortedBy { user -> user.uid },
                    isLoading = false,
                    loadErrorMessage = null,
                )
              }
            },
            onFailure = {
              _uiState.update { it.copy(isLoading = false, loadErrorMessage = LOAD_FAILED) }
            },
        )
      }
    }
  }

  /** Asks to confirm unblocking [user]; ignored if they are not in the list. */
  fun requestUnblock(user: BlockedUser) {
    if (user !in _uiState.value.users) return
    _uiState.update { it.copy(confirmingUnblock = user, unblockErrorMessage = null) }
  }

  /** Closes the confirmation without unblocking. */
  fun cancelUnblock() {
    _uiState.update { it.copy(confirmingUnblock = null) }
  }

  /**
   * Unblocks the user being confirmed: their alerts and sightings show again, and the list drops
   * them when the block list changes. If it fails, they stay and [UNBLOCK_FAILED] is shown.
   */
  fun confirmUnblock() {
    val user = _uiState.value.confirmingUnblock ?: return
    val uid = authRepository.currentUser.value?.uid ?: return
    _uiState.update { it.copy(confirmingUnblock = null, unblockErrorMessage = null) }
    viewModelScope.launch {
      blockRepository.unblock(uid, user.uid).onFailure {
        _uiState.update { it.copy(unblockErrorMessage = UNBLOCK_FAILED) }
      }
    }
  }

  companion object {
    val LOAD_FAILED = R.string.blocked_users_load_failed
    val UNBLOCK_FAILED = R.string.blocked_users_unblock_failed

    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        BlockedUsersViewModel(
            blockRepository = BlockRepositoryFirestore(),
            authRepository = AuthRepositoryProvider.authRepository,
        )
      }
    }
  }
}
