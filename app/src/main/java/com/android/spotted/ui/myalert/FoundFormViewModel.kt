// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.model.alert.foundDistanceKm
import com.android.spotted.model.alert.lostDurationMillis
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FoundFormViewModel(
    private val alertId: String,
    private val alertRepository: AlertRepository,
    private val authRepository: AuthRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
  private val _uiState = MutableStateFlow(FoundFormUiState())
  val uiState: StateFlow<FoundFormUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      alertRepository
          .getAlertById(alertId)
          .fold(
              onSuccess = { alert ->
                val ownerId = authRepository.currentUser.value?.uid
                when {
                  alert == null ->
                      _uiState.update { it.copy(isLoading = false, errorMessage = ALERT_NOT_FOUND) }
                  ownerId != alert.ownerId ->
                      _uiState.update { it.copy(isLoading = false, errorMessage = NOT_OWNER) }
                  // The form comes after "Yes, Milo is home" closed the alert (#666)
                  alert.status != AlertStatus.CLOSED ->
                      _uiState.update {
                        it.copy(isLoading = false, isLocked = true, errorMessage = STILL_OPEN)
                      }
                  alert.found != FoundDetails() ->
                      _uiState.update {
                        it.copy(
                            alert = alert,
                            isLoading = false,
                            isLocked = true,
                            errorMessage = ALREADY_SAVED,
                        )
                      }
                  else -> {
                    val foundLocation = alert.lastKnownLocation
                    _uiState.update {
                      it.copy(
                          alert = alert,
                          foundLocation = foundLocation,
                          distanceKm = foundDistanceKm(alert.lostLocation, foundLocation),
                          durationMillis = durationUntilClosed(alert),
                          isLoading = false,
                      )
                    }
                  }
                }
              },
              onFailure = { failure ->
                _uiState.update {
                  it.copy(
                      isLoading = false,
                      errorMessage = failure.localizedMessage ?: LOAD_FAILED,
                  )
                }
              },
          )
    }
  }

  fun setLocation(location: Location) {
    val alert = _uiState.value.alert ?: return
    _uiState.update {
      it.copy(
          foundLocation = location,
          distanceKm = foundDistanceKm(alert.lostLocation, location),
      )
    }
  }

  fun setHow(how: FoundHow) {
    _uiState.update { it.copy(how = how) }
  }

  fun setCondition(condition: FoundCondition) {
    _uiState.update { it.copy(condition = condition) }
  }

  /**
   * Saves the details on the closed alert. Skip needs no ViewModel call: it saves nothing, the
   * screen just goes back to "Milo is home!".
   */
  fun submit() {
    val state = _uiState.value
    if (!state.canSubmit) return
    val alert = state.alert ?: return
    val found =
        FoundDetails(
            location = state.foundLocation,
            how = state.how,
            condition = state.condition,
            distanceKm = foundDistanceKm(alert.lostLocation, state.foundLocation),
            durationMillis = durationUntilClosed(alert),
        )
    _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
    viewModelScope.launch {
      alertRepository
          .addFoundDetails(alert.id, found)
          .fold(
              onSuccess = { _uiState.update { it.copy(isSubmitting = false, sent = true) } },
              onFailure = { failure ->
                _uiState.update {
                  it.copy(
                      isSubmitting = false,
                      errorMessage = failure.localizedMessage ?: SAVE_FAILED,
                  )
                }
              },
          )
    }
  }

  /**
   * How long the pet was lost: until the alert closed, not until the form is sent. [now] only
   * stands in for an alert with no closing time.
   */
  private fun durationUntilClosed(alert: Alert): Long? =
      lostDurationMillis(alert.lostAtMillis, alert.closedAtMillis ?: now())

  companion object {
    const val NOT_OWNER = "You can only close your own alerts."
    const val ALERT_NOT_FOUND = "Alert not found."
    const val LOAD_FAILED = "Couldn't load the alert. Please try again."
    const val SAVE_FAILED = "Couldn't save how your pet was found. Please try again."
    const val STILL_OPEN = "This alert is still open: confirm first that your pet is home."
    const val ALREADY_SAVED = "You already told us how your pet was found."

    val Factory: (String) -> ViewModelProvider.Factory = { alertId ->
      viewModelFactory {
        initializer {
          FoundFormViewModel(
              alertId = alertId,
              alertRepository = AlertRepositoryFirestore(),
              authRepository = AuthRepositoryProvider.authRepository,
          )
        }
      }
    }
  }
}
