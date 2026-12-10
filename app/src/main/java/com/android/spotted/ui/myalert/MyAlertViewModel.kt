// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.location.AddressRepositoryGeocoder
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.data.smartlocation.SmartLocationRepositoryGemini
import com.android.spotted.data.trust.TrustRepositoryFirestore
import com.android.spotted.data.vote.VoteRepositoryFirestore
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.sighting.estimateLikelyArea
import com.android.spotted.model.smartlocation.SmartLocationRepository
import com.android.spotted.model.trust.TrustRepository
import com.android.spotted.model.vote.VoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MyAlertViewModel(
    private val alertId: String,
    private val alertRepository: AlertRepository,
    private val sightingRepository: SightingRepository,
    private val trustRepository: TrustRepository,
    private val authRepository: AuthRepository,
    private val now: () -> Long = System::currentTimeMillis,
    /** Names the place the pet was last seen, for the shared text; null: coordinates instead. */
    private val addressRepository: AddressRepository? = null,
    /** Counts the votes on hidden sightings, for "Flagged as false by 4 people"; null: no count. */
    private val voteRepository: VoteRepository? = null,
    /** Asks an AI where the pet most likely is; null: "Smart location" is never available. */
    private val smartLocationRepository: SmartLocationRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(MyAlertUiState())
  val uiState: StateFlow<MyAlertUiState> = _uiState.asStateFlow()
  // Tracks the stream error so a successful snapshot clears only that error, not action errors.
  private var sightingsError: String? = null
  private var trustLevelsRequestId = 0L
  // Sightings whose street was already asked for, so a failure or a new snapshot never re-asks
  private val streetRequested = mutableSetOf<String>()

  init {
    loadAlert()
  }

  /**
   * Re-reads the alert after the found form and, if it is now closed, shows the optional post-found
   * celebration. Only the alert's status changed, so the sightings stream already running is kept.
   */
  fun reloadAfterFound() {
    viewModelScope.launch {
      alertRepository
          .getAlertById(alertId)
          .fold(
              onSuccess = { alert ->
                if (alert == null) {
                  _uiState.update { it.copy(errorMessage = ALERT_NOT_FOUND) }
                } else {
                  val closed = alert.status == AlertStatus.CLOSED
                  _uiState.update {
                    it.copy(alert = alert, isClosed = closed, showFoundNextSteps = closed)
                  }
                }
              },
              onFailure = { failure ->
                _uiState.update { it.copy(errorMessage = failure.localizedMessage ?: LOAD_FAILED) }
              },
          )
    }
  }

  private fun loadAlert() {
    viewModelScope.launch {
      alertRepository
          .getAlertById(alertId)
          .fold(
              onSuccess = { alert ->
                when {
                  alert == null -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = ALERT_NOT_FOUND) }
                  }
                  authRepository.currentUser.value?.uid != alert.ownerId -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = NOT_OWNER) }
                  }
                  else -> {
                    _uiState.update {
                      it.copy(
                          alert = alert,
                          isLoading = false,
                          isClosed = alert.status == AlertStatus.CLOSED,
                          nowMillis = now(),
                      )
                    }
                    observeSightings(alert)
                    loadPlaceName(alert)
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

  private suspend fun loadPlaceName(alert: Alert) {
    val name = addressRepository?.areaName(alert.lastKnownLocation)?.getOrNull() ?: return
    _uiState.update { it.copy(placeName = name) }
  }

  private fun observeSightings(alert: Alert) {
    viewModelScope.launch {
      sightingRepository.observeSightingsForAlert(alert.id).collect { result ->
        result.fold(
            onSuccess = { sightings ->
              val reporterIds = sightings.mapTo(mutableSetOf()) { it.reporterId }
              val hiddenIds =
                  sightings.filter { it.status == SightingStatus.VOTED_FALSE }.map { it.id }
              _uiState.update {
                it.copy(
                    sightings = sightings,
                    hiddenVoteCounts = it.hiddenVoteCounts.filterKeys { id -> id in hiddenIds },
                    reporterTrustLevels =
                        it.reporterTrustLevels.filterKeys { reporterId ->
                          reporterId in reporterIds
                        },
                    likelyArea = estimateLikelyArea(sightings, alert.petSpecies, now()),
                    nowMillis = now(),
                    errorMessage = if (it.errorMessage == sightingsError) null else it.errorMessage,
                )
              }
              sightingsError = null
              loadTrustLevels(sightings)
              loadHiddenVoteCounts(hiddenIds)
              loadStreetNames(sightings)
            },
            onFailure = { failure ->
              val message = failure.localizedMessage ?: SIGHTINGS_LOAD_FAILED
              sightingsError = message
              _uiState.update { it.copy(errorMessage = message) }
            },
        )
      }
    }
  }

  /**
   * Names the street of each sighting ("Rue de Veyrier"). A sighting keeps the same place, so its
   * street is asked for once, even if that fails; without a name, the screen shows its coordinates.
   */
  private fun loadStreetNames(sightings: List<Sighting>) {
    val repository = addressRepository ?: return
    sightings
        .filter { streetRequested.add(it.id) }
        .forEach { sighting ->
          viewModelScope.launch {
            repository.streetName(sighting.location).onSuccess { street ->
              _uiState.update { it.copy(streetNames = it.streetNames + (sighting.id to street)) }
            }
          }
        }
  }

  /** Loads optional trust metadata separately so a failed read never hides its sighting. */
  private fun loadTrustLevels(sightings: List<Sighting>) {
    val requestId = ++trustLevelsRequestId
    sightings
        .map { it.reporterId }
        .distinct()
        .forEach { reporterId ->
          viewModelScope.launch {
            trustRepository
                .getTrust(reporterId)
                .fold(
                    onSuccess = { trust ->
                      _uiState.update { state ->
                        if (requestId != trustLevelsRequestId) {
                          state
                        } else {
                          val currentReporterIds =
                              state.sightings.mapTo(mutableSetOf()) { it.reporterId }
                          if (reporterId !in currentReporterIds) {
                            state
                          } else {
                            state.copy(
                                reporterTrustLevels =
                                    state.reporterTrustLevels + (reporterId to trust.level)
                            )
                          }
                        }
                      }
                    },
                    onFailure = {
                      // Trust is supplementary; leave these sightings visible without a level.
                    },
                )
          }
        }
  }

  /** Loads how many users flagged each hidden sighting; a failed read only leaves out its count. */
  private fun loadHiddenVoteCounts(hiddenIds: List<String>) {
    val repository = voteRepository ?: return
    hiddenIds.forEach { id ->
      viewModelScope.launch {
        repository.getVoteCount(id).onSuccess { count ->
          _uiState.update { state ->
            // The sighting may have been restored while its votes were being counted
            if (state.hiddenSightings.none { it.id == id }) state
            else state.copy(hiddenVoteCounts = state.hiddenVoteCounts + (id to count))
          }
        }
      }
    }
  }

  /**
   * Confirms the sighting [id], allowing it to inform the likely area. The first time, it also
   * counts for the trust score of its reporter (once, even if confirmed again later). If it is
   * newer than the alert's last seen time, the alert's last seen place moves to it.
   */
  fun confirm(id: String) =
      review(
          update = { trustRepository.confirmSighting(id) },
          failedMessage = CONFIRM_FAILED,
          onUpdated = { moveLastSeenTo(id) },
      )

  /**
   * Dismisses the sighting [id], removing it from the likely-area estimate. The trust score of its
   * reporter does not change.
   */
  fun dismiss(id: String) =
      review(
          update = { sightingRepository.setSightingStatus(id, SightingStatus.DISMISSED) },
          failedMessage = DISMISS_FAILED,
      )

  /**
   * Restores the sighting [id], hidden by votes, to the owner's review queue, and cancels the false
   * verdict its reporter took when it was hidden. Votes can never hide it again.
   */
  fun restore(id: String) =
      review(
          update = { trustRepository.restoreSighting(id) },
          failedMessage = RESTORE_FAILED,
      )

  /**
   * Runs the review [update] of a sighting, then [onUpdated] if it succeeded. If it failed, shows
   * the error, or [failedMessage] if it has none.
   */
  private fun review(
      update: suspend () -> Result<Unit>,
      failedMessage: String,
      onUpdated: suspend () -> Unit = {},
  ) {
    if (!canManageAlert()) return
    _uiState.update { it.copy(errorMessage = null) }
    viewModelScope.launch {
      update()
          .fold(
              onSuccess = { onUpdated() },
              onFailure = { failure ->
                _uiState.update {
                  it.copy(errorMessage = failure.localizedMessage ?: failedMessage)
                }
              },
          )
    }
  }

  /** Moves the alert's last seen place to the sighting [sightingId], if it is newer. */
  private suspend fun moveLastSeenTo(sightingId: String) {
    val sighting = _uiState.value.sightings.firstOrNull { it.id == sightingId } ?: return
    alertRepository
        .updateLastSeen(alertId, sighting.location, sighting.seenAtMillis)
        .fold(
            onSuccess = { moved ->
              if (moved) {
                _uiState.update { state ->
                  state.copy(
                      alert =
                          state.alert?.copy(
                              lastKnownLocation = sighting.location,
                              lastSeenAtMillis = sighting.seenAtMillis,
                          )
                  )
                }
              }
            },
            onFailure = { failure ->
              _uiState.update {
                it.copy(errorMessage = failure.localizedMessage ?: LAST_SEEN_UPDATE_FAILED)
              }
            },
        )
  }

  /**
   * Closes the alert after the owner has found their pet. Ignored while a close is already running,
   * so a double tap closes it once.
   */
  fun markFound() {
    if (!canManageAlert()) return
    _uiState.update { it.copy(errorMessage = null, isClosing = true) }
    viewModelScope.launch {
      alertRepository
          .closeAlert(alertId)
          .fold(
              onSuccess = {
                _uiState.update { state ->
                  state.copy(
                      alert =
                          state.alert?.copy(
                              status = AlertStatus.CLOSED,
                              closedAtMillis = now(),
                          ),
                      isClosed = true,
                      isClosing = false,
                      showFoundNextSteps = true,
                  )
                }
              },
              onFailure = { failure ->
                _uiState.update {
                  it.copy(
                      errorMessage = failure.localizedMessage ?: CLOSE_FAILED,
                      isClosing = false,
                  )
                }
              },
          )
    }
  }

  /**
   * Asks where the pet most likely is, from the confirmed sightings and the likely area. Ignored
   * unless [MyAlertUiState.canAskSmartLocation] (so a double tap asks once) and the user is the
   * owner. A failure shows [SMART_LOCATION_FAILED], never the raw error.
   */
  fun askSmartLocation() {
    val repository = smartLocationRepository ?: return
    val state = _uiState.value
    val alert = state.alert ?: return
    val likelyArea = state.likelyArea ?: return
    if (!state.canAskSmartLocation || !canManageAlert()) return
    val basedOn = state.confirmedSightingIds
    _uiState.update { it.copy(smartLocation = SmartLocationState.Loading) }
    viewModelScope.launch {
      val result = repository.suggest(alert, state.sightings, likelyArea)
      _uiState.update {
        it.copy(
            smartLocation =
                result.fold(
                    onSuccess = { suggestion -> SmartLocationState.Suggested(suggestion, basedOn) },
                    onFailure = { SmartLocationState.Failed(SMART_LOCATION_FAILED) },
                )
        )
      }
    }
  }

  private fun canManageAlert(): Boolean =
      _uiState.value.alert != null &&
          !_uiState.value.isClosed &&
          !_uiState.value.isClosing &&
          authRepository.currentUser.value?.uid == _uiState.value.alert?.ownerId

  companion object {
    const val NOT_OWNER = "You can only view your own alerts."
    const val ALERT_NOT_FOUND = "Alert not found."
    const val LOAD_FAILED = "Couldn't load the alert. Please try again."
    const val SIGHTINGS_LOAD_FAILED = "Couldn't load sightings. Please try again."
    const val CONFIRM_FAILED =
        "Couldn't confirm the sighting or update the reporter's trust. Please try again."
    const val DISMISS_FAILED = "Couldn't dismiss the sighting. Please try again."
    const val RESTORE_FAILED = "Couldn't restore the sighting. Please try again."
    const val LAST_SEEN_UPDATE_FAILED = "Couldn't update the last seen place. Please try again."
    const val CLOSE_FAILED = "Couldn't mark the alert as found. Please try again."
    const val SMART_LOCATION_FAILED = "Smart location failed. Please try again."

    val Factory: (String) -> ViewModelProvider.Factory = { alertId ->
      viewModelFactory {
        initializer {
          MyAlertViewModel(
              alertId = alertId,
              alertRepository = AlertRepositoryFirestore(),
              sightingRepository = SightingRepositoryFirestore(),
              trustRepository = TrustRepositoryFirestore(),
              authRepository = AuthRepositoryProvider.authRepository,
              addressRepository =
                  this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]?.let {
                    AddressRepositoryGeocoder(it)
                  },
              voteRepository = VoteRepositoryFirestore(),
              smartLocationRepository = SmartLocationRepositoryGemini(),
          )
        }
      }
    }
  }
}
