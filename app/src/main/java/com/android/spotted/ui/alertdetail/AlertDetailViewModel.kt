// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.location.AddressRepositoryGeocoder
import com.android.spotted.data.location.LocationRepositoryProvider
import com.android.spotted.data.moderation.BlockRepositoryFirestore
import com.android.spotted.data.moderation.ReportRepositoryFirestore
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.ageInYears
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.alertShareText
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.distanceKm
import com.android.spotted.model.formatDistance
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.location.LocationRepository
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.model.moderation.ReportRepository
import com.android.spotted.model.moderation.UserReport
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.sighting.estimateLikelyArea
import com.android.spotted.model.sighting.isPublic
import com.android.spotted.model.user.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel of the alert detail screen.
 *
 * Once the alert is loaded, names the place the pet was last seen and shows how far it is from the
 * device; when the position can't be read (permission denied, no fix), from the signed-in user's
 * home pin, else from the place their home area names. Without any of them, no distance is shown.
 *
 * @property alertRepository gives the alert.
 * @property locationRepository gives the device position; null measures from the home.
 * @property authRepository gives the signed-in user, whose home is the fallback; null: no fallback.
 * @property userRepository gives the signed-in user's profile; null: no fallback.
 * @property addressRepository names the place the pet was last seen and those of the sightings, and
 *   finds the position of the home area; null: no place names, and only the home pin.
 * @property now the current time in epoch millis, used to compute the pet's age and the likely
 *   area.
 * @property sightingRepository gives the alert's sightings; null: no sightings are shown.
 * @property blockRepository blocks the alert's owner; null: blocking does nothing.
 * @property reportRepository reports the alert's owner; null: reporting does nothing.
 */
