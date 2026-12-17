// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.mysightings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.location.AddressRepositoryGeocoder
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.ui.components.UiText
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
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
  private val placeCache = mutableMapOf<Location, String>()

  init {
    viewModelScope.launch {
      authRepository.currentUser
          .map { it?.uid }
          .distinctUntilChanged()
          .flatMapLatest { uid ->
            if (uid == null) {
              flowOf<Update>(Update.Reset(null))
            } else {
              sightingRepository
                  .observeSightingsByReporter(uid)
                  .map<Result<List<Sighting>>, Update> { Update.Loaded(uid, it) }
                  .mapLatest { result ->
                    when (result) {
                      is Update.Reset -> result
                      is Update.Loaded ->
                          Update.Rows(
                              uid,
                              result.result.fold(
                                  onSuccess = { sightings -> Result.success(buildRows(sightings)) },
                                  onFailure = { error -> Result.failure(error) },
                              ),
                          )
                      is Update.Rows -> result
                    }
                  }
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
              onFailure = { _uiState.update { it.copy(errorMessage = ALERT_LOAD_FAILED) } },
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

    data class Rows(val uid: String, val result: Result<List<MySightingRow>>) : Update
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
      is Update.Loaded -> Unit
      is Update.Rows -> if (update.uid == shownUid) show(update.result)
    }
  }

  private fun show(result: Result<List<MySightingRow>>) {
    result.fold(
        onSuccess = { rows ->
          if (shownUid == authRepository.currentUser.value?.uid) {
            _uiState.update { it.copy(sightings = rows, isLoading = false, errorMessage = null) }
          }
        },
        onFailure = { _uiState.update { it.copy(isLoading = false, errorMessage = LOAD_FAILED) } },
    )
  }

  private suspend fun buildRows(sightings: List<Sighting>): List<MySightingRow> {
    val alertsById =
        sightings
            .mapNotNull { it.alertId }
            .distinct()
            .associateWith { alertId -> alertRepository.getAlertById(alertId).getOrNull() }

    return sightings.map { sighting ->
      val alert: Alert? = sighting.alertId?.let { alertsById[it] }
      MySightingRow(
          id = sighting.id,
          petName = alert?.petName,
          seenAtMillis = sighting.seenAtMillis,
          place = placeName(sighting.location),
          status = sighting.status,
          alertId = sighting.alertId,
          isAlertOpen = alert?.status == AlertStatus.OPEN,
          photoUrl = sighting.photoUrl,
          seenAfterFound = alert?.closedAtMillis?.let { sighting.seenAtMillis > it } == true,
      )
    }
  }

  private suspend fun placeName(location: Location): String {
    placeCache[location]?.let {
      return it
    }

    return addressRepository
        ?.areaName(location)
        ?.fold(
            onSuccess = { place ->
              placeCache[location] = place
              place
            },
            onFailure = { location.coordinates() },
        ) ?: location.coordinates()
  }

  private fun Location.coordinates(): String = "%.4f, %.4f".format(Locale.US, latitude, longitude)

  companion object {
    val LOAD_FAILED = UiText(R.string.my_sightings_load_failed)
    val ALERT_LOAD_FAILED = UiText(R.string.my_sightings_alert_load_failed)
    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
        MySightingsViewModel(
            authRepository = AuthRepositoryProvider.authRepository,
            sightingRepository = SightingRepositoryFirestore(),
            alertRepository = AlertRepositoryFirestore(),
            addressRepository = application?.let { AddressRepositoryGeocoder(it) },
        )
      }
    }
  }
}
