// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.MIN_BIRTH_YEAR
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.auth.User
import com.android.spotted.model.photo.InvalidPhotoException
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
import com.android.spotted.ui.components.PetDetailsInput
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the onboarding form for adding pets. Pets are saved one at a time: [savePet] saves the
 * current pet and clears the form for the next one, [finish] saves the current pet (if any) and
 * ends the step, and [skip] ends the step without saving.
 *
 * @property now the current time in epoch millis, used to refuse a birth year in the future.
 */
class AddPetsViewModel(
    private val user: User?,
    private val petRepository: PetRepository,
    private val photoRepository: PhotoRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AddPetsUiState())
  val uiState: StateFlow<AddPetsUiState> = _uiState.asStateFlow()

  // Kept when saving fails, so trying again doesn't upload the photos twice
  private var pendingPetId: String? = null
  /** Photos uploaded for the pet not saved yet: URI on this device to stored URL. */
  private val uploadedPhotos = mutableMapOf<String, String>()

  /** Longer input is cut, so the saved pet always fits the Firestore rules and can be published. */
  fun onNameChanged(name: String) {
    _uiState.update { it.copy(name = name.take(Pet.MAX_NAME_LENGTH), errorMessage = null) }
  }

  /** A breed picked for the previous species is cleared, so a dog breed is never saved on a cat. */
  fun onSpeciesChanged(species: Species) {
    _uiState.update {
      it.copy(
          species = species,
          breedId = if (species == it.species) it.breedId else null,
          errorMessage = null,
      )
    }
  }

  fun onBreedChanged(breed: String) {
    _uiState.update { it.copy(breed = breed, errorMessage = null) }
  }

  /**
   * Adds a photo after the others. Ignored if already there, past [Pet.MAX_PHOTOS], or while
   * saving: the save uses the photos it started with.
   */
  fun onPhotoAdded(photoUri: String) {
    _uiState.update {
      if (it.isSaving || !it.canAddPhoto || photoUri in it.photoUris) it
      else it.copy(photoUris = it.photoUris + photoUri, errorMessage = null)
    }
  }

  /** Removes a photo; if it was the cover, the next one becomes the cover. Ignored while saving. */
  fun onPhotoRemoved(photoUri: String) {
    _uiState.update {
      if (it.isSaving) it else it.copy(photoUris = it.photoUris - photoUri, errorMessage = null)
    }
  }

  fun onPhotoPickerError() {
    _uiState.update {
      it.copy(errorMessage = AddPetsMessage.Resource(R.string.photo_camera_unavailable))
    }
  }

  /** Longer input is cut, like the name. */
  fun onDescriptionChanged(description: String) {
    _uiState.update {
      it.copy(description = description.take(Pet.MAX_NOTE_LENGTH), errorMessage = null)
    }
  }

  /** Only the first [Pet.MAX_ALLERGIES] are kept. */
  fun onAllergiesChanged(allergies: List<String>) {
    _uiState.update { it.copy(allergies = allergies.take(Pet.MAX_ALLERGIES), errorMessage = null) }
  }

  /**
   * Sets the birth year, or clears it with null. A year after the current one, or before
   * [MIN_BIRTH_YEAR], is kept on screen but refused: [AddPetsUiState.birthYearError] says why and
   * the pet can't be saved until it is fixed.
   */
  fun onBirthYearChanged(birthYear: Int?) {
    val currentYear = Instant.ofEpochMilli(now()).atZone(ZoneId.systemDefault()).year
    val error =
        if (birthYear != null && birthYear !in MIN_BIRTH_YEAR..currentYear) {
          AddPetsMessage.Resource(
              R.string.add_pets_birth_year_invalid,
              listOf(MIN_BIRTH_YEAR, currentYear),
          )
        } else {
          null
        }
    _uiState.update { it.copy(birthYear = birthYear, birthYearError = error, errorMessage = null) }
  }

  /** Sets the breed picked from the list, or clears it with null. */
  fun onBreedIdChanged(breedId: String?) {
    _uiState.update { it.copy(breedId = breedId, errorMessage = null) }
  }

  /** Sets the optional details: sex, neutered, size, lifestyle and microchip. */
  fun onDetailsChanged(details: PetDetailsInput) {
    _uiState.update { it.copy(details = details, errorMessage = null) }
  }

  fun onBehaviorToggled(behavior: Behavior) {
    _uiState.update {
      val behaviors =
          if (behavior in it.behaviors) it.behaviors - behavior else it.behaviors + behavior
      it.copy(behaviors = behaviors, errorMessage = null)
    }
  }

  /**
   * Saves the current pet and clears the form so another pet can be added. Does nothing unless
   * [AddPetsUiState.canSave] is true.
   */
  fun savePet() {
    save(finishAfterSaving = false)
  }

  /**
   * Saves the current pet if the form was started, then ends the step. Does nothing unless
   * [AddPetsUiState.canFinish] is true.
   */
  fun finish() {
    val state = _uiState.value
    if (!state.canFinish) return
    if (state.hasFormInput) {
      save(finishAfterSaving = true)
    } else {
      deleteUnusedPhotos(forgetPendingPet()) { it.copy(isDone = true) }
    }
  }

  /**
   * "Save & continue" on the first page: a started pet goes on to its optional details (it is saved
   * there), an empty form ends the step as [finish] does. Does nothing while the name or the animal
   * is missing; a refused birth year doesn't block it, as it is fixed on the details page.
   */
  fun continueToDetails() {
    val state = _uiState.value
    if (!state.hasFormInput) return finish()
    if (!state.canContinue) return
    _uiState.update { it.copy(step = AddPetsStep.DETAILS, errorMessage = null) }
  }

  /** Back from the details page: the first page shows again, with everything typed kept. */
  fun backToBasics() {
    if (_uiState.value.isSaving) return
    _uiState.update { it.copy(step = AddPetsStep.BASICS) }
  }

  /** Ends the step without saving the current pet; photos a failed save uploaded are deleted. */
  fun skip() {
    if (_uiState.value.isSaving) return
    deleteUnusedPhotos(forgetPendingPet()) { it.copy(isDone = true) }
  }

  /**
   * Called by the screen once it has navigated away, so coming back to this screen does not end the
   * step again.
   */
  fun onDoneHandled() {
    _uiState.update { it.copy(isDone = false) }
  }

  private fun save(finishAfterSaving: Boolean) {
    val state = _uiState.value
    if (!state.canSave) return
    val species = state.species ?: return
    // Already added with "+": saving it again would create the same pet twice
    if (
        state.addedPets.any {
          it.name.equals(state.name.trim(), ignoreCase = true) && it.species == species
        }
    ) {
      deleteUnusedPhotos(forgetPendingPet()) {
        AddPetsUiState(addedPets = it.addedPets, isDone = finishAfterSaving)
      }
      return
    }
    val ownerId = user?.uid
    if (ownerId == null) {
      _uiState.update {
        it.copy(
            needsSignIn = true,
            errorMessage = AddPetsMessage.Resource(R.string.add_pets_not_signed_in),
        )
      }
      return
    }

    _uiState.update { it.copy(isSaving = true, errorMessage = null) }
    viewModelScope.launch {
      val petId = pendingPetId ?: petRepository.getNewId().also { pendingPetId = it }
      // Photos are optional: if some can't be uploaded, the pet is still saved with the others, and
      // the user is told. A refused photo (too small, too narrow, not a photo) is told by its
      // reason
      var refusedPhoto: InvalidPhotoException? = null
      for (uri in state.photoUris) {
        if (uri !in uploadedPhotos) {
          photoRepository
              .addPetPhoto(ownerId, petId, uri)
              .onSuccess { uploadedPhotos[uri] = it }
              .onFailure { if (it is InvalidPhotoException) refusedPhoto = refusedPhoto ?: it }
        }
      }
      val photoUrls = state.photoUris.mapNotNull { uploadedPhotos[it] }
      val photoFailed = photoUrls.size < state.photoUris.size
      val photoMessage = refusedPhoto?.messageRes() ?: R.string.add_pets_photo_upload_error
      val pet =
          Pet(
              id = petId,
              ownerId = ownerId,
              name = state.name.trim(),
              species = species,
              breed = state.breed.trim(),
              photoUrls = photoUrls,
              allergies = state.allergies,
              behaviors = state.behaviors,
              note = state.description.trim(),
              birthYear = state.birthYear,
              breedId = state.breedId,
              sex = state.details.sex,
              neutered = state.details.neutered,
              size = state.details.size,
              lifestyle = state.details.lifestyle,
              microchipped = state.details.microchipped,
          )
      petRepository
          .addPet(pet)
          .fold(
              onSuccess = {
                // Uploaded before a failed save, then removed from the form: no pet shows them
                val unused = forgetPendingPet() - photoUrls.toSet()
                deleteUnusedPhotos(unused) {
                  AddPetsUiState(
                      addedPets = it.addedPets + pet,
                      isDone = finishAfterSaving,
                      errorMessage =
                          if (photoFailed) {
                            AddPetsMessage.Resource(photoMessage)
                          } else {
                            null
                          },
                  )
                }
              },
              onFailure = { failure -> showError(failure) },
          )
    }
  }

  /** Forgets the pet a failed save started, and returns the URLs of the photos it uploaded. */
  private fun forgetPendingPet(): List<String> {
    pendingPetId = null
    return uploadedPhotos.values.toList().also { uploadedPhotos.clear() }
  }

  /**
   * Deletes [urls], photos no pet shows, then applies [nextState]. Deleting is best effort: a
   * failure is ignored. When [nextState] ends the step, the screen closes and this ViewModel's
   * scope is cancelled, so the photos are deleted first (the form shows it is saving). Otherwise
   * the form is updated at once and they are deleted in the background. Leaving the screen any
   * other way (system back) keeps them.
   */
  private fun deleteUnusedPhotos(
      urls: List<String>,
      nextState: (AddPetsUiState) -> AddPetsUiState,
  ) {
    val ownerId = user?.uid
    if (urls.isEmpty() || ownerId == null) {
      _uiState.update(nextState)
      return
    }
    val endsStep = nextState(_uiState.value).isDone
    if (endsStep) _uiState.update { it.copy(isSaving = true) } else _uiState.update(nextState)
    viewModelScope.launch {
      urls.forEach { photoRepository.deletePetPhoto(ownerId, it) }
      if (endsStep) _uiState.update { nextState(it).copy(isSaving = false) }
    }
  }

  /** What the user is told when a photo they picked is refused. */
  @StringRes
  private fun InvalidPhotoException.messageRes(): Int =
      when (this) {
        is NotAnImageException -> R.string.photo_not_an_image
        is PhotoTooSmallException -> R.string.photo_too_small
        is PhotoTooNarrowException -> R.string.photo_too_narrow
      }

  private fun showError(failure: Throwable) {
    _uiState.update {
      it.copy(
          isSaving = false,
          errorMessage = AddPetsMessage.Resource(R.string.add_pets_save_error),
      )
    }
  }

  companion object {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
        val photoRepository = PhotoRepositoryFirestore(application)
        AddPetsViewModel(
            user = AuthRepositoryProvider.authRepository.currentUser.value,
            petRepository = PetRepositoryFirestore(photoRepository = photoRepository),
            photoRepository = photoRepository,
        )
      }
    }
  }
}
