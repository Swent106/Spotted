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
import com.android.spotted.data.moderation.BlockRepositoryFirestore
import com.android.spotted.data.moderation.ReportRepositoryFirestore
import com.android.spotted.data.network.NetworkMonitorAndroid
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.data.trust.TrustRepositoryFirestore
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.data.vote.VoteRepositoryFirestore
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.model.moderation.ReportRepository
import com.android.spotted.model.moderation.UserReport
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.network.observeOnline
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.sighting.estimateLikelyArea
import com.android.spotted.model.trust.TrustRepository
import com.android.spotted.model.user.UserRepository
import com.android.spotted.model.vote.VoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
    /** The owner's block list: sightings of blocked users are left out; null: nobody is blocked. */
    private val blockRepository: BlockRepository? = null,
    /** Sends reports of a sighting's reporter; null: reporting fails. */
    private val reportRepository: ReportRepository? = null,
    /** Offline, confirm and restore are disabled with a reason; null: always taken as online. */
    private val networkMonitor: NetworkMonitor? = null,
    /** Reads the reporters' short names ("Marc D."); null: no names. */
    private val userRepository: UserRepository? = null,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(MyAlertUiState(isOffline = networkMonitor?.isOnline() == false))
  val uiState: StateFlow<MyAlertUiState> = _uiState.asStateFlow()
  // Tracks the stream error so a successful snapshot clears only that error, not action errors.
  private var sightingsError: String? = null
  private var trustLevelsRequestId = 0L
  // Sightings whose street was already asked for, so a failure or a new snapshot never re-asks
  private val streetRequested = mutableSetOf<String>()
  // Reporters whose short name was read or is being read, so each one is read once
  private val nameRequested = mutableSetOf<String>()

  init {
    loadAlert()
    networkMonitor.observeOnline(viewModelScope, ::onOnlineChanged)
  }

  /** Back online, the vote counts that couldn't be read offline are read again. */
  private fun onOnlineChanged(online: Boolean) {
    val wasOffline = _uiState.value.isOffline
    _uiState.update { it.copy(isOffline = !online) }
    if (online && wasOffline) {
      val state = _uiState.value
      loadHiddenVoteCounts(
          state.hiddenSightings.map { it.id }.filter { it !in state.hiddenVoteCounts }
      )
    }
  }

  /**
   * Re-reads the alert once the found form saved its details, so "Milo is home!" stops offering the
   * form (the details are saved once), and keeps that screen shown while the alert is closed. Only
   * the alert changed, so the sightings stream already running is kept.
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
      combine(sightingRepository.observeSightingsForAlert(alert.id), blockedUsers(alert.ownerId)) {
              result,
              blocked ->
            result.map { sightings -> sightings.filterNot { it.reporterId in blocked } }
          }
          .collect { result ->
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
                        // A blocked reporter's name goes with their sightings
                        reporterNames =
                            it.reporterNames.filterKeys { reporterId -> reporterId in reporterIds },
                        likelyArea = estimateLikelyArea(sightings, alert.petSpecies, now()),
                        nowMillis = now(),
                        errorMessage =
                            if (it.errorMessage == sightingsError) null else it.errorMessage,
                    )
                  }
                  sightingsError = null
                  // Read again if they come back (unblocked)
                  nameRequested.retainAll(reporterIds)
                  loadReporterNames(reporterIds)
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
   * The users [ownerId] blocked, live. If the list can't be read, the last one read is kept (none
   * at first): a failed read never hides sightings, nor shows again the ones already hidden.
   */
  private fun blockedUsers(ownerId: String): Flow<Set<String>> {
    val repository = blockRepository ?: return flowOf(emptySet())
    var lastRead = emptySet<String>()
    return repository.observeBlocked(ownerId).map { result ->
      result.getOrNull()?.also { lastRead = it } ?: lastRead
    }
  }

  /**
   * Blocks the reporter of the sighting [sightingId]: their sightings disappear from this alert
   * (and from the likely area) as soon as the block list changes.
   */
  fun blockReporter(sightingId: String) {
    val (ownerId, reporterId) = ownerAndReporter(sightingId) ?: return
    val repository = blockRepository ?: return
    _uiState.update { it.copy(moderationErrorMessage = null) }
    viewModelScope.launch {
      repository
          .block(ownerId, reporterId)
          .fold(
              onSuccess = { _uiState.update { it.copy(moderationMessage = BLOCKED) } },
              onFailure = { _uiState.update { it.copy(moderationErrorMessage = BLOCK_FAILED) } },
          )
    }
  }

  /**
   * Reports the reporter of the sighting [sightingId] for [reason]; a sighting is reported once.
   */
  fun reportReporter(sightingId: String, reason: ReportReason) {
    val (ownerId, reporterId) = ownerAndReporter(sightingId) ?: return
    if (sightingId in _uiState.value.reportedSightingIds) {
      _uiState.update { it.copy(moderationErrorMessage = ALREADY_REPORTED) }
      return
    }
    val repository = reportRepository ?: return
    _uiState.update { it.copy(moderationErrorMessage = null) }
    viewModelScope.launch {
      repository
          .report(UserReport(ownerId, reporterId, sightingId, reason, now()))
          .fold(
              onSuccess = {
                _uiState.update {
                  it.copy(
                      moderationMessage = REPORTED,
                      reportedSightingIds = it.reportedSightingIds + sightingId,
                  )
                }
              },
              onFailure = { _uiState.update { it.copy(moderationErrorMessage = REPORT_FAILED) } },
          )
    }
  }

  /** Called by the screen once it has shown [MyAlertUiState.moderationMessage]. */
  fun clearModerationMessage() {
    _uiState.update { it.copy(moderationMessage = null) }
  }

  /**
   * The signed-in owner and the reporter of [sightingId], or null when it can't be moderated: not
   * the owner, or a sighting that isn't shown (or the owner's own, which can't be blocked).
   */
  private fun ownerAndReporter(sightingId: String): Pair<String, String>? {
    val state = _uiState.value
    val ownerId = state.alert?.ownerId ?: return null
    if (authRepository.currentUser.value?.uid != ownerId) return null
    val reporterId = state.sightings.firstOrNull { it.id == sightingId }?.reporterId ?: return null
    return if (reporterId == ownerId) null else ownerId to reporterId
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

  /**
   * Reads the short name of each reporter in [reporterIds], once. A failed read is tried again with
   * the next sightings; meanwhile, and for a reporter without a name, the card shows none.
   */
  private fun loadReporterNames(reporterIds: Set<String>) {
    val repository = userRepository ?: return
    reporterIds
        .filter { nameRequested.add(it) }
        .forEach { reporterId ->
          viewModelScope.launch {
            repository
                .getShortName(reporterId)
                .fold(
                    onSuccess = { name ->
                      if (name == null) return@fold
                      _uiState.update { state ->
                        // Blocked while their name was being read
                        if (state.sightings.none { it.reporterId == reporterId }) state
                        else state.copy(reporterNames = state.reporterNames + (reporterId to name))
                      }
                    },
                    onFailure = { nameRequested.remove(reporterId) },
                )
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
  fun confirm(id: String) {
    if (!_uiState.value.canConfirmOrRestore) return
    review(
        update = { trustRepository.confirmSighting(id) },
        failedMessage = CONFIRM_FAILED,
        onUpdated = { moveLastSeenTo(id) },
    )
  }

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
  fun restore(id: String) {
    if (!_uiState.value.canConfirmOrRestore) return
    review(
        update = { trustRepository.restoreSighting(id) },
        failedMessage = RESTORE_FAILED,
    )
  }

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
    const val BLOCKED = "Blocked. You won't see their sightings any more."
    const val BLOCK_FAILED = "Couldn't block this user. Please try again."
    const val REPORTED = "Reported. Thank you."
    /** Also when it was already reported before: the server refuses a second report. */
    const val REPORT_FAILED = "Couldn't send the report. You may have reported it already."
    const val ALREADY_REPORTED = "You already reported this sighting."

    val Factory: (String) -> ViewModelProvider.Factory = { alertId ->
      viewModelFactory {
        initializer {
          MyAlertViewModel(
              alertId = alertId,
              alertRepository = AlertRepositoryFirestore(),
              sightingRepository = SightingRepositoryFirestore(),
              trustRepository = TrustRepositoryFirestore(),
              userRepository = UserRepositoryFirestore(),
              authRepository = AuthRepositoryProvider.authRepository,
              addressRepository =
                  this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]?.let {
                    AddressRepositoryGeocoder(it)
                  },
              voteRepository = VoteRepositoryFirestore(),
              blockRepository = BlockRepositoryFirestore(),
              reportRepository = ReportRepositoryFirestore(),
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
