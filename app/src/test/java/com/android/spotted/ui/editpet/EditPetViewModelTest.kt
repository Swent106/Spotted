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
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeNetworkMonitor
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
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
  private lateinit var alerts: RecordingAlertRepository

  /** The writes of a save, in order. */
  private val steps = mutableListOf<String>()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    localPetRepository = PetRepositoryLocal()
    petRepository = ConfigurablePetRepository(localPetRepository, steps)
    alertRepository = FakeAlertRepository()
    photoRepository = FakePhotoRepository()
    photos = RecordingPhotoRepository(photoRepository, steps)
    alerts = RecordingAlertRepository(alertRepository, steps)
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
                    photoUrls = listOf("firestore://photos/pet-1"),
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
        assertEquals(listOf("firestore://photos/pet-1"), state.photoUris)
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

  // #621: the repository sends only the fields that changed since the pet was loaded, so another
  // phone's changes to other fields are kept
  @Test
  fun save_passesThePetAsLoadedAsTheOriginal() =
      runTest(testDispatcher) {
        val loaded = pet().copy(name = "Milo", breed = "Tabby")
        val viewModel = loadedViewModel(loaded)

        viewModel.onNameChanged("Rex")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(loaded, petRepository.lastOriginal)
        assertEquals("Rex", petRepository.getPet(loaded.id).getOrThrow().name)
        assertEquals("Tabby", petRepository.getPet(loaded.id).getOrThrow().breed)
      }

  @Test
  fun save_afterAFailedSave_stillSendsThePetAsLoaded() =
      runTest(testDispatcher) {
        val loaded = pet().copy(name = "Milo")
        val viewModel = loadedViewModel(loaded)
        petRepository.updateFailure = IllegalStateException("refused")
        viewModel.onNameChanged("Rex")
        viewModel.save()
        advanceUntilIdle()

        petRepository.updateFailure = null
        viewModel.save()
        advanceUntilIdle()

        assertEquals(2, petRepository.updateCalls)
        assertEquals(loaded, petRepository.lastOriginal)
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
        assertTrue(state.canSave)
      }

  @Test
  fun tooManyAllergies_blocksSaving_butTheExactLimitIsAccepted() {
    val form = EditPetUiState(name = "Milo", species = Species.DOG, isLoading = false)
    val atLimit = form.copy(allergies = List(Pet.MAX_ALLERGIES) { "allergy $it" })
    val overLimit = form.copy(allergies = List(Pet.MAX_ALLERGIES + 1) { "allergy $it" })

    assertFalse(atLimit.tooManyAllergies)
    assertTrue(atLimit.canSave)
    assertTrue(overLimit.tooManyAllergies)
    assertFalse(overLimit.canSave)
  }

  @Test
  fun onAllergiesChanged_overTheLimit_blocksSaving() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onAllergiesChanged(List(Pet.MAX_ALLERGIES + 1) { "allergy $it" })

        assertTrue(viewModel.uiState.value.tooManyAllergies)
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
        val pet = pet().copy(photoUrls = listOf("firestore://photos/pet-1"))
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
  fun onPhotoAdded_putsItAfterTheOthersAndIgnoresOneAlreadyThere() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet().copy(photoUrls = listOf("fake://1")))

        viewModel.onPhotoAdded("content://photos/a")
        viewModel.onPhotoAdded("content://photos/a")

        assertEquals(listOf("fake://1", "content://photos/a"), viewModel.uiState.value.photoUris)
      }

  @Test
  fun onPhotoAdded_pastTheLimit_isIgnoredUntilAPhotoIsRemoved() =
      runTest(testDispatcher) {
        val full = List(Pet.MAX_PHOTOS) { "fake://$it" }
        val viewModel = loadedViewModel(pet().copy(photoUrls = full))
        assertFalse(viewModel.uiState.value.canAddPhoto)

        viewModel.onPhotoAdded("content://photos/a")
        assertEquals(full, viewModel.uiState.value.photoUris)

        viewModel.onPhotoRemoved(full.first())
        assertTrue(viewModel.uiState.value.canAddPhoto)
        viewModel.onPhotoAdded("content://photos/a")
        assertEquals(full.drop(1) + "content://photos/a", viewModel.uiState.value.photoUris)
      }

  @Test
  fun save_withNewPhotos_uploadsOnlyThemAndKeepsTheOrder() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoAdded("content://photos/a")
        viewModel.onPhotoAdded("content://photos/b")

        viewModel.save()
        advanceUntilIdle()

        val saved = localPetRepository.getPet(pet.id).getOrThrow().photoUrls
        assertEquals(listOf("fake://1", "fake://2"), saved.take(2))
        assertEquals(
            listOf("content://photos/a", "content://photos/b"),
            saved.drop(2).map { photoRepository.uploadedPhotos[it] },
        )
        assertEquals(listOf("content://photos/a", "content://photos/b"), photos.addedUris)
        assertEquals(saved, viewModel.uiState.value.photoUris)
        assertEquals(0, photos.deleteCalls)
        assertTrue(viewModel.uiState.value.saved)
      }

  @Test
  fun save_whenOneUploadFails_changesNothingThenRetriesOnlyThatPhoto() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoAdded("content://photos/a")
        viewModel.onPhotoAdded("content://photos/b")
        photos.failingUris += "content://photos/b"

        viewModel.save()
        advanceUntilIdle()

        assertEquals(R.string.edit_pet_photo_upload_error, viewModel.uiState.value.errorMessage)
        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())

        photos.failingUris.clear()
        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            listOf("content://photos/a", "content://photos/b", "content://photos/b"),
            photos.addedUris,
        )
        assertEquals(
            listOf("content://photos/a", "content://photos/b"),
            localPetRepository.getPet(pet.id).getOrThrow().photoUrls.map {
              photoRepository.uploadedPhotos[it]
            },
        )
        assertTrue(viewModel.uiState.value.saved)
      }

  @Test
  fun save_whenUpdateFailsAfterAnUpload_retriesWithoutUploadingAgain() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoAdded("content://photos/a")
        petRepository.updateFailure = IllegalStateException("update failed")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(R.string.edit_pet_save_error, viewModel.uiState.value.errorMessage)

        petRepository.updateFailure = null
        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf("content://photos/a"), photos.addedUris)
        assertEquals(
            photoRepository.uploadedPhotos.keys.toList(),
            localPetRepository.getPet(pet.id).getOrThrow().photoUrls,
        )
      }

  @Test
  fun save_photoUploadedByAFailedSaveThenRemoved_isDeleted() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())
        viewModel.onPhotoAdded("content://photos/a")
        petRepository.updateFailure = IllegalStateException("update failed")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(1, photoRepository.uploadedPhotos.size)

        petRepository.updateFailure = null
        viewModel.onPhotoRemoved("content://photos/a")
        viewModel.save()
        advanceUntilIdle()

        assertTrue(photoRepository.uploadedPhotos.isEmpty())
        assertTrue(localPetRepository.getPet("pet-1").getOrThrow().photoUrls.isEmpty())
        assertTrue(viewModel.uiState.value.saved)
      }

  @Test
  fun save_whenPhotosChange_updatesOnlyThePetsOpenAlert() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        val viewModel = loadedViewModel(pet)
        val other = alert("another-pet").copy(petPhotoUrls = listOf("fake://other"))
        val closed =
            alert(pet.id)
                .copy(
                    id = "closed",
                    status = AlertStatus.CLOSED,
                    closedAtMillis = 2L,
                    petPhotoUrls = listOf("fake://1"),
                )
        val open = alert(pet.id).copy(petPhotoUrls = pet.photoUrls)
        listOf(other, closed, open).forEach { alertRepository.publishAlert(it).getOrThrow() }
        viewModel.onPhotoRemoved("fake://1")
        viewModel.onPhotoAdded("content://photos/a")

        viewModel.save()
        advanceUntilIdle()

        val saved = localPetRepository.getPet(pet.id).getOrThrow().photoUrls
        assertEquals(2, saved.size)
        assertEquals(
            open.copy(petPhotoUrls = saved),
            alertRepository.getAlertById(open.id).getOrThrow(),
        )
        assertEquals(other, alertRepository.getAlertById(other.id).getOrThrow())
        assertEquals(closed, alertRepository.getAlertById(closed.id).getOrThrow())
      }

  @Test
  fun save_uploadsThenUpdatesPetThenAlertThenDeletesRemovedPhotos() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1"))
        val viewModel = loadedViewModel(pet)
        alertRepository.publishAlert(alert(pet.id)).getOrThrow()
        viewModel.onPhotoRemoved("fake://1")
        viewModel.onPhotoAdded("content://photos/a")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf("upload", "update pet", "update alert", "delete photo"), steps)
      }

  @Test
  fun save_whenAlertUpdateFails_keepsTheRemovedPhotoAndRetriesOnTheNextSave() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1"))
        val viewModel = loadedViewModel(pet)
        val open = alert(pet.id).copy(petPhotoUrls = pet.photoUrls)
        alertRepository.publishAlert(open).getOrThrow()
        viewModel.onPhotoRemoved("fake://1")
        viewModel.onPhotoAdded("content://photos/a")
        alerts.updatePhotosFailure = IllegalStateException("alert update failed")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(R.string.edit_pet_alert_photos_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.saved)
        assertFalse(viewModel.uiState.value.saving)
        assertEquals(0, photos.deleteCalls)

        alerts.updatePhotosFailure = null
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals(listOf("content://photos/a"), photos.addedUris)
        assertEquals(listOf(pet.ownerId to "fake://1"), photos.deletedPhotos)
        assertEquals(
            localPetRepository.getPet(pet.id).getOrThrow().photoUrls,
            alertRepository.getAlertById(open.id).getOrThrow()!!.petPhotoUrls,
        )
      }

  @Test
  fun save_photoAlreadyOnTheAlertThenRemoved_isTakenOffTheAlertToo() =
      runTest(testDispatcher) {
        // The first save reaches the alert, then fails deleting "fake://2"
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        val viewModel = loadedViewModel(pet)
        val open = alert(pet.id).copy(petPhotoUrls = pet.photoUrls)
        alertRepository.publishAlert(open).getOrThrow()
        viewModel.onPhotoRemoved("fake://2")
        viewModel.onPhotoAdded("content://photos/a")
        photos.deleteFailure = IllegalStateException("delete failed")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(2, alertRepository.getAlertById(open.id).getOrThrow()!!.petPhotoUrls.size)

        photos.deleteFailure = null
        viewModel.onPhotoRemoved("content://photos/a")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            listOf("fake://1"),
            alertRepository.getAlertById(open.id).getOrThrow()!!.petPhotoUrls,
        )
        assertTrue(photoRepository.uploadedPhotos.isEmpty())
        assertTrue(viewModel.uiState.value.saved)
      }

  @Test
  fun save_removedPhotoStillOnAClosedAlert_isKeptAndTheOthersAreDeleted() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2", "fake://3", "fake://4"))
        val viewModel = loadedViewModel(pet)
        val closed =
            alert(pet.id)
                .copy(
                    status = AlertStatus.CLOSED,
                    closedAtMillis = 2L,
                    petPhotoUrls = listOf("fake://1", "fake://2", "fake://3"),
                )
        alertRepository.publishAlert(closed).getOrThrow()
        viewModel.onPhotoRemoved("fake://2")
        viewModel.onPhotoRemoved("fake://4")

        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals(
            listOf("fake://1", "fake://3"),
            localPetRepository.getPet(pet.id).getOrThrow().photoUrls,
        )
        assertEquals(listOf("owner-1" to "fake://4"), photos.deletedPhotos)
        assertEquals(closed, alertRepository.getAlertById(closed.id).getOrThrow())
      }

  // #669: a removed photo that a closed alert lists is kept, and the form says so
  @Test
  fun removingAPhotoAClosedAlertLists_showsTheNote() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        publishClosedAlert(pet.id, listOf("fake://1"))
        val viewModel = loadedViewModel(pet)
        assertFalse(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)

        viewModel.onPhotoRemoved("fake://1")

        assertTrue(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)
      }

  @Test
  fun removingAPhotoNoAlertLists_showsNoNote_evenIfAnotherPhotoIsOnAClosedAlert() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        publishClosedAlert(pet.id, listOf("fake://1"))
        val viewModel = loadedViewModel(pet)

        viewModel.onPhotoRemoved("fake://2")

        assertFalse(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)
      }

  // Saving gives the open alert the new photos, so the removed one really is deleted
  @Test
  fun removingAPhotoOnlyTheOpenAlertLists_showsNoNote() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        alertRepository.publishAlert(alert(pet.id).copy(petPhotoUrls = pet.photoUrls)).getOrThrow()
        val viewModel = loadedViewModel(pet)

        viewModel.onPhotoRemoved("fake://1")

        assertFalse(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)
      }

  @Test
  fun removingAPhotoAnotherPetsClosedAlertLists_showsNoNote() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        publishClosedAlert("pet-2", listOf("fake://1"))
        val viewModel = loadedViewModel(pet)

        viewModel.onPhotoRemoved("fake://1")

        assertFalse(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)
      }

  // A photo removed by an earlier edit is still on the closed alert, but not on the pet any more
  @Test
  fun aClosedAlertsPhotoThePetNoLongerHas_showsNoNote() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1"))
        publishClosedAlert(pet.id, listOf("fake://old"))
        val viewModel = loadedViewModel(pet)
        assertFalse(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)

        viewModel.onPhotoRemoved("fake://1")

        assertFalse(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)
      }

  @Test
  fun alertsThatCantBeLoaded_showNoNoteAndTheFormStillSaves_keepingThePhoto() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1", "fake://2"))
        publishClosedAlert(pet.id, listOf("fake://1"))
        alerts.myAlertsFailure = IllegalStateException("alerts unavailable")
        val viewModel = loadedViewModel(pet)
        // Checked before removing a photo, which clears any error
        val loaded = viewModel.uiState.value
        assertNull(loaded.errorMessage)
        assertFalse(loaded.loadFailed)
        assertTrue(loaded.canSave)

        viewModel.onPhotoRemoved("fake://1")
        assertFalse(viewModel.uiState.value.removedPhotoStaysOnPastAlerts)

        // The save looks at the alerts again, so the closed alert's photo is still kept
        alerts.myAlertsFailure = null
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.saved)
        assertEquals(0, photos.deleteCalls)
      }

  @Test
  fun save_whenTheAlertsCantBeListedBeforeDeleting_deletesNothingThenRetries() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet().copy(photoUrls = listOf("fake://1")))
        alerts.myAlertsFailure = IllegalStateException("alerts unavailable")
        viewModel.onPhotoRemoved("fake://1")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(R.string.edit_pet_photo_delete_error, viewModel.uiState.value.errorMessage)
        assertEquals(0, photos.deleteCalls)

        alerts.myAlertsFailure = null
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals(listOf("owner-1" to "fake://1"), photos.deletedPhotos)
      }

  @Test
  fun photoChanges_whileSaving_areIgnored() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet().copy(photoUrls = listOf("fake://1")))
        viewModel.onNameChanged("Changed")

        viewModel.save()
        viewModel.onPhotoAdded("content://photos/late")
        viewModel.onPhotoRemoved("fake://1")
        assertEquals(listOf("fake://1"), viewModel.uiState.value.photoUris)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals(listOf("fake://1"), localPetRepository.getPet("pet-1").getOrThrow().photoUrls)
        assertTrue(photos.addedUris.isEmpty())
        assertEquals(0, photos.deleteCalls)
      }

  @Test
  fun save_withUnchangedPhotos_doesNotNeedTheAlerts() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://1"))
        val viewModel = loadedViewModel(pet)
        alertRepository.failure = IllegalStateException("alert lookup failed")
        viewModel.onNameChanged("Changed")

        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals(listOf("update pet"), steps)
      }

  @Test
  fun save_whenAlertLookupFails_showsErrorAndDeletesNoPhoto() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet().copy(photoUrls = listOf("fake://1")))
        alertRepository.failure = IllegalStateException("alert lookup failed")
        viewModel.onPhotoRemoved("fake://1")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(R.string.edit_pet_alert_photos_error, viewModel.uiState.value.errorMessage)
        assertEquals(0, photos.deleteCalls)
      }

  @Test
  fun save_whenPhotoIsRemovedClearsTheUrlAndDeletesThePhoto() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("firestore://photos/pet-1"))
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoRemoved("firestore://photos/pet-1")

        viewModel.save()
        advanceUntilIdle()

        assertNull(localPetRepository.getPet(pet.id).getOrThrow().photoUrl)
        assertEquals(listOf(pet.ownerId to pet.photoUrl), photos.deletedPhotos)
        assertTrue(viewModel.uiState.value.saved)
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun save_whenPhotoDeletionFailsShowsErrorAndRetriesOnTheNextSave() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("firestore://photos/pet-1"))
        val viewModel = loadedViewModel(pet)
        photos.deleteFailure = IllegalStateException("delete failed")
        viewModel.onPhotoRemoved("firestore://photos/pet-1")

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
  fun save_coverRemoved_deletesOnlyItAndTheNextPhotoBecomesTheCover() =
      runTest(testDispatcher) {
        val pet = pet().copy(photoUrls = listOf("fake://cover", "fake://2", "fake://3"))
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoRemoved("fake://cover")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(
            listOf("fake://2", "fake://3"),
            localPetRepository.getPet(pet.id).getOrThrow().photoUrls,
        )
        assertEquals(listOf(pet.ownerId to "fake://cover"), photos.deletedPhotos)
        assertEquals(listOf("fake://2", "fake://3"), viewModel.uiState.value.photoUris)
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
        val pet = pet().copy(photoUrls = listOf("firestore://photos/pet-1"))
        val viewModel = loadedViewModel(pet)
        petRepository.updateFailure = IllegalStateException("update failed")
        viewModel.onPhotoRemoved("firestore://photos/pet-1")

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
        viewModel.onPhotoAdded("content://photos/new")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertEquals(0, petRepository.updateCalls)
        assertEquals(R.string.edit_pet_photo_upload_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.saving)
      }

  // #687: a refused photo says why, so the user can pick another one

  @Test
  fun save_withARefusedPhoto_doesNotUpdateThePet_andShowsTheReason() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet)
        viewModel.onPhotoAdded("content://photos/new")
        val refusals =
            mapOf(
                PhotoTooSmallException("content://photos/new", 40, 40) to R.string.photo_too_small,
                PhotoTooNarrowException("content://photos/new", 4000, 200) to
                    R.string.photo_too_narrow,
                NotAnImageException("content://photos/new") to R.string.photo_not_an_image,
            )

        refusals.forEach { (refusal, message) ->
          photoRepository.failure = refusal
          viewModel.save()
          advanceUntilIdle()

          assertEquals(message, viewModel.uiState.value.errorMessage)
          assertFalse(viewModel.uiState.value.saving)
        }
        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())
        assertEquals(0, petRepository.updateCalls)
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

  @Test
  fun offline_deleteIsDisabledWithReasonAndDeletesNothing_butSaveStillWorks() =
      runTest(testDispatcher) {
        val pet = pet()
        val viewModel = loadedViewModel(pet, FakeNetworkMonitor(online = false))

        assertFalse(viewModel.uiState.value.canDelete)
        assertEquals(R.string.edit_pet_delete_offline, viewModel.uiState.value.deleteOfflineReason)

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(0, petRepository.deleteCalls)
        assertFalse(viewModel.uiState.value.deleted)
        assertFalse(viewModel.uiState.value.saving)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(pet, localPetRepository.getPet(pet.id).getOrThrow())

        // Saving is a plain write, sent once the network is back: it stays possible
        viewModel.onNameChanged("Max")
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals("Max", localPetRepository.getPet(pet.id).getOrThrow().name)
      }

  @Test
  fun backOnline_deleteWorks_withoutANewViewModel() =
      runTest(testDispatcher) {
        val pet = pet()
        val network = FakeNetworkMonitor(online = false)
        val viewModel = loadedViewModel(pet, network)

        network.online = true
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canDelete)
        assertNull(viewModel.uiState.value.deleteOfflineReason)
        viewModel.delete()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.deleted)
        assertTrue(localPetRepository.getPet(pet.id).isFailure)
      }

  @Test
  fun deleteOfflineReason_onlyWhenThereIsAPetToDelete() {
    val loaded = EditPetUiState(isLoading = false, isOffline = true)

    assertEquals(R.string.edit_pet_delete_offline, loaded.deleteOfflineReason)
    assertNull(loaded.copy(isOffline = false).deleteOfflineReason)
    assertNull(loaded.copy(isLoading = true).deleteOfflineReason)
    assertNull(loaded.copy(loadFailed = true).deleteOfflineReason)
    assertNull(loaded.copy(deleted = true).deleteOfflineReason)
    assertTrue(loaded.copy(isOffline = false).canDelete)
    assertFalse(loaded.copy(isOffline = false, saving = true).canDelete)
  }

  // Text cleaning (#684): a name must have something visible, and is saved without hidden
  // characters
  @Test
  fun invisibleName_cannotBeSaved() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onNameChanged("\u3164\u200B")
        assertFalse(viewModel.uiState.value.canSave)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, petRepository.updateCalls)
        assertEquals("Buddy", petRepository.getPet("pet-1").getOrThrow().name)
      }

  @Test
  fun save_savesTheTextCleaned() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onNameChanged("Rex\u202E\n")
        viewModel.onBreedChanged(" Lab\nrador ")
        viewModel.onDescriptionChanged("Friendly\uFEFF\r\nWears a red collar")
        viewModel.onAllergiesChanged(listOf("\u200B", " Beef\t"))
        viewModel.save()
        advanceUntilIdle()

        val saved = petRepository.getPet("pet-1").getOrThrow()
        assertEquals("Rex", saved.name)
        assertEquals("Lab rador", saved.breed)
        assertEquals("Friendly\nWears a red collar", saved.note)
        assertEquals(listOf("Beef"), saved.allergies)
      }

  @Test
  fun onNameChanged_atTheLimit_neverKeepsHalfAnEmoji() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(pet())

        viewModel.onNameChanged("n".repeat(Pet.MAX_NAME_LENGTH - 1) + "\uD83D\uDC15")

        assertEquals("n".repeat(Pet.MAX_NAME_LENGTH - 1), viewModel.uiState.value.name)
      }

  private suspend fun TestScope.loadedViewModel(
      pet: Pet,
      network: FakeNetworkMonitor? = null,
  ): EditPetViewModel {
    localPetRepository.addPet(pet).getOrThrow()
    val viewModel = EditPetViewModel(pet.id, petRepository, alerts, photos, network) { nowMillis }
    advanceUntilIdle()
    return viewModel
  }

  private suspend fun publishClosedAlert(petId: String, photoUrls: List<String>) {
    alertRepository
        .publishAlert(
            alert(petId)
                .copy(
                    id = "closed-$petId",
                    status = AlertStatus.CLOSED,
                    closedAtMillis = 2L,
                    petPhotoUrls = photoUrls,
                )
        )
        .getOrThrow()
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

  /**
   * Records the photos added and deleted. Adding one of [failingUris] fails, and so do all the
   * deletions with [deleteFailure].
   */
  private class RecordingPhotoRepository(
      private val delegate: PhotoRepository,
      private val steps: MutableList<String>,
  ) : PhotoRepository by delegate {
    val failingUris = mutableSetOf<String>()
    val addedUris = mutableListOf<String>()
    var deleteFailure: Throwable? = null
    val deletedPhotos = mutableListOf<Pair<String, String>>()
    var deleteCalls = 0

    override suspend fun addPetPhoto(
        ownerId: String,
        petId: String,
        localUri: String,
    ): Result<String> {
      steps += "upload"
      addedUris += localUri
      if (localUri in failingUris) return Result.failure(IllegalStateException("upload failed"))
      return delegate.addPetPhoto(ownerId, petId, localUri)
    }

    override suspend fun deletePetPhoto(ownerId: String, photoUrl: String): Result<Unit> {
      steps += "delete photo"
      deleteCalls++
      deleteFailure?.let {
        return Result.failure(it)
      }
      deletedPhotos += ownerId to photoUrl
      return delegate.deletePetPhoto(ownerId, photoUrl)
    }
  }

  /**
   * Updating the photos of an alert fails with [updatePhotosFailure], listing the owner's alerts
   * with [myAlertsFailure].
   */
  private class RecordingAlertRepository(
      private val delegate: AlertRepository,
      private val steps: MutableList<String>,
  ) : AlertRepository by delegate {
    var updatePhotosFailure: Throwable? = null
    var myAlertsFailure: Throwable? = null

    override suspend fun getMyAlerts(ownerId: String): Result<List<Alert>> =
        myAlertsFailure?.let { Result.failure(it) } ?: delegate.getMyAlerts(ownerId)

    override suspend fun updatePetPhotos(alertId: String, photoUrls: List<String>): Result<Unit> {
      steps += "update alert"
      return updatePhotosFailure?.let { Result.failure(it) }
          ?: delegate.updatePetPhotos(alertId, photoUrls)
    }
  }

  private class ConfigurablePetRepository(
      private val delegate: PetRepositoryLocal,
      private val steps: MutableList<String>,
  ) : PetRepository by delegate {
    var updateFailure: Throwable? = null
    var deleteFailure: Throwable? = null
    var updateCalls = 0
    var deleteCalls = 0
    /** The `original` of the last update: the pet the save started from. */
    var lastOriginal: Pet? = null

    override suspend fun updatePet(original: Pet, updated: Pet): Result<Unit> {
      steps += "update pet"
      updateCalls++
      lastOriginal = original
      return updateFailure?.let { Result.failure(it) } ?: delegate.updatePet(original, updated)
    }

    override suspend fun deletePet(id: String): Result<Unit> {
      deleteCalls++
      return deleteFailure?.let { Result.failure(it) } ?: delegate.deletePet(id)
    }
  }
}
