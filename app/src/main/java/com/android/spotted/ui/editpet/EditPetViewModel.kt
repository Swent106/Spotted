// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.editpet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.network.NetworkMonitorAndroid
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.MIN_BIRTH_YEAR
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.network.observeOnline
import com.android.spotted.model.photo.InvalidPhotoException
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.text.cleanLines
import com.android.spotted.model.text.cleanText
import com.android.spotted.model.text.limitLength
import com.android.spotted.ui.components.PetDetailsInput
import com.android.spotted.ui.components.messageRes
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EditPetViewModel(
    private val petId: String,
    private val petRepository: PetRepository,
    private val alertRepository: AlertRepository,
    private val photoRepository: PhotoRepository,
    /** Offline, deleting is disabled with a reason; without one, the phone is taken as online. */
    private val networkMonitor: NetworkMonitor? = null,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(EditPetUiState(isOffline = networkMonitor?.isOnline() == false))
  val uiState: StateFlow<EditPetUiState> = _uiState.asStateFlow()
  private var originalPet: Pet? = null

  /** Photos uploaded by a save that then failed: URI on this device to stored URL. */
  private val uploadedPhotos = mutableMapOf<String, String>()

  init {
    loadPet()
    networkMonitor.observeOnline(viewModelScope) { online ->
      _uiState.update { it.copy(isOffline = !online) }
    }
  }

  /** Longer input is cut, so the saved pet always fits the Firestore rules and can be published. */
  fun onNameChanged(name: String) {
    _uiState.update { it.copy(name = limitLength(name, Pet.MAX_NAME_LENGTH), errorMessage = null) }
  }

  /** A breed of the previous species is cleared, so a dog breed is never saved on a cat. */
  fun onSpeciesChanged(species: Species) {
    _uiState.update {
      if (species == it.species) it.copy(errorMessage = null)
      else it.copy(species = species, breed = "", breedId = null, errorMessage = null)
    }
  }

  fun onBreedChanged(breed: String) {
    _uiState.update { it.copy(breed = breed, breedId = null, errorMessage = null) }
  }

  fun onBreedSelected(breedId: String, breed: String) {
    _uiState.update { it.copy(breed = breed, breedId = breedId, errorMessage = null) }
  }

  /**
   * Adds a photo after the others. Ignored if already there, past [Pet.MAX_PHOTOS], or while
   * saving: a save ends by showing the photos it saved, so a change made meanwhile would be lost.
   */
  fun onPhotoAdded(photoUri: String) {
    _uiState.update {
      if (it.saving || !it.canAddPhoto || photoUri in it.photoUris) it
      else it.copy(photoUris = it.photoUris + photoUri, errorMessage = null)
    }
  }

  /** Removes a photo; if it was the cover, the next one becomes the cover. Ignored while saving. */
  fun onPhotoRemoved(photoUri: String) {
    _uiState.update {
      if (it.saving) it else it.copy(photoUris = it.photoUris - photoUri, errorMessage = null)
    }
  }

  /** Longer input is cut, like the name. */
  fun onDescriptionChanged(description: String) {
    _uiState.update {
      it.copy(description = limitLength(description, Pet.MAX_NOTE_LENGTH), errorMessage = null)
    }
  }

  /**
   * Sets the birth year, or clears it with null. A year before [MIN_BIRTH_YEAR] or in the future is
   * kept on screen, so what was typed doesn't vanish, but [EditPetUiState.birthYearError] blocks
   * saving until it is fixed.
   */
  fun onBirthYearChanged(birthYear: Int?) {
    val error =
        if (birthYear != null && birthYear !in MIN_BIRTH_YEAR..currentYear()) {
          R.string.edit_pet_birth_year_invalid
        } else {
          null
        }
    _uiState.update { it.copy(birthYear = birthYear, birthYearError = error, errorMessage = null) }
  }

  /** Sets the optional details: sex, neutered, size, lifestyle and microchip. */
  fun onDetailsChanged(details: PetDetailsInput) {
    _uiState.update { it.copy(details = details, errorMessage = null) }
  }

  fun onAllergiesChanged(allergies: List<String>) {
    _uiState.update { it.copy(allergies = allergies, errorMessage = null) }
  }

  fun onBehaviorToggled(behavior: Behavior) {
    _uiState.update {
      val behaviors =
          if (behavior in it.behaviors) it.behaviors - behavior else it.behaviors + behavior
      it.copy(behaviors = behaviors, errorMessage = null)
    }
  }

  /** The photo picker could not open the camera: tells the user to pick from the gallery. */
  fun onPhotoPickerError() {
    _uiState.update { it.copy(errorMessage = R.string.photo_camera_unavailable) }
  }

  /**
   * Saves the form when [EditPetUiState.canSave]. Uploads the new photos, updates the pet, then the
   * photos of its open alert, then deletes the removed photos that no alert of the pet shows. Ends
   * with `saved = true`, or with an [EditPetUiState.errorMessage] and the form kept; saving again
   * then retries, without uploading the same photo twice.
   */
  fun save() {
    val state = _uiState.value
    val pet = originalPet ?: return
    if (!state.canSave) return
    if (state.birthYear != null && state.birthYear > currentYear()) {
      _uiState.update { it.copy(errorMessage = R.string.edit_pet_future_birth_year_error) }
      return
    }

    _uiState.update { it.copy(saving = true, errorMessage = null) }
    viewModelScope.launch {
      for (uri in state.photoUris) {
        if (uri in pet.photoUrls || uri in uploadedPhotos) continue
        val upload = photoRepository.addPetPhoto(pet.ownerId, pet.id, uri)
        if (upload.isFailure) {
          // A refused photo says why, so the user can pick another one
          val message =
              (upload.exceptionOrNull() as? InvalidPhotoException)?.messageRes()
                  ?: R.string.edit_pet_photo_upload_error
          _uiState.update { it.copy(saving = false, errorMessage = message) }
          return@launch
        }
        uploadedPhotos[uri] = upload.getOrThrow()
      }
      val photoUrls = state.photoUris.map { uploadedPhotos[it] ?: it }

      val updatedPet =
          pet.copy(
              name = state.cleanName,
              species = state.species ?: pet.species,
              breed = cleanText(state.breed, singleLine = true),
              breedId = state.breedId,
              photoUrls = photoUrls,
              allergies = cleanLines(state.allergies),
              behaviors = state.behaviors,
              note = cleanText(state.description, singleLine = false),
              birthYear = state.birthYear,
              sex = state.details.sex,
              neutered = state.details.neutered,
              size = state.details.size,
              lifestyle = state.details.lifestyle,
              microchipped = state.details.microchipped,
          )
      if (petRepository.updatePet(pet, updatedPet).isFailure) {
        _uiState.update { it.copy(saving = false, errorMessage = R.string.edit_pet_save_error) }
        return@launch
      }
      // Before deleting the removed photos, or the open alert would show missing ones. Photos
      // uploaded by a failed save may be on the alert already, so they count as a change.
      val photosChanged = photoUrls != pet.photoUrls || uploadedPhotos.isNotEmpty()
      if (photosChanged && updateOpenAlertPhotos(updatedPet).isFailure) {
        _uiState.update {
          it.copy(saving = false, errorMessage = R.string.edit_pet_alert_photos_error)
        }
        return@launch
      }
      // Removed photos are deleted too, or any signed-in user could still read them. On failure,
      // originalPet keeps the old photos, so saving again retries the deletion.
      val removedPhotos = (pet.photoUrls + uploadedPhotos.values) - photoUrls.toSet()
      val keptPhotos =
          photosOnAlerts(pet, removedPhotos).getOrElse {
            _uiState.update {
              it.copy(saving = false, errorMessage = R.string.edit_pet_photo_delete_error)
            }
            return@launch
          }
      for (url in removedPhotos - keptPhotos) {
        if (photoRepository.deletePetPhoto(pet.ownerId, url).isFailure) {
          _uiState.update {
            it.copy(saving = false, errorMessage = R.string.edit_pet_photo_delete_error)
          }
          return@launch
        }
        // Gone: choosing the same image again must upload it again
        uploadedPhotos.values.remove(url)
      }
      uploadedPhotos.clear()
      originalPet = updatedPet
      _uiState.update {
        it.copy(
            name = updatedPet.name,
            breed = updatedPet.breed,
            photoUris = updatedPet.photoUrls,
            description = updatedPet.note,
            saving = false,
            saved = true,
            errorMessage = null,
        )
      }
    }
  }

  /**
   * Deletes the pet, unless it has an open alert ([R.string.edit_pet_open_alert_error]). Ends with
   * `deleted = true`, or with an [EditPetUiState.errorMessage] and the pet kept.
   */
  fun delete() {
    val pet = originalPet ?: return
    if (!_uiState.value.canDelete) return

    _uiState.update { it.copy(saving = true, errorMessage = null) }
    viewModelScope.launch {
      val alerts =
          alertRepository.getOpenAlertsByOwner(pet.ownerId).getOrElse {
            _uiState.update {
              it.copy(saving = false, errorMessage = R.string.edit_pet_delete_error)
            }
            return@launch
          }
      if (alerts.any { it.petId == pet.id }) {
        _uiState.update {
          it.copy(saving = false, errorMessage = R.string.edit_pet_open_alert_error)
        }
        return@launch
      }

      petRepository
          .deletePet(pet.id)
          .fold(
              onSuccess = {
                _uiState.update { it.copy(saving = false, deleted = true, errorMessage = null) }
              },
              onFailure = {
                _uiState.update {
                  it.copy(saving = false, errorMessage = R.string.edit_pet_delete_error)
                }
              },
          )
    }
  }

  /**
   * The [removedPhotos] that an alert of [pet] still shows. A closed alert can't be changed, so
   * deleting one of its photos would leave it showing a missing image. Only the owner's newest
   * [AlertRepository.MY_ALERTS_LIMIT] alerts are checked.
   */
  private suspend fun photosOnAlerts(pet: Pet, removedPhotos: List<String>): Result<Set<String>> {
    if (removedPhotos.isEmpty()) return Result.success(emptySet())
    return alertRepository.getMyAlerts(pet.ownerId).map { alerts ->
      alerts
          .filter { it.petId == pet.id }
          .flatMap { it.petPhotoUrls }
          .filterTo(mutableSetOf()) { it in removedPhotos }
    }
  }

  /** Shows the photos of [pet] on its open alert; succeeds if it has none. */
  private suspend fun updateOpenAlertPhotos(pet: Pet): Result<Unit> {
    val alerts =
        alertRepository.getOpenAlertsByOwner(pet.ownerId).getOrElse {
          return Result.failure(it)
        }
    val alert = alerts.firstOrNull { it.petId == pet.id } ?: return Result.success(Unit)
    return alertRepository.updatePetPhotos(alert.id, pet.photoUrls)
  }

  private fun loadPet() {
    viewModelScope.launch {
      petRepository
          .getPet(petId)
          .fold(
              onSuccess = { pet ->
                originalPet = pet
                _uiState.update {
                  it.copy(
                      name = pet.name,
                      species = pet.species,
                      breed = pet.breed,
                      breedId = pet.breedId,
                      photoUris = pet.photoUrls,
                      description = pet.note,
                      birthYear = pet.birthYear,
                      details = PetDetailsInput.from(pet),
                      allergies = pet.allergies,
                      behaviors = pet.behaviors,
                      isLoading = false,
                      errorMessage = null,
                  )
                }
                loadPhotosOnPastAlerts(pet)
              },
              onFailure = {
                _uiState.update {
                  it.copy(
                      isLoading = false,
                      loadFailed = true,
                      errorMessage = R.string.edit_pet_load_error,
                  )
                }
              },
          )
    }
  }

  /**
   * Finds the photos of [pet] that one of its closed alerts lists, so removing one shows a note.
   * The open alert doesn't count: saving gives it the new photos. On failure no note is shown; the
   * save checks the alerts again before deleting a photo.
   */
  private suspend fun loadPhotosOnPastAlerts(pet: Pet) {
    val alerts = alertRepository.getMyAlerts(pet.ownerId).getOrNull() ?: return
    val photos =
        alerts
            .filter { it.petId == pet.id && it.status != AlertStatus.OPEN }
            .flatMap { it.petPhotoUrls }
            .filterTo(mutableSetOf()) { it in pet.photoUrls }
    _uiState.update { it.copy(photosOnPastAlerts = photos) }
  }

  private fun currentYear(): Int = Instant.ofEpochMilli(now()).atZone(ZoneId.systemDefault()).year

  companion object {
    fun factory(petId: String): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
        val photoRepository = PhotoRepositoryFirestore(application)
        EditPetViewModel(
            petId = petId,
            petRepository = PetRepositoryFirestore(photoRepository = photoRepository),
            alertRepository = AlertRepositoryFirestore(),
            photoRepository = photoRepository,
            networkMonitor = NetworkMonitorAndroid(application),
        )
      }
    }
  }
}
