// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertAlreadyOpenException
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.LossCause
import com.android.spotted.model.alert.LossEnvironment
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the "Report a pet missing" screen.
 *
 * The owner picks one of their pets and the place where they last saw it, then publishes an [Alert]
 * so that nearby users can help. The time of the alert is set automatically from [now].
 *
 * The UI only observes [uiState] and calls the public functions; it never changes the state
 * directly. When [ReportMissingUiState.published] becomes true, the UI navigates away.
 *
 * @property alertRepository where the alert is published.
 * @property petRepository where the owner's pets are loaded from.
 * @property authRepository gives the signed-in owner.
 * @property now current time in epoch millis; injected so that tests control it.
 */
class ReportMissingViewModel(
    private val alertRepository: AlertRepository,
    private val petRepository: PetRepository,
    private val authRepository: AuthRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

  private val _uiState = MutableStateFlow(ReportMissingUiState())
  val uiState: StateFlow<ReportMissingUiState> = _uiState.asStateFlow()

  init {
    loadPets()
  }

  /**
   * Loads the signed-in owner's pets and which of them are already reported missing. If the owner
   * has exactly one pet and it isn't missing, it is preselected.
   */
  fun loadPets() {
    val owner = authRepository.currentUser.value
    if (owner == null) {
      _uiState.update { it.copy(errorMessage = NOT_SIGNED_IN) }
      return
    }
    _uiState.update { it.copy(isLoadingPets = true, errorMessage = null) }
    viewModelScope.launch {
      petRepository
          .getPetsByOwner(owner.uid)
          .fold(
              onSuccess = { pets ->
                // If this fails, every pet stays selectable: publishAlert still refuses a pet that
                // is already missing, and the owner isn't kept from reporting a lost pet
                val openAlertIdByPetId =
                    alertRepository
                        .getOpenAlertsByOwner(owner.uid)
                        .getOrDefault(emptyList())
                        .associate { alert -> alert.petId to alert.id }
                _uiState.update {
                  it.copy(
                      pets = pets,
                      openAlertIdByPetId = openAlertIdByPetId,
                      selectedPetId =
                          pets.singleOrNull()?.id?.takeUnless { id -> id in openAlertIdByPetId },
                      isLoadingPets = false,
                  )
                }
              },
              onFailure = {
                _uiState.update { it.copy(isLoadingPets = false, errorMessage = LOAD_PETS_FAILED) }
              },
          )
    }
  }

  /**
   * Selects the pet that is missing. Ids that are not among the owner's pets are ignored. A pet
   * already reported missing isn't selected: the screen offers to open its alert instead.
   */
  fun selectPet(petId: String) {
    if (_uiState.value.pets.none { it.id == petId }) return
    if (petId in _uiState.value.openAlertIdByPetId) {
      _uiState.update { it.copy(alreadyMissingPetId = petId) }
    } else {
      _uiState.update { it.copy(selectedPetId = petId) }
    }
  }

  /** Opens the alert of the pet already missing that the owner tapped, in My alert. */
  fun openExistingAlert() {
    val state = _uiState.value
    val alertId = state.openAlertIdByPetId[state.alreadyMissingPetId] ?: return
    _uiState.update { it.copy(alreadyMissingPetId = null, openAlertId = alertId) }
  }

  /** Hides the offer to open the alert of a pet already missing. */
  fun dismissAlreadyMissing() {
    _uiState.update { it.copy(alreadyMissingPetId = null) }
  }

  /** Sets the last known location of the pet, as chosen on the map picker. */
  fun setLocation(location: Location) {
    _uiState.update { it.copy(location = location) }
  }

  /**
   * Shows the optional "What happened?" step. Does nothing unless [ReportMissingUiState.canPublish]
   * is true: the pet and the location come first.
   */
  fun openWhatHappened() {
    if (!_uiState.value.canPublish) return
    _uiState.update { it.copy(showWhatHappened = true) }
  }

  /** Goes back from the "What happened?" step to the form. The choices made there are kept. */
  fun backToForm() {
    _uiState.update { it.copy(showWhatHappened = false) }
  }

  /** Picks how the pet got lost; picking the chosen cause again clears it. */
  fun toggleCause(cause: LossCause) {
    _uiState.update { it.copy(cause = if (it.cause == cause) LossCause.UNKNOWN else cause) }
  }

  /** Picks the kind of place where the pet got lost; picking the chosen one again clears it. */
  fun toggleEnvironment(environment: LossEnvironment) {
    _uiState.update {
      it.copy(
          environment = if (it.environment == environment) LossEnvironment.UNKNOWN else environment
      )
    }
  }

  /**
   * Skips the "What happened?" step: forgets any choice made there and publishes, exactly as
   * without the step.
   */
  fun skipWhatHappened() {
    _uiState.update { it.copy(cause = LossCause.UNKNOWN, environment = LossEnvironment.UNKNOWN) }
    publish()
  }

  /** Clears the error message in the UI state. */
  fun clearErrorMsg() {
    _uiState.update { it.copy(errorMessage = null) }
  }

  /**
   * Publishes an alert for the selected pet at the chosen location, timestamped with [now], with
   * the cause and the environment chosen in the "What happened?" step.
   *
   * Does nothing unless [ReportMissingUiState.canPublish] is true. On failure, the form is kept so
   * that the owner can try again.
   */
  fun publish() {
    val state = _uiState.value
    if (!state.canPublish) return
    val pet = state.selectedPet ?: return
    val location = state.location ?: return
    val owner = authRepository.currentUser.value
    if (owner == null) {
      _uiState.update { it.copy(errorMessage = NOT_SIGNED_IN) }
      return
    }
    // The alert rules would refuse it, and trying again could never work: say what to change
    overLimitMessage(pet)?.let { message ->
      _uiState.update { it.copy(errorMessage = message) }
      return
    }

    _uiState.update { it.copy(isPublishing = true, errorMessage = null) }
    viewModelScope.launch {
      val alert =
          Alert(
              id = alertRepository.getNewId(),
              petId = pet.id,
              ownerId = owner.uid,
              lastKnownLocation = location,
              lostAtMillis = now(),
              status = AlertStatus.OPEN,
              petName = pet.name,
              petSpecies = pet.species,
              petPhotoUrls = pet.photoUrls,
              petAllergies = pet.allergies,
              petBehaviors = pet.behaviors,
              petBirthYear = pet.birthYear,
              petSex = pet.sex,
              petSize = pet.size,
              lossCause = state.cause,
              lossEnvironment = state.environment,
          )
      alertRepository
          .publishAlert(alert)
          .fold(
              onSuccess = { _uiState.update { it.copy(isPublishing = false, published = true) } },
              onFailure = { error ->
                if (error is AlertAlreadyOpenException) {
                  // Published meanwhile (another tap or device): mark the pet as missing
                  _uiState.update {
                    it.copy(
                        isPublishing = false,
                        errorMessage = ALREADY_MISSING,
                        openAlertIdByPetId = it.openAlertIdByPetId + (pet.id to error.openAlertId),
                        selectedPetId = null,
                    )
                  }
                } else {
                  _uiState.update { it.copy(isPublishing = false, errorMessage = PUBLISH_FAILED) }
                }
              },
          )
    }
  }

  /**
   * Why [pet] can't be copied into an alert, or null if it can. The forms cut at these limits, so
   * only a pet saved before them can be over (#533).
   */
  private fun overLimitMessage(pet: Pet): String? =
      when {
        pet.name.length > Pet.MAX_NAME_LENGTH -> NAME_TOO_LONG
        pet.allergies.size > Pet.MAX_ALLERGIES -> TOO_MANY_ALLERGIES
        else -> null
      }

  companion object {
    const val NOT_SIGNED_IN = "You need to be signed in to report a pet missing."
    const val LOAD_PETS_FAILED = "Couldn't load your pets. Please try again."
    const val PUBLISH_FAILED = "Couldn't publish the alert. Please try again."
    const val ALREADY_MISSING = "This pet is already reported missing."
    const val NAME_TOO_LONG =
        "This pet's name is too long for an alert (${Pet.MAX_NAME_LENGTH} characters at most). " +
            "Shorten it in Edit pet, then publish."
    const val TOO_MANY_ALLERGIES =
        "This pet has too many allergies for an alert (${Pet.MAX_ALLERGIES} at most). " +
            "Remove some in Edit pet, then publish."

    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
        ReportMissingViewModel(
            alertRepository = AlertRepositoryFirestore(),
            petRepository =
                PetRepositoryFirestore(photoRepository = PhotoRepositoryFirestore(application)),
            authRepository = AuthRepositoryProvider.authRepository,
        )
      }
    }
  }
}
