// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import com.android.spotted.R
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
import com.android.spotted.model.auth.User
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.ui.components.PetDetailsInput
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Mid-June 2035: a year far from the real one, so the tests fail if the ViewModel reads the system
 * clock instead of `now`. Mid-June is also far from New Year in any time zone.
 */
private val MID_2035 = Instant.parse("2035-06-15T12:00:00Z").toEpochMilli()

@OptIn(ExperimentalCoroutinesApi::class)
class AddPetsViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val user = User(uid = "owner-1", email = "jamie@example.com")
  private lateinit var petRepository: PetRepositoryLocal
  private lateinit var photoRepository: FakePhotoRepository
  private lateinit var viewModel: AddPetsViewModel

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    petRepository = PetRepositoryLocal()
    photoRepository = FakePhotoRepository()
    viewModel = AddPetsViewModel(user, petRepository, photoRepository, now = { MID_2035 })
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun initialState_isEmptyAndCannotSave() {
    val state = viewModel.uiState.value

    assertEquals(AddPetsUiState(), state)
    assertFalse(state.canSave)
    assertFalse(state.hasFormInput)
  }

  @Test
  fun fieldChanges_areReflectedInState() {
    viewModel.onNameChanged("Milo")
    viewModel.onSpeciesChanged(Species.CAT)
    viewModel.onBreedChanged("Tabby")
    viewModel.onPhotoAdded("content://photos/1")
    viewModel.onDescriptionChanged("Orange, white paws")
    viewModel.onAllergiesChanged(listOf("Chicken"))
    viewModel.onBehaviorToggled(Behavior.FEARFUL_OF_STRANGERS)

    val state = viewModel.uiState.value
    assertEquals("Milo", state.name)
    assertEquals(Species.CAT, state.species)
    assertEquals("Tabby", state.breed)
    assertEquals(listOf("content://photos/1"), state.photoUris)
    assertEquals("Orange, white paws", state.description)
    assertEquals(listOf("Chicken"), state.allergies)
    assertEquals(setOf(Behavior.FEARFUL_OF_STRANGERS), state.behaviors)
    assertTrue(state.canSave)
  }

  // ---------- The two pages of the form ----------

  @Test
  fun continueToDetails_withACompletePet_opensTheDetailsWithoutSaving() = runTest {
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.continueToDetails()
    advanceUntilIdle()

    assertEquals(AddPetsStep.DETAILS, viewModel.uiState.value.step)
    // Saved only on the details page, so its details are part of the pet
    assertTrue(savedPets().isEmpty())
    assertFalse(viewModel.uiState.value.isDone)
  }

  @Test
  fun continueToDetails_withAnIncompletePet_staysOnTheFirstPage() {
    viewModel.onNameChanged("Rex")

    viewModel.continueToDetails()

    assertEquals(AddPetsStep.BASICS, viewModel.uiState.value.step)
  }

  @Test
  fun continueToDetails_withAnEmptyForm_endsTheStep() {
    viewModel.continueToDetails()

    assertTrue(viewModel.uiState.value.isDone)
    assertEquals(AddPetsStep.BASICS, viewModel.uiState.value.step)
  }

  @Test
  fun backToBasics_showsTheFirstPageWithWhatWasTyped() {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.continueToDetails()
    viewModel.onDetailsChanged(PetDetailsInput(size = PetSize.LARGE))

    viewModel.backToBasics()

    val state = viewModel.uiState.value
    assertEquals(AddPetsStep.BASICS, state.step)
    assertEquals("Rex", state.name)
    assertEquals(PetSize.LARGE, state.details.size)
  }

  @Test
  fun refusedBirthYear_backOnTheFirstPage_canStillContinueToFixIt() {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.continueToDetails()
    viewModel.onBirthYearChanged(1800)
    viewModel.backToBasics()

    viewModel.continueToDetails()

    // The year is fixed on the details page, so it must not lock the first one
    val state = viewModel.uiState.value
    assertEquals(AddPetsStep.DETAILS, state.step)
    assertTrue(state.birthYearError != null)
  }

  @Test
  fun addAnother_fromTheDetails_savesThePetAndStartsTheNextOnTheFirstPage() = runTest {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.continueToDetails()
    viewModel.onDetailsChanged(PetDetailsInput(size = PetSize.LARGE))

    viewModel.savePet()
    advanceUntilIdle()

    assertEquals(PetSize.LARGE, savedPets().single().size)
    assertEquals(AddPetsStep.BASICS, viewModel.uiState.value.step)
  }

  @Test
  fun onDoneHandled_resetsIsDone() {
    viewModel.skip()
    assertTrue(viewModel.uiState.value.isDone)

    viewModel.onDoneHandled()

    assertFalse(viewModel.uiState.value.isDone)
  }

  @Test
  fun onBehaviorToggled_twice_removesBehavior() {
    viewModel.onBehaviorToggled(Behavior.STRESSED_IN_CROWDS)
    viewModel.onBehaviorToggled(Behavior.STRESSED_IN_CROWDS)

    assertTrue(viewModel.uiState.value.behaviors.isEmpty())
  }

  @Test
  fun canSave_isFalseWithBlankName() {
    viewModel.onNameChanged("   ")
    viewModel.onSpeciesChanged(Species.DOG)

    assertFalse(viewModel.uiState.value.canSave)
  }

  // Pet limits (#533): the same as the Firestore rules, so a saved pet can always be published
  @Test
  fun inputs_atThePetLimits_areKept() {
    val name = "n".repeat(Pet.MAX_NAME_LENGTH)
    val description = "d".repeat(Pet.MAX_NOTE_LENGTH)
    val allergies = List(Pet.MAX_ALLERGIES) { "allergy $it" }

    viewModel.onNameChanged(name)
    viewModel.onDescriptionChanged(description)
    viewModel.onAllergiesChanged(allergies)

    val state = viewModel.uiState.value
    assertEquals(name, state.name)
    assertEquals(description, state.description)
    assertEquals(allergies, state.allergies)
  }

  @Test
  fun inputs_overThePetLimits_areCut() {
    viewModel.onNameChanged("n".repeat(Pet.MAX_NAME_LENGTH) + "extra")
    viewModel.onDescriptionChanged("d".repeat(Pet.MAX_NOTE_LENGTH) + "extra")
    viewModel.onAllergiesChanged(List(Pet.MAX_ALLERGIES + 1) { "allergy $it" })

    val state = viewModel.uiState.value
    assertEquals("n".repeat(Pet.MAX_NAME_LENGTH), state.name)
    assertEquals("d".repeat(Pet.MAX_NOTE_LENGTH), state.description)
    assertEquals(List(Pet.MAX_ALLERGIES) { "allergy $it" }, state.allergies)
  }

  @Test
  fun savePet_withAPastedNameOverTheLimit_savesItCut() =
      runTest(testDispatcher) {
        fillForm("n".repeat(Pet.MAX_NAME_LENGTH + 20), Species.DOG)

        viewModel.savePet()
        advanceUntilIdle()

        assertEquals(listOf("n".repeat(Pet.MAX_NAME_LENGTH)), savedPets().map { it.name })
      }

  @Test
  fun canSave_isFalseWithoutSpecies() {
    viewModel.onNameChanged("Rex")

    assertFalse(viewModel.uiState.value.canSave)
  }

  @Test
  fun canFinish_isTrueWithEmptyForm() {
    assertTrue(viewModel.uiState.value.canFinish)
  }

  @Test
  fun canFinish_isFalseWithIncompleteForm() {
    viewModel.onDescriptionChanged("Brown dog")

    assertFalse(viewModel.uiState.value.canFinish)
  }

  @Test
  fun canFinish_isTrueWithCompleteForm() {
    fillForm(name = "Rex", species = Species.DOG)

    assertTrue(viewModel.uiState.value.canFinish)
  }

  @Test
  fun savePet_withoutSpecies_savesNothing() = runTest {
    viewModel.onNameChanged("Rex")

    viewModel.savePet()
    advanceUntilIdle()

    assertTrue(savedPets().isEmpty())
    assertFalse(viewModel.uiState.value.isSaving)
    assertNull(viewModel.uiState.value.errorMessage)
  }

  @Test
  fun savePet_savesPetForUserAndClearsForm() = runTest {
    fillForm(name = "  Rex  ", species = Species.DOG)
    viewModel.onBreedChanged(" Labrador ")
    viewModel.onDescriptionChanged("Brown, red collar ")
    viewModel.onAllergiesChanged(listOf("Chicken", "Pollen"))
    viewModel.onBehaviorToggled(Behavior.STRESSED_IN_CROWDS)
    viewModel.onBehaviorToggled(Behavior.FEARFUL_OF_STRANGERS)

    viewModel.savePet()
    advanceUntilIdle()

    val saved = savedPets().single()
    assertEquals(user.uid, saved.ownerId)
    assertEquals("Rex", saved.name)
    assertEquals(Species.DOG, saved.species)
    assertEquals("Labrador", saved.breed)
    assertEquals("Brown, red collar", saved.note)
    assertEquals(listOf("Chicken", "Pollen"), saved.allergies)
    assertEquals(
        setOf(Behavior.STRESSED_IN_CROWDS, Behavior.FEARFUL_OF_STRANGERS),
        saved.behaviors,
    )
    assertNull(saved.photoUrl)
    val state = viewModel.uiState.value
    assertEquals(listOf(saved), state.addedPets)
    assertFalse(state.hasFormInput)
    assertFalse(state.isSaving)
    assertFalse(state.isDone)
  }

  @Test
  fun savePet_severalTimes_addsSeveralPets() = runTest {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.savePet()
    advanceUntilIdle()
    fillForm(name = "Milo", species = Species.CAT)
    viewModel.savePet()
    advanceUntilIdle()

    assertEquals(listOf("Rex", "Milo"), viewModel.uiState.value.addedPets.map(Pet::name))
    assertEquals(2, savedPets().size)
  }

  @Test
  fun savePet_withPhoto_uploadsPhotoAndStoresItsUrl() = runTest {
    fillForm(name = "Milo", species = Species.CAT)
    viewModel.onPhotoAdded("content://photos/milo")

    viewModel.savePet()
    advanceUntilIdle()

    val saved = savedPets().single()
    val photoUrl = saved.photoUrl
    assertNotNull(photoUrl)
    assertEquals("content://photos/milo", photoRepository.uploadedPhotos[photoUrl])
    assertTrue(photoUrl.orEmpty().contains("${user.uid}/${saved.id}"))
  }

  @Test
  fun savePet_whenPhotoUploadFails_savesThePetWithoutPhotoAndSaysSo() = runTest {
    photoRepository.failure = IllegalStateException("Object does not exist at location")
    fillForm(name = "Milo", species = Species.CAT)
    viewModel.onPhotoAdded("content://photos/milo")

    viewModel.savePet()
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_photo_upload_error),
        state.errorMessage,
    )
    assertFalse(state.isSaving)
    val saved = savedPets().single()
    assertEquals("Milo", saved.name)
    assertNull(saved.photoUrl)
  }

  // #687: a refused photo says why; the pet is still saved without it
  @Test
  fun savePet_withARefusedPhoto_savesThePetWithoutIt_andShowsTheReason() = runTest {
    photoRepository.failure = PhotoTooNarrowException("content://photos/milo", 4000, 200)
    fillForm(name = "Milo", species = Species.CAT)
    viewModel.onPhotoAdded("content://photos/milo")

    viewModel.savePet()
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.photo_too_narrow),
        state.errorMessage,
    )
    assertFalse(state.isSaving)
    assertNull(savedPets().single().photoUrl)
  }

  @Test
  fun onPhotoAdded_keepsTheOrderIgnoresDuplicatesAndStopsAtTheLimit() {

    val uris = List(Pet.MAX_PHOTOS) { "content://photos/$it" }

    uris.forEach(viewModel::onPhotoAdded)
    assertFalse(viewModel.uiState.value.canAddPhoto)
    viewModel.onPhotoAdded("content://photos/extra")
    assertEquals(uris, viewModel.uiState.value.photoUris)

    viewModel.onPhotoRemoved(uris.last())
    assertTrue(viewModel.uiState.value.canAddPhoto)
    viewModel.onPhotoAdded(uris.first())
    assertEquals(uris.dropLast(1), viewModel.uiState.value.photoUris)
  }

  @Test
  fun onPhotoRemoved_cover_makesTheNextPhotoTheCoverOfTheSavedPet() = runTest {
    fillForm(name = "Milo", species = Species.CAT)
    listOf("a", "b", "c").forEach(viewModel::onPhotoAdded)
    viewModel.onPhotoRemoved("a")

    viewModel.savePet()
    advanceUntilIdle()

    assertEquals(listOf("b", "c"), savedPets().single().uploadedUris())
  }

  @Test
  fun hasFormInput_withOnlyAPhoto_isTrueUntilItIsRemoved() {
    viewModel.onPhotoAdded("a")
    assertTrue(viewModel.uiState.value.hasFormInput)

    viewModel.onPhotoRemoved("a")
    assertFalse(viewModel.uiState.value.hasFormInput)
  }

  @Test
  fun savePet_whenOneUploadFails_savesTheOtherPhotosInOrderAndSaysSo() = runTest {
    val photos = RecordingPhotoRepository(photoRepository, failingUri = "b")
    viewModel = AddPetsViewModel(user, petRepository, photos, now = { MID_2035 })
    fillForm(name = "Milo", species = Species.CAT)
    listOf("a", "b", "c").forEach(viewModel::onPhotoAdded)

    viewModel.savePet()
    advanceUntilIdle()

    assertEquals(listOf("a", "c"), savedPets().single().uploadedUris())
    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_photo_upload_error),
        viewModel.uiState.value.errorMessage,
    )
  }

  @Test
  fun savePet_afterAFailedSave_reusesUploadedPhotosAndDeletesTheRemovedOne() = runTest {
    val photos = RecordingPhotoRepository(photoRepository)
    val pets = FailingOncePetRepository(petRepository)
    viewModel = AddPetsViewModel(user, pets, photos, now = { MID_2035 })
    fillForm(name = "Milo", species = Species.CAT)
    listOf("a", "b").forEach(viewModel::onPhotoAdded)
    viewModel.savePet()
    advanceUntilIdle()
    assertEquals(listOf("a", "b"), viewModel.uiState.value.photoUris)

    viewModel.onPhotoRemoved("a")
    viewModel.savePet()
    advanceUntilIdle()

    assertEquals(listOf("a", "b"), photos.addedUris)
    val saved = savedPets().single()
    assertEquals(listOf("b"), saved.uploadedUris())
    assertTrue(saved.photoUrl.orEmpty().contains("${user.uid}/${saved.id}"))
    assertEquals(listOf("b"), photoRepository.uploadedPhotos.values.toList())
  }

  @Test
  fun savePet_samePhotoForTheNextPet_uploadsItAgainForThatPet() = runTest {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.onPhotoAdded("a")
    viewModel.savePet()
    advanceUntilIdle()
    assertTrue(viewModel.uiState.value.photoUris.isEmpty())
    fillForm(name = "Milo", species = Species.CAT)
    viewModel.onPhotoAdded("a")
    viewModel.savePet()
    advanceUntilIdle()

    assertEquals(2, savedPets().mapNotNull { it.photoUrl }.toSet().size)
    savedPets().forEach { assertTrue(it.photoUrl.orEmpty().contains("${user.uid}/${it.id}")) }
  }

  /** The URIs on the device that the saved photos were uploaded from. */
  private fun Pet.uploadedUris() = photoUrls.map { photoRepository.uploadedPhotos[it] }

  /**
   * Records the photos added and deleted; adding [failingUri] fails. While [deleteGate] is set,
   * each deletion waits for it.
   */
  private class RecordingPhotoRepository(
      private val delegate: PhotoRepository,
      private val failingUri: String? = null,
  ) : PhotoRepository by delegate {
    val addedUris = mutableListOf<String>()
    val deletedUrls = mutableListOf<String>()
    var deleteGate: CompletableDeferred<Unit>? = null

    override suspend fun deletePetPhoto(ownerId: String, photoUrl: String): Result<Unit> {
      deleteGate?.await()
      deletedUrls += photoUrl
      return delegate.deletePetPhoto(ownerId, photoUrl)
    }

    override suspend fun addPetPhoto(
        ownerId: String,
        petId: String,
        localUri: String,
    ): Result<String> {
      addedUris += localUri
      if (localUri == failingUri) return Result.failure(IllegalStateException("upload failed"))
      return delegate.addPetPhoto(ownerId, petId, localUri)
    }
  }

  /** The [failingAdd]-th pet added (the first by default) fails, the others are saved. */
  private class FailingOncePetRepository(
      private val delegate: PetRepository,
      private val failingAdd: Int = 1,
  ) : PetRepository by delegate {
    private var adds = 0

    override suspend fun addPet(pet: Pet): Result<Unit> {
      adds++
      if (adds != failingAdd) return delegate.addPet(pet)
      return Result.failure(IllegalStateException("Denied"))
    }
  }

  /** A save of Milo with photos [uris] fails after uploading them. Returns the photo repository. */
  private suspend fun TestScope.failedSaveWithPhotos(
      vararg uris: String,
      pets: PetRepository = FailingOncePetRepository(petRepository),
  ): RecordingPhotoRepository {
    val photos = RecordingPhotoRepository(photoRepository)
    viewModel = AddPetsViewModel(user, pets, photos, now = { MID_2035 })
    fillForm(name = "Milo", species = Species.CAT)
    uris.forEach(viewModel::onPhotoAdded)
    viewModel.savePet()
    advanceUntilIdle()
    assertEquals(uris.size, photoRepository.uploadedPhotos.size)
    assertTrue(savedPets().isEmpty())
    return photos
  }

  @Test
  fun skip_afterAFailedSave_deletesTheUploadedPhotosBeforeEndingTheStep() = runTest {
    val photos = failedSaveWithPhotos("a", "b")
    photos.deleteGate = CompletableDeferred()

    viewModel.skip()
    runCurrent()
    // The screen closes once the step ends, which would cancel the deletions
    assertFalse(viewModel.uiState.value.isDone)
    assertTrue(viewModel.uiState.value.isSaving)
    photos.deleteGate?.complete(Unit)
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isDone)
    assertFalse(viewModel.uiState.value.isSaving)
    assertTrue(photoRepository.uploadedPhotos.isEmpty())
    assertTrue(savedPets().isEmpty())
  }

  @Test
  fun alreadyAddedPet_afterAFailedSave_deletesTheUploadedPhotos() = runTest {
    val photos = RecordingPhotoRepository(photoRepository)
    val pets = FailingOncePetRepository(petRepository, failingAdd = 2)
    viewModel = AddPetsViewModel(user, pets, photos, now = { MID_2035 })
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.savePet()
    advanceUntilIdle()
    fillForm(name = "Milo", species = Species.CAT)
    viewModel.onPhotoAdded("a")
    viewModel.savePet()
    advanceUntilIdle()
    val uploaded = photoRepository.uploadedPhotos.keys.single()

    // Back to Rex, already added: it isn't saved again, and Milo's photo has no pet
    fillForm(name = "rex", species = Species.DOG)
    viewModel.finish()
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isDone)
    assertEquals(listOf("Rex"), savedPets().map { it.name })
    assertEquals(listOf(uploaded), photos.deletedUrls)
    assertTrue(photoRepository.uploadedPhotos.isEmpty())
  }

  @Test
  fun savePet_afterAFailedSave_clearsTheFormBeforeDeletingTheRemovedPhoto() = runTest {
    val photos = failedSaveWithPhotos("a", "b")
    viewModel.onPhotoRemoved("a")
    photos.deleteGate = CompletableDeferred()

    viewModel.savePet()
    runCurrent()

    val state = viewModel.uiState.value
    assertFalse(state.isSaving)
    assertTrue(state.photoUris.isEmpty())
    assertEquals(listOf("Milo"), state.addedPets.map { it.name })
    assertTrue(photos.deletedUrls.isEmpty())
    photos.deleteGate?.complete(Unit)
    advanceUntilIdle()
    assertEquals(1, photos.deletedUrls.size)
    assertEquals(listOf("b"), photoRepository.uploadedPhotos.values.toList())
  }

  @Test
  fun finish_afterAFailedSave_deletesTheRemovedPhotoBeforeEndingTheStep() = runTest {
    val photos = failedSaveWithPhotos("a", "b")
    viewModel.onPhotoRemoved("a")
    photos.deleteGate = CompletableDeferred()

    viewModel.finish()
    runCurrent()
    assertFalse(viewModel.uiState.value.isDone)
    photos.deleteGate?.complete(Unit)
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isDone)
    assertEquals(listOf("b"), photoRepository.uploadedPhotos.values.toList())
    assertEquals(listOf("Milo"), savedPets().map { it.name })
  }

  @Test
  fun photoChanges_whileSaving_areIgnored() = runTest {
    fillForm(name = "Milo", species = Species.CAT)
    viewModel.onPhotoAdded("a")

    viewModel.savePet()
    viewModel.onPhotoAdded("late")
    viewModel.onPhotoRemoved("a")
    assertEquals(listOf("a"), viewModel.uiState.value.photoUris)
    advanceUntilIdle()

    assertEquals(listOf("a"), savedPets().single().uploadedUris())
  }

  @Test
  fun savePet_whenSaveFails_keepsFormAndShowsError() = runTest {
    viewModel = viewModelWithFailingSave(IllegalStateException("Denied"))
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.savePet()
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_save_error),
        state.errorMessage,
    )
    assertEquals("Rex", state.name)
    assertTrue(state.addedPets.isEmpty())
    assertFalse(state.isSaving)
  }

  @Test
  fun savePet_whenFailureHasNoMessage_showsFallbackMessage() = runTest {
    viewModel = viewModelWithFailingSave(RuntimeException())
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.savePet()
    advanceUntilIdle()

    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_save_error),
        viewModel.uiState.value.errorMessage,
    )
  }

  @Test
  fun savePet_doubleTap_savesOnlyOnce() = runTest {
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.savePet()
    viewModel.savePet()
    assertTrue(viewModel.uiState.value.isSaving)
    advanceUntilIdle()

    assertEquals(1, savedPets().size)
  }

  @Test
  fun savePet_whenNotSignedIn_asksToSignInAndSavesNothing() = runTest {
    viewModel = AddPetsViewModel(null, petRepository, photoRepository)
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.savePet()
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertTrue(state.needsSignIn)
    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_not_signed_in),
        state.errorMessage,
    )
    assertFalse(state.isSaving)
    assertTrue(savedPets().isEmpty())
  }

  @Test
  fun editingAfterError_clearsError() = runTest {
    viewModel = viewModelWithFailingSave(IllegalStateException("Denied"))
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.savePet()
    advanceUntilIdle()
    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_save_error),
        viewModel.uiState.value.errorMessage,
    )

    viewModel.onNameChanged("Rex")

    assertNull(viewModel.uiState.value.errorMessage)
  }

  @Test
  fun photoPickerError_showsLocalizedCameraUnavailableMessage() {
    viewModel.onPhotoPickerError()

    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.photo_camera_unavailable),
        viewModel.uiState.value.errorMessage,
    )
  }

  @Test
  fun skip_endsStepWithoutSaving() = runTest {
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.skip()
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isDone)
    assertTrue(savedPets().isEmpty())
  }

  @Test
  fun finish_withEmptyForm_endsStep() {
    viewModel.finish()

    assertTrue(viewModel.uiState.value.isDone)
  }

  @Test
  fun finish_withFilledForm_savesPetThenEndsStep() = runTest {
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.finish()
    assertFalse(viewModel.uiState.value.isDone)
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertTrue(state.isDone)
    assertEquals(listOf("Rex"), state.addedPets.map(Pet::name))
  }

  @Test
  fun finish_withIncompleteForm_staysAndSavesNothing() = runTest {
    viewModel.onDescriptionChanged("Brown dog")

    viewModel.finish()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isDone)
    assertTrue(savedPets().isEmpty())
  }

  @Test
  fun finish_withRefusedBirthYear_staysAndSavesNothing() = runTest {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.onBirthYearChanged(2036)
    assertFalse(viewModel.uiState.value.canFinish)

    viewModel.finish()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isDone)
    assertTrue(savedPets().isEmpty())
  }

  @Test
  fun finish_whenSaveFails_staysOnStep() = runTest {
    viewModel = viewModelWithFailingSave(IllegalStateException("Denied"))
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.finish()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isDone)
    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_save_error),
        viewModel.uiState.value.errorMessage,
    )
  }

  @Test
  fun newFieldChanges_areReflectedInState() {
    viewModel.onBirthYearChanged(2021)
    viewModel.onBreedIdChanged("beagle")
    val details =
        PetDetailsInput(
            sex = Sex.FEMALE,
            neutered = Neutered.YES,
            size = PetSize.MEDIUM,
            lifestyle = Lifestyle.INDOOR_AND_OUTDOOR,
            microchipped = Microchipped.NO,
        )
    viewModel.onDetailsChanged(details)

    val state = viewModel.uiState.value
    assertEquals(2021, state.birthYear)
    assertNull(state.birthYearError)
    assertEquals("beagle", state.breedId)
    assertEquals(details, state.details)
  }

  @Test
  fun eachNewField_countsAsFormInput_andBlocksFinishWithoutNameAndSpecies() {
    val setters: List<AddPetsViewModel.() -> Unit> =
        listOf(
            { onBirthYearChanged(2021) },
            { onBreedIdChanged("beagle") },
            { onDetailsChanged(PetDetailsInput(sex = Sex.MALE)) },
            { onDetailsChanged(PetDetailsInput(neutered = Neutered.NO)) },
            { onDetailsChanged(PetDetailsInput(size = PetSize.LARGE)) },
            { onDetailsChanged(PetDetailsInput(lifestyle = Lifestyle.OUTDOOR_ONLY)) },
            { onDetailsChanged(PetDetailsInput(microchipped = Microchipped.YES)) },
        )
    setters.forEach { set ->
      val fresh = AddPetsViewModel(user, petRepository, photoRepository, now = { MID_2035 })
      fresh.set()
      assertTrue(fresh.uiState.value.hasFormInput)
      // Started but without a name and species: the step can't end without losing it
      assertFalse(fresh.uiState.value.canFinish)
    }
  }

  @Test
  fun savePet_sendsTheNewFieldsAndClearsThem() = runTest {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.onBirthYearChanged(2021)
    viewModel.onBreedIdChanged("beagle")
    viewModel.onDetailsChanged(
        PetDetailsInput(
            sex = Sex.MALE,
            neutered = Neutered.YES,
            size = PetSize.LARGE,
            lifestyle = Lifestyle.INDOOR_ONLY,
            microchipped = Microchipped.YES,
        )
    )

    viewModel.savePet()
    advanceUntilIdle()

    val saved = savedPets().single()
    assertEquals(2021, saved.birthYear)
    assertEquals("beagle", saved.breedId)
    assertEquals(Sex.MALE, saved.sex)
    assertEquals(Neutered.YES, saved.neutered)
    assertEquals(PetSize.LARGE, saved.size)
    assertEquals(Lifestyle.INDOOR_ONLY, saved.lifestyle)
    assertEquals(Microchipped.YES, saved.microchipped)
    val state = viewModel.uiState.value
    assertNull(state.birthYear)
    assertNull(state.breedId)
    assertEquals(PetDetailsInput(), state.details)
    assertFalse(state.hasFormInput)
  }

  @Test
  fun savePet_withNoneOfTheNewFields_savesThemAsUnknown() = runTest {
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.savePet()
    advanceUntilIdle()

    val saved = savedPets().single()
    assertNull(saved.birthYear)
    assertNull(saved.breedId)
    assertEquals(Sex.UNKNOWN, saved.sex)
    assertEquals(Neutered.UNKNOWN, saved.neutered)
    assertEquals(PetSize.UNKNOWN, saved.size)
    assertEquals(Lifestyle.UNKNOWN, saved.lifestyle)
    assertEquals(Microchipped.UNKNOWN, saved.microchipped)
  }

  @Test
  fun birthYear_inTheFuture_isRefusedAndBlocksSaving() = runTest {
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.onBirthYearChanged(2036)

    val state = viewModel.uiState.value
    assertEquals(2036, state.birthYear)
    assertEquals(
        AddPetsMessage.Resource(
            com.android.spotted.R.string.add_pets_birth_year_invalid,
            listOf(MIN_BIRTH_YEAR, 2035),
        ),
        state.birthYearError,
    )
    assertFalse(state.canSave)

    viewModel.savePet()
    advanceUntilIdle()
    assertTrue(savedPets().isEmpty())
  }

  @Test
  fun birthYear_beforeTheMinimum_isRefused() {
    fillForm(name = "Rex", species = Species.DOG)

    viewModel.onBirthYearChanged(MIN_BIRTH_YEAR - 1)

    assertNotNull(viewModel.uiState.value.birthYearError)
    assertFalse(viewModel.uiState.value.canSave)
  }

  @Test
  fun birthYear_atTheBounds_isAccepted() {
    viewModel.onBirthYearChanged(MIN_BIRTH_YEAR)
    assertNull(viewModel.uiState.value.birthYearError)

    viewModel.onBirthYearChanged(2035)
    assertNull(viewModel.uiState.value.birthYearError)
  }

  @Test
  fun birthYear_fixedOrCleared_removesTheErrorAndAllowsSaving() {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.onBirthYearChanged(2040)
    assertFalse(viewModel.uiState.value.canSave)

    viewModel.onBirthYearChanged(2020)
    assertNull(viewModel.uiState.value.birthYearError)
    assertTrue(viewModel.uiState.value.canSave)

    viewModel.onBirthYearChanged(2040)
    viewModel.onBirthYearChanged(null)
    assertNull(viewModel.uiState.value.birthYear)
    assertNull(viewModel.uiState.value.birthYearError)
    assertTrue(viewModel.uiState.value.canSave)
  }

  @Test
  fun changingTheSpecies_clearsBreed_sameSpeciesKeepsIt() {
    viewModel.onSpeciesChanged(Species.DOG)
    viewModel.onBreedIdChanged("beagle")

    viewModel.onSpeciesChanged(Species.DOG)
    assertEquals("beagle", viewModel.uiState.value.breedId)

    viewModel.onSpeciesChanged(Species.CAT)
    assertNull(viewModel.uiState.value.breedId)
  }

  private fun fillForm(name: String, species: Species) {
    viewModel.onNameChanged(name)
    viewModel.onSpeciesChanged(species)
  }

  // Text cleaning (#684): a name must have something visible, and is saved without hidden
  // characters
  @Test
  fun invisibleName_isMissing_andNothingIsSaved() =
      runTest(testDispatcher) {
        viewModel.onNameChanged("\u200B\u3164\uFEFF")
        viewModel.onSpeciesChanged(Species.CAT)

        val state = viewModel.uiState.value
        assertFalse(state.canSave)
        assertEquals(AddPetsMessage.Resource(R.string.add_pets_missing_name), state.missingField)
        viewModel.savePet()
        advanceUntilIdle()
        assertTrue(savedPets().isEmpty())
      }

  @Test
  fun savePet_savesTheTextCleaned() =
      runTest(testDispatcher) {
        viewModel.onNameChanged(" Mi\u202Elo\n")
        viewModel.onSpeciesChanged(Species.CAT)
        viewModel.onBreedChanged("Tab\tby")
        viewModel.onDescriptionChanged("Shy\u200B\r\nLoves boxes")
        viewModel.onAllergiesChanged(listOf(" Chicken ", "\u200B"))

        viewModel.savePet()
        advanceUntilIdle()

        val pet = savedPets().single()
        assertEquals("Milo", pet.name)
        assertEquals("Tab by", pet.breed)
        assertEquals("Shy\nLoves boxes", pet.note)
        assertEquals(listOf("Chicken"), pet.allergies)
      }

  @Test
  fun onNameChanged_atTheLimit_neverKeepsHalfAnEmoji() {
    viewModel.onNameChanged("a".repeat(Pet.MAX_NAME_LENGTH - 1) + "\uD83D\uDC15")

    assertEquals("a".repeat(Pet.MAX_NAME_LENGTH - 1), viewModel.uiState.value.name)
  }

  private suspend fun savedPets(): List<Pet> = petRepository.getPetsByOwner(user.uid).getOrThrow()

  private fun viewModelWithFailingSave(error: Throwable) =
      AddPetsViewModel(user, FailingPetRepository(error), photoRepository)

  /** A pet repository whose saves always fail, to test error handling. */
  private class FailingPetRepository(private val error: Throwable) :
      PetRepository by PetRepositoryLocal() {
    override suspend fun addPet(pet: Pet): Result<Unit> = Result.failure(error)
  }

  @Test
  fun samePetAddedWithPlusThenSavedAgain_isNotSavedTwice() = runTest {
    fillForm(name = "Rex", species = Species.DOG)
    viewModel.savePet()
    advanceUntilIdle()

    fillForm(name = "rex", species = Species.DOG)
    viewModel.finish()
    advanceUntilIdle()

    assertEquals(1, savedPets().size)
    assertTrue(viewModel.uiState.value.isDone)
  }

  @Test
  fun missingField_asksForTheNameWhenOnlyTheAnimalIsChosen() {
    assertEquals(null, viewModel.uiState.value.missingField)

    viewModel.onSpeciesChanged(Species.CAT)

    assertEquals(
        AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_missing_name),
        viewModel.uiState.value.missingField,
    )
  }

  @Test
  fun missingField_asksForTheAnimalOnceTheNameIsTyped() {
    viewModel.onNameChanged("Milo")
    assertEquals(
        AddPetsMessage.Resource(
            com.android.spotted.R.string.add_pets_missing_species,
            listOf("Milo"),
        ),
        viewModel.uiState.value.missingField,
    )

    viewModel.onSpeciesChanged(Species.CAT)

    assertEquals(null, viewModel.uiState.value.missingField)
  }
}
