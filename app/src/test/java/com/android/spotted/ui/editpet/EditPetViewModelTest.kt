// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.editpet

import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Lifestyle
import com.android.spotted.model.Pet.MIN_BIRTH_YEAR
import com.android.spotted.model.Pet.Microchipped
import com.android.spotted.model.Pet.Neutered
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.Pet.PetRepositoryLocal
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.ui.components.PetDetailsInput
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditPetViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val nowMillis = Instant.parse("2025-06-01T00:00:00Z").toEpochMilli()
  private lateinit var localPetRepository: PetRepositoryLocal
  private lateinit var petRepository: ConfigurablePetRepository
  private lateinit var alertRepository: FakeAlertRepository
  private lateinit var photoRepository: FakePhotoRepository
  private lateinit var photos: RecordingPhotoRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    localPetRepository = PetRepositoryLocal()
    petRepository = ConfigurablePetRepository(localPetRepository)
    alertRepository = FakeAlertRepository()
    photoRepository = FakePhotoRepository()
    photos = RecordingPhotoRepository(photoRepository)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun loadPet_populatesTheEditableFields() =
      runTest(testDispatcher) {
        val pet =
            pet()
                .copy(
                    name = "Milo",
                    species = Species.CAT,
                    breed = "Tabby",
                    photoUrl = "firestore://photos/pet-1",
                    allergies = listOf("Pollen"),
                    behaviors = setOf(Behavior.FEARFUL_OF_STRANGERS),
                    note = "Quiet home",
                    birthYear = 2018,
                    breedId = "tabby",
                    sex = Sex.FEMALE,
                    neutered = Neutered.YES,
                    size = PetSize.SMALL,
                    lifestyle = Lifestyle.INDOOR_ONLY,
                    microchipped = Microchipped.YES,
                )

        val viewModel = loadedViewModel(pet)

        val state = viewModel.uiState.value
        assertEquals("Milo", state.name)
        assertEquals(Species.CAT, state.species)
        assertEquals("Tabby", state.breed)
        assertEquals("firestore://photos/pet-1", state.photoUri)
        assertEquals(listOf("Pollen"), state.allergies)
        assertEquals(setOf(Behavior.FEARFUL_OF_STRANGERS), state.behaviors)
        assertEquals("Quiet home", state.description)
        assertEquals(2018, state.birthYear)
        assertEquals("tabby", state.breedId)
        assertEquals(Sex.FEMALE, state.details.sex)
        assertEquals(Neutered.YES, state.details.neutered)
        assertEquals(PetSize.SMALL, state.details.size)
        assertEquals(Lifestyle.INDOOR_ONLY, state.details.lifestyle)
        assertEquals(Microchipped.YES, state.details.microchipped)
        assertTrue(state.canSave)
      }

  @Test
  fun loadPet_whenMissingShowsErrorAndCannotSave() =
      runTest(testDispatcher) {
        val viewModel =
            EditPetViewModel("missing", petRepository, alertRepository, photos) { nowMillis }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.loadFailed)
        assertEquals(R.string.edit_pet_load_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.canSave)
      }

  // Pet limits (#533): the same as the Firestore rules, so a saved pet can always be published
  @Test
  fun inputs_overThePetLimits_areCut() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onNameChanged("n".repeat(Pet.MAX_NAME_LENGTH) + "extra")
        viewModel.onDescriptionChanged("d".repeat(Pet.MAX_NOTE_LENGTH) + "extra")

        val state = viewModel.uiState.value
        assertEquals("n".repeat(Pet.MAX_NAME_LENGTH), state.name)
        assertEquals("d".repeat(Pet.MAX_NOTE_LENGTH), state.description)
        assertNull(state.limitError)
        assertTrue(state.canSave)
      }

  @Test
  fun loadPet_savedOverANameLimit_blocksSavingAndSaysWhy_untilShortened() =
      runTest(testDispatcher) {
        // Saved before the limits: it is shown as it is, not cut without the owner knowing
        val longName = "n".repeat(Pet.MAX_NAME_LENGTH + 1)
        val viewModel = loadedViewModel(pet().copy(name = longName))

        val loaded = viewModel.uiState.value
        assertEquals(longName, loaded.name)
        assertEquals(
            PetLimitError(R.string.pet_name_too_long, Pet.MAX_NAME_LENGTH),
            loaded.limitError,
        )
        assertFalse(loaded.canSave)

        viewModel.save()
        advanceUntilIdle()
        assertEquals(longName, localPetRepository.getPet("pet-1").getOrThrow().name)

        viewModel.onNameChanged("Buddy")
        assertNull(viewModel.uiState.value.limitError)
        assertTrue(viewModel.uiState.value.canSave)
      }

  @Test
  fun limitError_namesEachLimit_andTheExactLimitsAreAccepted() {
    val form = EditPetUiState(name = "Milo", species = Species.DOG, isLoading = false)
    val atLimits =
        form.copy(
            name = "n".repeat(Pet.MAX_NAME_LENGTH),
            description = "d".repeat(Pet.MAX_NOTE_LENGTH),
            allergies = List(Pet.MAX_ALLERGIES) { "allergy $it" },
        )

    assertNull(atLimits.limitError)
    assertTrue(atLimits.canSave)
    assertEquals(
        PetLimitError(R.string.pet_description_too_long, Pet.MAX_NOTE_LENGTH),
        form.copy(description = "d".repeat(Pet.MAX_NOTE_LENGTH + 1)).limitError,
    )
    assertEquals(
        PetLimitError(R.string.pet_too_many_allergies, Pet.MAX_ALLERGIES),
        form.copy(allergies = List(Pet.MAX_ALLERGIES + 1) { "allergy $it" }).limitError,
    )
    // Spaces around the name are not saved, so they don't count
    assertNull(form.copy(name = " " + "n".repeat(Pet.MAX_NAME_LENGTH) + " ").limitError)
  }

  @Test
  fun onAllergiesChanged_overTheLimit_blocksSaving() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onAllergiesChanged(List(Pet.MAX_ALLERGIES + 1) { "allergy $it" })

        assertEquals(
            PetLimitError(R.string.pet_too_many_allergies, Pet.MAX_ALLERGIES),
            viewModel.uiState.value.limitError,
        )
        assertFalse(viewModel.uiState.value.canSave)
      }

  @Test
  fun canSave_requiresLoadedIdleUndeletedCompleteForm() {
    val completeForm = EditPetUiState(name = "Milo", species = Species.DOG, isLoading = false)

    assertTrue(completeForm.canSave)
    assertFalse(completeForm.copy(isLoading = true).canSave)
    assertFalse(completeForm.copy(loadFailed = true).canSave)
    assertFalse(completeForm.copy(saving = true).canSave)
    assertFalse(completeForm.copy(deleted = true).canSave)
    assertFalse(completeForm.copy(species = null).canSave)
    assertFalse(completeForm.copy(name = " ").canSave)
  }

  @Test
  fun save_updatesFieldsWithoutReuploadingUnchangedPhoto() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrl = "firestore://photos/pet-1")
        val viewModel = loadedViewModel(pet)
        viewModel.onNameChanged("  Updated name  ")
        viewModel.onSpeciesChanged(Species.CAT)
        viewModel.onBreedChanged("  New breed ")
        viewModel.onDescriptionChanged(" New note ")
        viewModel.onAllergiesChanged(listOf("Dust"))
        viewModel.onBehaviorToggled(Behavior.STRESSED_IN_CROWDS)

        viewModel.save()
        advanceUntilIdle()

        val updated = localPetRepository.getPet(pet.id).getOrThrow()
        assertEquals("Updated name", updated.name)
        assertEquals(Species.CAT, updated.species)
        assertEquals("New breed", updated.breed)
        assertEquals("New note", updated.note)
        assertEquals(listOf("Dust"), updated.allergies)
        assertEquals(setOf(Behavior.STRESSED_IN_CROWDS), updated.behaviors)
        assertEquals(pet.photoUrl, updated.photoUrl)
        assertTrue(photoRepository.uploadedPhotos.isEmpty())
        assertEquals(0, photos.deleteCalls)
        assertFalse(viewModel.uiState.value.saving)
        assertTrue(viewModel.uiState.value.saved)
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun save_persistsEachOptionalField() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        viewModel.onBirthYearChanged(2020)
        viewModel.onBreedSelected("breed-1", "Golden Retriever")
        viewModel.onDetailsChanged(
            PetDetailsInput(
                sex = Sex.FEMALE,
                neutered = Neutered.YES,
                size = PetSize.LARGE,
                lifestyle = Lifestyle.INDOOR_AND_OUTDOOR,
                microchipped = Microchipped.YES,
            )
        )

        viewModel.save()
        advanceUntilIdle()

        val updated = localPetRepository.getPet(pet.id).getOrThrow()
        assertEquals(2020, updated.birthYear)
        assertEquals("breed-1", updated.breedId)
        assertEquals("Golden Retriever", updated.breed)
        assertEquals(Sex.FEMALE, updated.sex)
        assertEquals(Neutered.YES, updated.neutered)
        assertEquals(PetSize.LARGE, updated.size)
        assertEquals(Lifestyle.INDOOR_AND_OUTDOOR, updated.lifestyle)
        assertEquals(Microchipped.YES, updated.microchipped)
      }

  @Test
  fun save_withoutOptionalFields_keepsExistingValues() =
      runTest(testDispatcher) {
        val pet =
            pet()
                .copy(
                    breed = "Golden Retriever",
                    breedId = "golden-retriever",
                    birthYear = 2020,
                    sex = Sex.FEMALE,
                    neutered = Neutered.YES,
                    size = PetSize.LARGE,
                    lifestyle = Lifestyle.INDOOR_AND_OUTDOOR,
                    microchipped = Microchipped.YES,
                )
        val viewModel = loadedViewModel(pet)
        viewModel.onNameChanged("Updated")

        viewModel.save()
        advanceUntilIdle()

        val updated = localPetRepository.getPet(pet.id).getOrThrow()
        assertEquals("Golden Retriever", updated.breed)
        assertEquals("golden-retriever", updated.breedId)
        assertEquals(2020, updated.birthYear)
        assertEquals(Sex.FEMALE, updated.sex)
        assertEquals(Neutered.YES, updated.neutered)
        assertEquals(PetSize.LARGE, updated.size)
        assertEquals(Lifestyle.INDOOR_AND_OUTDOOR, updated.lifestyle)
        assertEquals(Microchipped.YES, updated.microchipped)
      }

  @Test
  fun onBreedChanged_clearsPreviouslySelectedBreedId() =
      runTest(testDispatcher) {
        val pet = pet().copy(breed = "Golden Retriever", breedId = "golden-retriever")
        val viewModel = loadedViewModel(pet)

        viewModel.onBreedChanged("Free-text breed")
        viewModel.save()
        advanceUntilIdle()

        val updated = localPetRepository.getPet(pet.id).getOrThrow()
        assertEquals("Free-text breed", updated.breed)
        assertNull(updated.breedId)
      }

  @Test
  fun save_keepsOldFreeTextBreedUntilAListedBreedIsSelected() =
      runTest(testDispatcher) {
        val pet = pet().copy(breed = "Old free-text breed")
        val viewModel = loadedViewModel(pet)

        viewModel.onNameChanged("Updated")
        viewModel.save()
        advanceUntilIdle()

        val unchanged = localPetRepository.getPet(pet.id).getOrThrow()
        assertEquals("Old free-text breed", unchanged.breed)
        assertNull(unchanged.breedId)

        val nextViewModel = loadedViewModel(unchanged)
        nextViewModel.onBreedSelected("breed-2", "Beagle")
        nextViewModel.save()
        advanceUntilIdle()

        val selected = localPetRepository.getPet(pet.id).getOrThrow()
        assertEquals("Beagle", selected.breed)
        assertEquals("breed-2", selected.breedId)
      }

  @Test
  fun birthYear_inTheFuture_isKeptWithAnError_andTheCurrentYearIsAccepted() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())
        viewModel.onBirthYearChanged(2026)

        // Kept, so the year typed doesn't vanish from the field
        assertEquals(2026, viewModel.uiState.value.birthYear)
        assertEquals(R.string.edit_pet_birth_year_invalid, viewModel.uiState.value.birthYearError)
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onBirthYearChanged(2025)

        assertEquals(2025, viewModel.uiState.value.birthYear)
        assertNull(viewModel.uiState.value.birthYearError)
        assertTrue(viewModel.uiState.value.canSave)
      }

  @Test
  fun birthYear_atTheBounds_isAccepted() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onBirthYearChanged(MIN_BIRTH_YEAR)
        assertNull(viewModel.uiState.value.birthYearError)

        // The current year (now is mid-2025 in these tests)
        viewModel.onBirthYearChanged(2025)
        assertNull(viewModel.uiState.value.birthYearError)
        assertTrue(viewModel.uiState.value.canSave)
      }

  @Test
  fun clearingARefusedBirthYear_removesTheError() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())
        viewModel.onBirthYearChanged(MIN_BIRTH_YEAR - 1)

        viewModel.onBirthYearChanged(null)

        assertNull(viewModel.uiState.value.birthYear)
        assertNull(viewModel.uiState.value.birthYearError)
        assertTrue(viewModel.uiState.value.canSave)
      }

  @Test
  fun birthYear_before1950_isRefused_andThePetIsNotSaved() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())
        viewModel.onBirthYearChanged(MIN_BIRTH_YEAR - 1)

        viewModel.save()
        advanceUntilIdle()

        // Refused here, instead of failing later on the Firestore rules with a vague error
        assertEquals(R.string.edit_pet_birth_year_invalid, viewModel.uiState.value.birthYearError)
        assertFalse(viewModel.uiState.value.saved)
        assertEquals(0, petRepository.updateCalls)
      }

  @Test
  fun changingTheSpecies_clearsTheBreed_sameSpeciesKeepsIt() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet().copy(species = Species.CAT))
        viewModel.onBreedSelected("persian", "Persian")

        viewModel.onSpeciesChanged(Species.CAT)
        assertEquals("persian", viewModel.uiState.value.breedId)

        // A cat breed must never be saved on a dog
        viewModel.onSpeciesChanged(Species.DOG)
        assertNull(viewModel.uiState.value.breedId)
        assertEquals("", viewModel.uiState.value.breed)
      }

  @Test
  fun save_rejectsStoredFutureBirthYearWithoutUpdatingThePet() =
      runTest(testDispatcher) {
        val pet = pet().copy(birthYear = 2026)
        val viewModel = loadedViewModel(pet)

        viewModel.onNameChanged("Updated")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            R.string.edit_pet_future_birth_year_error,
            viewModel.uiState.value.errorMessage,
        )
        assertFalse(viewModel.uiState.value.saved)
        assertEquals(0, petRepository.updateCalls)
        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
      }

  @Test
  fun save_whenPhotoChangesUploadsThenUpdatesThePet() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrl = "firestore://photos/pet-1")
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoChanged("content://photos/new")

        viewModel.save()
        advanceUntilIdle()

        val updated = localPetRepository.getPet(pet.id).getOrThrow()
        assertEquals("content://photos/new", photoRepository.uploadedPhotos[updated.photoUrl])
        assertTrue(updated.photoUrl != pet.photoUrl)
        assertEquals(0, photos.deleteCalls)
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun save_whenPhotoIsRemovedClearsTheUrlAndDeletesThePhoto() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrl = "firestore://photos/pet-1")
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoChanged(null)

        viewModel.save()
        advanceUntilIdle()

        assertNull(localPetRepository.getPet(pet.id).getOrThrow().photoUrl)
        assertEquals(listOf(pet.ownerId to pet.id), photos.deletedPhotos)
        assertTrue(viewModel.uiState.value.saved)
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun save_whenPhotoDeletionFailsShowsErrorAndRetriesOnTheNextSave() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrl = "firestore://photos/pet-1")
        val viewModel = loadedViewModel(pet)
        photos.deleteFailure = IllegalStateException("delete failed")
        viewModel.onPhotoChanged(null)

        viewModel.save()
        advanceUntilIdle()

        assertEquals(R.string.edit_pet_photo_delete_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.saved)
        assertFalse(viewModel.uiState.value.saving)

        photos.deleteFailure = null
        viewModel.save()
        advanceUntilIdle()

        assertEquals(2, photos.deleteCalls)
        assertTrue(viewModel.uiState.value.saved)
        assertNull(localPetRepository.getPet(pet.id).getOrThrow().photoUrl)
      }

  @Test
  fun save_withoutAPhotoNeverDeletesOne() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())
        viewModel.onNameChanged("Changed")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, photos.deleteCalls)
        assertTrue(viewModel.uiState.value.saved)
      }

  @Test
  fun save_whenPhotoRemovalUpdateFailsKeepsTheOriginalPet() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrl = "firestore://photos/pet-1")
        val viewModel = loadedViewModel(pet)
        petRepository.updateFailure = IllegalStateException("update failed")
        viewModel.onPhotoChanged(null)

        viewModel.save()
        advanceUntilIdle()

        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertEquals(R.string.edit_pet_save_error, viewModel.uiState.value.errorMessage)
        assertEquals(0, photos.deleteCalls)
        assertFalse(viewModel.uiState.value.saved)
        assertFalse(viewModel.uiState.value.saving)
      }

  @Test
  fun save_whenPhotoUploadFailsDoesNotUpdateThePet() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        photoRepository.failure = IllegalStateException("upload failed")
        viewModel.onNameChanged("Changed")
        viewModel.onPhotoChanged("content://photos/new")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertEquals(0, petRepository.updateCalls)
        assertEquals(R.string.edit_pet_photo_upload_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.saving)
      }

  @Test
  fun save_whenUpdateFailsShowsErrorAndKeepsThePet() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        petRepository.updateFailure = IllegalStateException("update failed")
        viewModel.onNameChanged("Changed")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertEquals(R.string.edit_pet_save_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.saving)
      }

  @Test
  fun save_withIncompleteRequiredFieldsDoesNothing() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        viewModel.onNameChanged(" ")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertFalse(viewModel.uiState.value.saving)
        assertEquals(0, petRepository.updateCalls)
      }

  @Test
  fun onPhotoPickerError_showsTheCameraError() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onPhotoPickerError()

        assertEquals(R.string.photo_camera_unavailable, viewModel.uiState.value.errorMessage)
      }

  @Test
  fun delete_withOpenAlertIsRefused() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        alertRepository.publishAlert(alert(pet.id))

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(R.string.edit_pet_open_alert_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.deleted)
        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertEquals(0, petRepository.deleteCalls)
      }

  @Test
  fun delete_whenAlertLookupFailsShowsErrorAndKeepsThePet() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        alertRepository.failure = IllegalStateException("alert lookup failed")

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(R.string.edit_pet_delete_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.deleted)
        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertEquals(0, petRepository.deleteCalls)
      }

  @Test
  fun delete_withoutOpenAlertDeletesPetAndSetsDeleted() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        alertRepository.publishAlert(alert("another-pet"))
        alertRepository.publishAlert(
            alert(pet.id).copy(status = AlertStatus.CLOSED, closedAtMillis = 2L)
        )

        viewModel.delete()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.deleted)
        assertFalse(viewModel.uiState.value.saving)
        assertTrue(localPetRepository.getPet(pet.id).isFailure)
      }

  @Test
  fun delete_whenRepositoryFailsShowsErrorAndKeepsThePet() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        petRepository.deleteFailure = IllegalStateException("delete failed")

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(R.string.edit_pet_delete_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.deleted)
        assertFalse(viewModel.uiState.value.saving)
        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
      }

  private suspend fun TestScope.loadedViewModel(pet: Pet): EditPetViewModel {
    localPetRepository.addPet(pet).getOrThrow()
    val viewModel = EditPetViewModel(pet.id, petRepository, alertRepository, photos) { nowMillis }
    advanceUntilIdle()
    return viewModel
  }

  private fun pet() =
      Pet(
          id = "pet-1",
          ownerId = "owner-1",
          name = "Buddy",
          species = Species.DOG,
      )

  private fun alert(petId: String) =
      Alert(
          id = "alert-$petId",
          petId = petId,
          ownerId = "owner-1",
          lastKnownLocation = Location(0.0, 0.0),
          lostAtMillis = 1L,
          petName = "Buddy",
          petSpecies = Species.DOG,
          status = AlertStatus.OPEN,
      )

  /** Records the pet photo deletions, which can be made to fail with [deleteFailure]. */
  private class RecordingPhotoRepository(private val delegate: PhotoRepository) :
      PhotoRepository by delegate {
    var deleteFailure: Throwable? = null
    val deletedPhotos = mutableListOf<Pair<String, String>>()
    var deleteCalls = 0

    override suspend fun deletePetPhoto(ownerId: String, petId: String): Result<Unit> {
      deleteCalls++
      deleteFailure?.let {
        return Result.failure(it)
      }
      deletedPhotos += ownerId to petId
      return delegate.deletePetPhoto(ownerId, petId)
    }
  }

  private class ConfigurablePetRepository(private val delegate: PetRepositoryLocal) :
      PetRepository by delegate {
    var updateFailure: Throwable? = null
    var deleteFailure: Throwable? = null
    var updateCalls = 0
    var deleteCalls = 0

    override suspend fun updatePet(pet: Pet): Result<Unit> {
      updateCalls++
      return updateFailure?.let { Result.failure(it) } ?: delegate.updatePet(pet)
    }

    override suspend fun deletePet(id: String): Result<Unit> {
      deleteCalls++
      return deleteFailure?.let { Result.failure(it) } ?: delegate.deletePet(id)
    }
  }
}