class AlertDetailViewModel(
    private val alertRepository: AlertRepository,
    private val locationRepository: LocationRepository? = null,
    private val authRepository: AuthRepository? = null,
    private val userRepository: UserRepository? = null,
    private val addressRepository: AddressRepository? = null,
    private val now: () -> Long = System::currentTimeMillis,
    private val sightingRepository: SightingRepository? = null,
    private val blockRepository: BlockRepository? = null,
    private val reportRepository: ReportRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AlertDetailUiState())
  val uiState: StateFlow<AlertDetailUiState> = _uiState.asStateFlow()

  private var loadJob: Job? = null

  /** Loads the alert identified by [alertId]. */
  fun loadAlert(alertId: String) {
    loadJob?.cancel()
    _uiState.value = AlertDetailUiState(isLoading = true)
    loadJob = viewModelScope.launch {
      alertRepository
          .getAlertById(alertId)
          .fold(
              onSuccess = { alert ->
                _uiState.update {
                  it.copy(
                      alert = alert,
                      isLoading = false,
                      notFound = alert == null,
                      isOwnAlert =
                          alert != null && alert.ownerId == authRepository?.currentUser?.value?.uid,
                      ageYears = alert?.let { found -> ageInYears(found.petBirthYear, now()) },
                  )
                }

                if (alert != null) {
                  // Separately, so a slow sightings query doesn't delay the distance and place
                  launch { loadSightings(alert) }
                  loadDistance(alert)
                  loadPlaceName(alert)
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

  /**
   * Loads the sightings anyone can see, so helpers can flag the false ones, and where the pet most
   * likely is from the confirmed ones. Then names the place of each sighting.
   */
  private suspend fun loadSightings(alert: Alert) {
    val repository = sightingRepository ?: return
    val visible =
        repository
            .getSightingsForAlert(alert.id)
            .getOrElse {
              _uiState.update { it.copy(sightingsErrorMessage = SIGHTINGS_LOAD_FAILED) }
              return
            }
            .filter { sighting -> sighting.status.isPublic() }
            .sortedByDescending(Sighting::seenAtMillis)
    _uiState.update {
      it.copy(
          sightings = visible,
          sightingsErrorMessage = null,
          likelyArea = estimateLikelyArea(visible, alert.petSpecies, now()),
      )
    }
    coroutineScope {
      launch { loadReporterNames(visible) }
      loadSightingPlaces(visible)
    }
  }

  /**
   * Reads the short name of each reporter of [sightings], all at once. Part of the load of their
   * alert, so a newer [loadAlert] cancels it. A reporter whose name can't be read gets none.
   */
  private suspend fun loadReporterNames(sightings: List<Sighting>) {
    val repository = userRepository ?: return
    coroutineScope {
      sightings
          .map { it.reporterId }
          .distinct()
          .forEach { reporterId ->
            launch {
              val name = repository.getShortName(reporterId).getOrNull() ?: return@launch
              _uiState.update { it.copy(reporterNames = it.reporterNames + (reporterId to name)) }
            }
          }
    }
  }

  /**
   * Names the place of each sighting, newest first, so the rows at the top are named first. One at
   * a time, not to flood the geocoder; a sighting whose place can't be named keeps its coordinates.
   */
  private suspend fun loadSightingPlaces(sightings: List<Sighting>) {
    val repository = addressRepository ?: return
    sightings.forEach { sighting ->
      val name = repository.areaName(sighting.location).getOrNull() ?: return@forEach
      _uiState.update { it.copy(sightingPlaces = it.sightingPlaces + (sighting.id to name)) }
    }
  }

  private suspend fun loadDistance(alert: Alert) {
    val origin = locationRepository?.getCurrentLocation()?.getOrNull() ?: homePosition() ?: return
    _uiState.update {
      it.copy(distanceText = formatDistance(origin.distanceKm(alert.lastKnownLocation)))
    }
  }

  private suspend fun loadPlaceName(alert: Alert) {
    val name = addressRepository?.areaName(alert.lastKnownLocation)?.getOrNull() ?: return
    _uiState.update { it.copy(placeName = name) }
  }

  /** Prepares the text opened by the system share sheet, or records a share failure. */
  fun prepareShare(alert: Alert): Result<String> {
    val result = alertShareText(alert, uiState.value.placeName)
    result.fold(
        onSuccess = { _uiState.update { it.copy(shareErrorMessage = null) } },
        onFailure = { _uiState.update { it.copy(shareErrorMessage = SHARE_FAILED) } },
    )
    return result
  }

  /**
   * Blocks the alert's owner. On success [AlertDetailUiState.ownerBlocked] is set: their alerts are
   * hidden from now on, so the screen goes back.
   */
  fun blockOwner() {
    val (userId, ownerId) = userAndOwner() ?: return
    val repository = blockRepository ?: return
    _uiState.update { it.copy(moderationErrorMessage = null) }
    viewModelScope.launch {
      repository
          .block(userId, ownerId)
          .fold(
              onSuccess = { _uiState.update { it.copy(ownerBlocked = true) } },
              onFailure = { _uiState.update { it.copy(moderationErrorMessage = BLOCK_FAILED) } },
          )
    }
  }

  /** Reports the alert's owner for [reason], about this alert; an alert is reported once. */
  fun reportOwner(reason: ReportReason) {
    val (userId, ownerId) = userAndOwner() ?: return
    if (_uiState.value.isReported) {
      _uiState.update { it.copy(moderationErrorMessage = ALREADY_REPORTED) }
      return
    }
    val repository = reportRepository ?: return
    val alertId = _uiState.value.alert?.id ?: return
    _uiState.update { it.copy(moderationErrorMessage = null) }
    viewModelScope.launch {
      repository
          .report(UserReport(userId, ownerId, alertId, reason, now()))
          .fold(
              onSuccess = {
                _uiState.update { it.copy(isReported = true, moderationMessage = REPORTED) }
              },
              onFailure = { _uiState.update { it.copy(moderationErrorMessage = REPORT_FAILED) } },
          )
    }
  }

  /** Called by the screen once it has shown [AlertDetailUiState.moderationMessage]. */
  fun clearModerationMessage() {
    _uiState.update { it.copy(moderationMessage = null) }
  }

  /** The signed-in user and the alert's owner, or null if signed out or on their own alert. */
  private fun userAndOwner(): Pair<String, String>? {
    val userId = authRepository?.currentUser?.value?.uid ?: return null
    val ownerId = _uiState.value.alert?.ownerId ?: return null
    return if (userId == ownerId) null else userId to ownerId
  }

  /** The signed-in user's home pin; else the place their home area names; else null. */
  private suspend fun homePosition(): Location? {
    val uid = authRepository?.currentUser?.value?.uid ?: return null
    val profile = userRepository?.getUser(uid)?.getOrNull() ?: return null
    profile.homeLocation?.let {
      return it
    }
    if (profile.homeArea.isBlank()) return null
    return addressRepository?.locate(profile.homeArea)?.getOrNull()
  }

  companion object {
    const val LOAD_FAILED = "Couldn't load the alert. Please try again."
    const val SHARE_FAILED = "Couldn't prepare the alert link. Please try again."
    const val SIGHTINGS_LOAD_FAILED = "Couldn't load the sightings."
    const val BLOCK_FAILED = "Couldn't block this user. Please try again."
    const val REPORTED = "Reported. Thank you."
    /** Also when it was already reported before: the server refuses a second report. */
    const val REPORT_FAILED = "Couldn't send the report. You may have reported it already."
    const val ALREADY_REPORTED = "You already reported this alert."

    val Factory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
          // Without the application, the distance can't use the GPS nor the home area
          override fun <T : ViewModel> create(modelClass: Class<T>): T =
              build(modelClass, null, null)

          override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            val application = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
            return build(
                modelClass,
                application?.let { LocationRepositoryProvider.create(it) },
                application?.let { AddressRepositoryGeocoder(it) },
            )
          }

          @Suppress("UNCHECKED_CAST")
          private fun <T : ViewModel> build(
              modelClass: Class<T>,
              locationRepository: LocationRepository?,
              addressRepository: AddressRepository?,
          ): T {
            require(modelClass.isAssignableFrom(AlertDetailViewModel::class.java))
            return AlertDetailViewModel(
                alertRepository = AlertRepositoryFirestore(),
                locationRepository = locationRepository,
                authRepository = AuthRepositoryProvider.authRepository,
                userRepository = UserRepositoryFirestore(),
                addressRepository = addressRepository,
                sightingRepository = SightingRepositoryFirestore(),
                blockRepository = BlockRepositoryFirestore(),
                reportRepository = ReportRepositoryFirestore(),
            )
                as T
          }
        }
  }
}
