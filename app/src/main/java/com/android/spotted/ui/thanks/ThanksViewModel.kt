// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.thanks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.network.NetworkMonitorAndroid
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.data.thanks.ThanksRepositoryFirestore
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.network.observeOnline
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.thanks.AlreadyThankedException
import com.android.spotted.model.thanks.Thanks
import com.android.spotted.model.thanks.ThanksRepository
import com.android.spotted.model.thanks.helpSightingsOf
import com.android.spotted.ui.components.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Lets the owner of the closed alert [alertId] pick which helpers to thank (#467).
 *
 * Helpers are the reporters of the alert's confirmed sightings, each listed once, never the owner.
 * Those already thanked for this alert are shown as thanked. Submitting thanks each picked helper;
 * if some fail, they stay picked so that submitting again retries only them.
 */
class ThanksViewModel(
    private val alertId: String,
    private val alertRepository: AlertRepository,
    private val sightingRepository: SightingRepository,
    private val thanksRepository: ThanksRepository,
    private val authRepository: AuthRepository,
    private val now: () -> Long = System::currentTimeMillis,
    /** Offline, sending is disabled with a reason; without one, the phone is taken as online. */
    private val networkMonitor: NetworkMonitor? = null,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(ThanksUiState(isOffline = networkMonitor?.isOnline() == false))
  val uiState: StateFlow<ThanksUiState> = _uiState.asStateFlow()

  /** The loaded alert; set only once it is known to be the user's own closed alert. */
  private var alert: Alert? = null

  init {
    load()
    networkMonitor.observeOnline(viewModelScope) { online ->
      _uiState.update { it.copy(isOffline = !online) }
    }
  }

  /** Loads the helpers again after a load error. Ignored while loading or once loaded. */
  fun retry() {
    if (_uiState.value.isLoading || alert != null) return
    _uiState.update { it.copy(isLoading = true, loadErrorMessage = null) }
    load()
  }

  private fun load() {
    viewModelScope.launch {
      val loaded =
          alertRepository.getAlertById(alertId).getOrElse {
            showLoadError(LOAD_FAILED)
            return@launch
          }
              ?: run {
                showLoadError(ALERT_NOT_FOUND)
                return@launch
              }
      val uid = authRepository.currentUser.value?.uid
      val refusal =
          when {
            uid == null -> NOT_SIGNED_IN
            uid != loaded.ownerId -> NOT_OWNER
            loaded.status != AlertStatus.CLOSED -> NOT_CLOSED
            else -> null
          }
      if (refusal != null) {
        showLoadError(refusal)
        return@launch
      }
      val sightings =
          sightingRepository.getSightingsForAlert(alertId).getOrElse {
            showLoadError(LOAD_FAILED)
            return@launch
          }
      // Only to show who was thanked before: if it can't be read, a second thanks is refused by the
      // repository and counted as done on submit
      val alreadyThanked =
          thanksRepository.getThanksForAlert(alertId).getOrNull().orEmpty().map { it.helperId }
      alert = loaded
      _uiState.update {
        it.copy(
            helpers = helpersOf(sightings, loaded.ownerId, alreadyThanked.toSet()),
            isLoading = false,
        )
      }
    }
  }

  /** Picks [helperId] if not picked, else unpicks them. Ignored once they are thanked. */
  fun toggle(helperId: String) {
    if (_uiState.value.isSubmitting) return
    _uiState.update { state ->
      state.copy(
          helpers =
              state.helpers.map {
                if (it.helperId == helperId && !it.thanked) it.copy(selected = !it.selected) else it
              }
      )
    }
  }

  /** Thanks every picked helper not thanked yet. */
  fun submit() {
    val alert = alert ?: return
    if (!_uiState.value.canSubmit) return
    val toThank = _uiState.value.helpers.filter { it.selected && !it.thanked }
    _uiState.update { it.copy(isSubmitting = true, submitErrorMessage = null) }
    viewModelScope.launch {
      val thankedIds = mutableSetOf<String>()
      for (helper in toThank) {
        val result =
            thanksRepository.thank(
                Thanks(
                    alertId = alert.id,
                    ownerId = alert.ownerId,
                    helperId = helper.helperId,
                    sightingId = helper.sightingId,
                    petName = alert.petName,
                    thankedAtMillis = now(),
                )
            )
        // Thanked earlier (another device, or a read that failed at load): the thanks exists
        if (result.isSuccess || result.exceptionOrNull() is AlreadyThankedException) {
          thankedIds += helper.helperId
        }
      }
      val allThanked = thankedIds.size == toThank.size
      _uiState.update { state ->
        state.copy(
            helpers =
                state.helpers.map {
                  if (it.helperId in thankedIds) it.copy(thanked = true) else it
                },
            isSubmitting = false,
            submitErrorMessage = if (allThanked) null else SUBMIT_FAILED,
            done = allThanked,
        )
      }
    }
  }

  private fun showLoadError(message: UiText) {
    _uiState.update { it.copy(isLoading = false, loadErrorMessage = message) }
  }

  companion object {
    val LOAD_FAILED = UiText(R.string.thanks_load_failed)
    val ALERT_NOT_FOUND = UiText(R.string.thanks_alert_not_found)
    val NOT_SIGNED_IN = UiText(R.string.thanks_not_signed_in)
    val NOT_OWNER = UiText(R.string.thanks_not_owner)
    val NOT_CLOSED = UiText(R.string.thanks_not_closed)
    val SUBMIT_FAILED = UiText(R.string.thanks_submit_failed)

    /**
     * One [ThankableHelper] per reporter of a confirmed sighting other than [ownerId], latest
     * sighting first (ties broken by helper id). Each carries their latest confirmed sighting.
     */
    internal fun helpersOf(
        sightings: List<Sighting>,
        ownerId: String,
        alreadyThanked: Set<String>,
    ): List<ThankableHelper> =
        helpSightingsOf(sightings, ownerId)
            .groupBy { it.reporterId }
            .map { (helperId, confirmed) ->
              val latest =
                  confirmed.maxWith(compareBy<Sighting> { it.seenAtMillis }.thenBy { it.id })
              ThankableHelper(
                  helperId = helperId,
                  sightingId = latest.id,
                  photoUrl = latest.photoUrl,
                  seenAtMillis = latest.seenAtMillis,
                  confirmedSightings = confirmed.size,
                  thanked = helperId in alreadyThanked,
              )
            }
            .sortedWith(
                compareByDescending<ThankableHelper> { it.seenAtMillis }.thenBy { it.helperId }
            )

    val Factory: (String) -> ViewModelProvider.Factory = { alertId ->
      viewModelFactory {
        initializer {
          ThanksViewModel(
              alertId = alertId,
              alertRepository = AlertRepositoryFirestore(),
              sightingRepository = SightingRepositoryFirestore(),
              thanksRepository = ThanksRepositoryFirestore(),
              authRepository = AuthRepositoryProvider.authRepository,
              networkMonitor =
                  NetworkMonitorAndroid(
                      requireNotNull(
                          this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                      )
                  ),
          )
        }
      }
    }
  }
}
