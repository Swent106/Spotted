// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.notification.NotificationPreferencesRepositoryFirestore
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.ui.components.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel of the Notifications section of Settings: the three types of notification and the quiet
 * hours of the signed-in user.
 *
 * The repository is the only source of the preferences shown: a change is saved right away, and a
 * switch only moves once its save comes back through
 * [NotificationPreferencesRepository.observePreferences].
 *
 * @property authRepository gives the signed-in user, whose preferences are shown.
 * @property preferencesRepository reads and saves the preferences.
 */
class NotificationPreferencesViewModel(
    private val authRepository: AuthRepository,
    private val preferencesRepository: NotificationPreferencesRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(NotificationPreferencesUiState())
  val uiState: StateFlow<NotificationPreferencesUiState> = _uiState.asStateFlow()

  /** A change being saved: whose it is, the preferences it saves, and which save it is. */
  private data class PendingChange(
      val uid: String,
      val preferences: NotificationPreferences,
      val saveId: Long,
  )

  /**
   * The last change still being saved, or null when none is. Quick changes of the same user build
   * on it, not on the state, so a second tap doesn't undo a first one not saved yet. Only the save
   * that made it clears it, so an older save ending, even failed, never drops a newer change.
   */
  private var pending: PendingChange? = null

  /** The id of the last save asked for; each save gets the next one. */
  private var lastSaveId = 0L

  init {
    observeSignedInUser()
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  private fun observeSignedInUser() {
    viewModelScope.launch {
      authRepository.currentUser
          .map { it?.uid }
          .distinctUntilChanged()
          .onEach {
            // Another user (or none): forget the previous one's changes, and load again, so
            // nothing can be changed from the previous user's preferences
            pending = null
            _uiState.value = NotificationPreferencesUiState()
          }
          .flatMapLatest { uid ->
            // Signed out: nothing to show or save
            if (uid == null) flowOf(Result.failure(IllegalStateException("Signed out")))
            else preferencesRepository.observePreferences(uid)
          }
          .collect { result ->
            _uiState.update { state ->
              result.fold(
                  onSuccess = {
                    state.copy(preferences = it, isLoading = false, loadErrorMessage = null)
                  },
                  onFailure = { state.copy(isLoading = false, loadErrorMessage = LOAD_FAILED) },
              )
            }
          }
    }
  }

  /** Turns the notifications for a pet lost near the user's home on or off. */
  fun onLostPetNearHomeChanged(enabled: Boolean) = save { it.copy(lostPetNearHome = enabled) }

  /** Turns the notifications for a new sighting on one of the user's alerts on or off. */
  fun onNewSightingOnMyAlertChanged(enabled: Boolean) = save {
    it.copy(newSightingOnMyAlert = enabled)
  }

  /** Turns the notifications for a thanks received on or off. */
  fun onThanksReceivedChanged(enabled: Boolean) = save { it.copy(thanksReceived = enabled) }

  /**
   * Turns the quiet hours on, with [DEFAULT_QUIET_HOURS] (22:00 to 07:00), or off. Off saves no
   * quiet hours, so turning them on again starts from the default times.
   */
  fun onQuietHoursEnabledChanged(enabled: Boolean) {
    _uiState.update { it.copy(quietHoursErrorMessage = null) }
    save { it.copy(quietHours = if (enabled) it.quietHours ?: DEFAULT_QUIET_HOURS else null) }
  }

  /** Sets when the quiet hours start, in minutes since midnight. Ignored when they are off. */
  fun onQuietHoursStartChanged(startMinute: Int) = changeQuietHours { it.copy(start = startMinute) }

  /** Sets when the quiet hours end, in minutes since midnight. Ignored when they are off. */
  fun onQuietHoursEndChanged(endMinute: Int) = changeQuietHours { it.copy(end = endMinute) }

  private data class Bounds(val start: Int, val end: Int)

  /**
   * Saves the quiet hours with one bound changed by [change]. The same start and end are refused
   * with [QUIET_HOURS_SAME_TIME], and nothing is saved.
   */
  private fun changeQuietHours(change: (Bounds) -> Bounds) {
    val uid = authRepository.currentUser.value?.uid ?: return
    val current = latestPreferences(uid).quietHours ?: return
    val bounds = change(Bounds(current.startMinute, current.endMinute))
    val quietHours = QuietHours.of(bounds.start, bounds.end)
    if (quietHours == null) {
      _uiState.update { it.copy(quietHoursErrorMessage = QUIET_HOURS_SAME_TIME) }
      return
    }
    _uiState.update { it.copy(quietHoursErrorMessage = null) }
    save { it.copy(quietHours = quietHours) }
  }

  /**
   * The preferences of [uid] with every change asked for: the pending change if it is theirs,
   * otherwise what is saved.
   */
  private fun latestPreferences(uid: String): NotificationPreferences =
      pending?.takeIf { it.uid == uid }?.preferences ?: _uiState.value.preferences

  /**
   * Saves the preferences changed by [change]. Ignored while they can't be edited (loading, load
   * error or signed out). The last save asked for decides the error: [SAVE_FAILED] if it failed,
   * none if it worked, since it includes every earlier change. A save of a user who has since
   * signed out shows nothing.
   */
  private fun save(change: (NotificationPreferences) -> NotificationPreferences) {
    val uid = authRepository.currentUser.value?.uid
    if (!_uiState.value.canEdit || uid == null) return
    val updated = change(latestPreferences(uid))
    // What the repository last reported as saved: the save sends every change asked for since,
    // failed ones included, and nothing else, so another phone's change is kept (#689)
    val saved = _uiState.value.preferences
    val saveId = ++lastSaveId
    pending = PendingChange(uid, updated, saveId)
    viewModelScope.launch {
      val result = preferencesRepository.savePreferences(uid, updated, before = saved)
      // Only the last change ends the series: an older save ending, even failed, keeps it
      if (pending?.saveId == saveId) pending = null
      val stillTheirs = authRepository.currentUser.value?.uid == uid
      if (saveId == lastSaveId && stillTheirs) {
        _uiState.update { it.copy(saveErrorMessage = if (result.isSuccess) null else SAVE_FAILED) }
      }
    }
  }

  companion object {
    val LOAD_FAILED = UiText(R.string.notification_preferences_load_failed)
    val SAVE_FAILED = UiText(R.string.notification_preferences_save_failed)
    val QUIET_HOURS_SAME_TIME = UiText(R.string.notification_preferences_quiet_hours_same_time)
    /** The quiet hours set when they are turned on for the first time: 22:00 to 07:00. */
    val DEFAULT_QUIET_HOURS = QuietHours(startMinute = 22 * 60, endMinute = 7 * 60)

    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        NotificationPreferencesViewModel(
            authRepository = AuthRepositoryProvider.authRepository,
            preferencesRepository = NotificationPreferencesRepositoryFirestore(),
        )
      }
    }
  }
}
