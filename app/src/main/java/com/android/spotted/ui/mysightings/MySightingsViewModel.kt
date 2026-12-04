// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.mysightings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.location.AddressRepositoryGeocoder
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** State and navigation logic for the signed-in user's sightings. */
@OptIn(ExperimentalCoroutinesApi::class)
class MySightingsViewModel(
    private val authRepository: AuthRepository,
    private val sightingRepository: SightingRepository,
    private val alertRepository: AlertRepository,
    private val addressRepository: AddressRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(MySightingsUiState())
  val uiState: StateFlow<MySightingsUiState> = _uiState.asStateFlow()

  private var shownUid: String? = null

  init {
    viewModelScope.launch {
      authRepository.currentUser
          .map { it?.uid }
          .distinctUntilChanged()
          .flatMapLatest { uid ->
            if (uid == null) {
              flowOf(Update.Reset(null))
            } else {
              sightingRepository
                  .observeSightingsByReporter(uid)
                  .map<Result<List<Sighting>>, Update> { Update.Loaded(uid, it) }
                  .onStart { emit(Update.Reset(uid)) }
            }
          }
          .collect { update -> apply(update) }
    }
  }

  /** Opens the linked alert only if it still exists and is open. */
  fun open(sightingId: String) {
    val sighting = _uiState.value.sightings.firstOrNull { it.id == sightingId } ?: return
    val alertId = sighting.alertId ?: return
    viewModelScope.launch {
      alertRepository
          .getAlertById(alertId)
          .fold(
              onSuccess = { alert ->
                if (alert?.status == AlertStatus.OPEN) {
                  _uiState.update { it.copy(destinationAlertId = alertId) }
                }
              },
              onFailure = {
                _uiState.update { it.copy(errorMessage = ALERT_LOAD_FAILED) }
              },
          )
    }
  }

  /** Called after the screen navigates, so it does not navigate again after rotation. */
  fun onNavigated() {
    _uiState.update { it.copy(destinationAlertId = null) }
  }

  private sealed interface Update {
    data class Reset(val uid: String?) : Update

    data class Loaded(val uid: String, val result: Result<List<Sighting>>) : Update
  }

  private fun apply(update: Update) {
    when (update) {
      is Update.Reset -> {
        shownUid = update.uid
        _uiState.value =
            MySightingsUiState(
                isLoading = update.uid != null,
            )
      }
      is Update.Loaded -> if (update.uid == shownUid) show(update.result)
    }
  }

  private fun show(result: Result<List<Sighting>>) {
    result.fold(
        onSuccess = { sightings ->
          viewModelScope.launch {
            val rows = sightings.map { it.toRow() }
            if (shownUid != authRepository.currentUser.value?.uid) return@launch
            _uiState.update {
              it.copy(sightings = rows, isLoading = false, errorMessage = null)
            }
          }
        },
        onFailure = {
          _uiState.update {
            it.copy(isLoading = false, errorMessage = LOAD_FAILED)
          }
        },
    )
  }

  private suspend fun Sighting.toRow(): MySightingRow {
    val alert: Alert? =
        alertId?.let { alertRepository.getAlertById(it).getOrNull() }
    val place =
        addressRepository?.areaName(location)?.getOrElse {
          "${location.latitude}, ${location.longitude}"
        } ?: "${location.latitude}, ${location.longitude}"

    return MySightingRow(
        id = id,
        petName = alert?.petName,
        seenAtMillis = seenAtMillis,
        place = place,
        status = status,
        alertId = alertId,
        isAlertOpen = alert?.status == AlertStatus.OPEN,
    )
  }

  companion object {
    const val LOAD_FAILED = "Couldn't load your sightings"
    const val ALERT_LOAD_FAILED = "Couldn't check that alert"

    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val application =
            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
        MySightingsViewModel(
            authRepository = AuthRepositoryProvider.authRepository,
            sightingRepository = SightingRepositoryFirestore(),
            alertRepository = AlertRepositoryFirestore(),
            addressRepository =
                application?.let { AddressRepositoryGeocoder(it) },
        )
      }
    }
  }
}
