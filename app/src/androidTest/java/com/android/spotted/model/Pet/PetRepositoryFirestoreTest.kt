// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.Pet

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.cached
import com.android.spotted.utils.isCached
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PetRepositoryFirestoreTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var photoRepository: PhotoRepositoryFirestore
  private lateinit var repository: PetRepositoryFirestore
  private val rejections = FakeWriteRejectionReporter()
  private val insertedPetIds = mutableListOf<String>()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      photoRepository =
          PhotoRepositoryFirestore(ApplicationProvider.getApplicationContext<Context>(), firestore)
      repository = PetRepositoryFirestore(firestore, photoRepository, rejections)
      Tasks.await(auth.signInAnonymously())
    }
  }

  @After
  fun cleanUp() = runTest {
    withContext(Dispatchers.IO) {
      insertedPetIds.forEach { id ->
        Tasks.await(firestore.collection("pets").document(id).delete())
      }
      auth.signOut()
    }
  }

  @Test
  fun getNewId_returnsDistinctDocumentIds() = runTest {
    val firstId = repository.getNewId()
    val secondId = repository.getNewId()

    assertFalse(firstId.isBlank())
    assertFalse(secondId.isBlank())
    assertFalse(firstId == secondId)
  }

  @Test
  fun addPet_andGetPet_roundTripsAllPetFields() = runTest {
    val pet =
        pet(
            id = repository.getNewId(),
            ownerId = currentUserId(),
            name = "Milo",
            species = Species.CAT,
            breed = "Tabby",
            photoUrls = listOf("https://example.test/1.jpg", "https://example.test/2.jpg"),
            allergies = listOf("Pollen", "Dust"),
            behaviors = setOf(Behavior.FEARFUL_OF_STRANGERS, Behavior.STRESSED_IN_CROWDS),
            note = "Needs a quiet place",
        )
    insertedPetIds += pet.id

    assertTrue(repository.addPet(pet).isSuccess)
    assertEquals(pet, repository.getPet(pet.id).getOrThrow())
  }

  @Test
  fun addPet_andGetPet_roundTripsTheOptionalDetails() = runTest {
    val pet =
        pet(id = repository.getNewId(), ownerId = currentUserId())
            .copy(
                birthYear = 2019,
                breedId = "labrador",
                sex = Sex.FEMALE,
                neutered = Neutered.YES,
                size = PetSize.LARGE,
                lifestyle = Lifestyle.INDOOR_AND_OUTDOOR,
                microchipped = Microchipped.NO,
            )
    insertedPetIds += pet.id

    assertTrue(repository.addPet(pet).isSuccess)
    assertEquals(pet, repository.getPet(pet.id).getOrThrow())
  }

  @Test
  fun addPet_withoutTheOptionalDetails_readsUnknownAndNull() = runTest {
    val pet = pet(id = repository.getNewId(), ownerId = currentUserId())
    insertedPetIds += pet.id

    assertTrue(repository.addPet(pet).isSuccess)
    val loaded = repository.getPet(pet.id).getOrThrow()

    assertEquals(pet, loaded)
    assertNull(loaded.birthYear)
    assertNull(loaded.breedId)
    assertEquals(Sex.UNKNOWN, loaded.sex)
    assertEquals(Microchipped.UNKNOWN, loaded.microchipped)
  }

  @Test
  fun getPet_whenStoredPetPredatesTheDetails_readsUnknownAndKeepsTheFreeTextBreed() = runTest {
    val id = repository.getNewId()
    insertedPetIds += id
    writeRawPet(id, species = Species.DOG.name, extra = mapOf("breed" to "Golden retriever"))

    val pet = repository.getPet(id).getOrThrow()

    assertEquals("Golden retriever", pet.breed)
    assertNull(pet.birthYear)
    assertNull(pet.breedId)
    assertEquals(Sex.UNKNOWN, pet.sex)
    assertEquals(Neutered.UNKNOWN, pet.neutered)
    assertEquals(PetSize.UNKNOWN, pet.size)
    assertEquals(Lifestyle.UNKNOWN, pet.lifestyle)
    assertEquals(Microchipped.UNKNOWN, pet.microchipped)
  }

  @Test
  fun updatePet_clearsTheBirthYearAndBreedId() = runTest {
    val original =
        pet(id = repository.getNewId(), ownerId = currentUserId())
            .copy(birthYear = 2019, breedId = "labrador", sex = Sex.MALE)
    insertedPetIds += original.id
    repository.addPet(original).getOrThrow()
    val updated = original.copy(birthYear = null, breedId = null, sex = Sex.UNKNOWN)

    assertTrue(repository.updatePet(original, updated).isSuccess)
    assertEquals(updated, repository.getPet(updated.id).getOrThrow())
  }

  @Test
  fun updatePet_updatesAnExistingPet() = runTest {
    val original = pet(id = repository.getNewId(), ownerId = currentUserId())
    insertedPetIds += original.id
    repository.addPet(original).getOrThrow()
    val updated = original.copy(name = "Updated", note = "New note")

    assertTrue(repository.updatePet(original, updated).isSuccess)
    assertEquals(updated, repository.getPet(updated.id).getOrThrow())
  }

  @Test
  fun updatePet_whenPetDoesNotExist_reportsOneRejection() = runTest {
    val missing = pet(id = repository.getNewId(), ownerId = currentUserId())

    // It no longer waits for the server, so the refusal comes later, to the reporter. The rules
    // see no pet to check the owner of, so they refuse it before Firestore can say NOT_FOUND
    assertTrue(repository.updatePet(missing, missing.copy(name = "Updated")).isSuccess)

    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
  }

  @Test
  fun updatePet_withNothingChanged_sendsNothing() = runTest {
    // Even for a missing pet: no write is sent, so the server refuses nothing
    val missing = pet(id = repository.getNewId(), ownerId = currentUserId())

    assertTrue(repository.updatePet(missing, missing.copy()).isSuccess)

    rejections.assertReported(emptyList(), firestore)
  }

  @Test
  fun updatePet_withTwoDifferentPets_failsAtOnce() = runTest {
    val first = pet(id = repository.getNewId(), ownerId = currentUserId())
    val second = first.copy(id = repository.getNewId())

    assertTrue(repository.updatePet(first, second).exceptionOrNull() is IllegalArgumentException)
  }

  // #621: offline, a save returns as soon as the phone has it, instead of waiting for the server

  @Test
  fun addPet_offline_returnsAtOnce_isReadFromTheCache_andReachesTheServerOnReconnect() = runTest {
    val pet = pet(id = repository.getNewId(), ownerId = currentUserId(), name = "Offline")
    insertedPetIds += pet.id

    firestore.whileOffline {
      assertTrue(returnsWithoutWaitingForServer { repository.addPet(pet) }.isSuccess)
      assertEquals("Offline", cached(petDocument(pet.id)).getString("name"))
    }

    firestore.awaitServerAnswers()
    assertEquals("Offline", onServer(petDocument(pet.id)).getString("name"))
    rejections.assertReported(emptyList(), firestore)
  }

  @Test
  fun updatePet_offline_returnsAtOnce_isReadFromTheCache_andReachesTheServerOnReconnect() =
      runTest {
        val original = pet(id = repository.getNewId(), ownerId = currentUserId())
        insertedPetIds += original.id
        repository.addPet(original).getOrThrow()
        firestore.awaitServerAnswers()
        val updated = original.copy(name = "Renamed offline", birthYear = 2020)

        firestore.whileOffline {
          assertTrue(
              returnsWithoutWaitingForServer { repository.updatePet(original, updated) }.isSuccess
          )
          assertEquals(updated, repository.getPet(original.id).getOrThrow())
        }

        firestore.awaitServerAnswers()
        assertEquals("Renamed offline", onServer(petDocument(original.id)).getString("name"))
        rejections.assertReported(emptyList(), firestore)
      }

  @Test
  fun updatePet_ofSomeoneElsesPet_isReportedOnce_andTheCacheGoesBack() = runTest {
    val theirs = pet(id = repository.getNewId(), ownerId = currentUserId(), name = "Theirs")
    repository.addPet(theirs).getOrThrow()
    firestore.awaitServerAnswers()
    // Another user now: the pet can't be deleted by them, it stays in the emulator
    withContext(Dispatchers.IO) {
      auth.signOut()
      Tasks.await(auth.signInAnonymously())
    }

    assertTrue(repository.updatePet(theirs, theirs.copy(name = "Stolen")).isSuccess)

    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertEquals("Theirs", cached(petDocument(theirs.id)).getString("name"))
  }

  @Test
  fun updatePet_withoutPhotos_clearsTheStoredPhotos() = runTest {
    val original =
        pet(
            id = repository.getNewId(),
            ownerId = currentUserId(),
            photoUrls = listOf("fake://1", "fake://2"),
        )
    insertedPetIds += original.id
    repository.addPet(original).getOrThrow()

    assertTrue(repository.updatePet(original, original.copy(photoUrls = emptyList())).isSuccess)
    assertTrue(repository.getPet(original.id).getOrThrow().photoUrls.isEmpty())
  }

  @Test
  fun deletePet_withSeveralPhotos_removesTheDocumentAndAllItsPhotos() = runTest {
    val petId = repository.getNewId()
    val photoIds = listOf(petId, "${petId}_second")
    val pet =
        pet(
            id = petId,
            ownerId = currentUserId(),
            photoUrls = photoIds.map(PhotoRepositoryFirestore::photoUrl),
        )
    insertedPetIds += pet.id
    repository.addPet(pet).getOrThrow()
    val photos = firestore.collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION)
    withContext(Dispatchers.IO) {
      photoIds.forEach { id ->
        Tasks.await(
            photos
                .document(id)
                .set(mapOf("ownerId" to pet.ownerId, "contentType" to "image/jpeg", "data" to ""))
        )
      }
    }

    assertTrue(repository.deletePet(pet.id).isSuccess)
    insertedPetIds.remove(pet.id)
    assertFalse(repository.getPetsByOwner(pet.ownerId).getOrThrow().any { it.id == pet.id })
    withContext(Dispatchers.IO) {
      photoIds.forEach { id -> assertFalse(id, Tasks.await(photos.document(id).get()).exists()) }
    }
  }

  @Test
  fun deletePet_whileItsAlertIsOpen_isRefusedByTheRules() = runTest {
    // #624: a pet reported missing can't be deleted, even if the app's own check is skipped
    val petId = repository.getNewId()
    val photoIds = listOf(petId, "${petId}_second")
    val pet =
        pet(
            id = petId,
            ownerId = currentUserId(),
            photoUrls = photoIds.map(PhotoRepositoryFirestore::photoUrl),
        )
    insertedPetIds += pet.id
    repository.addPet(pet).getOrThrow()
    val photos = firestore.collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION)
    withContext(Dispatchers.IO) {
      photoIds.forEach { id ->
        Tasks.await(
            photos
                .document(id)
                .set(mapOf("ownerId" to pet.ownerId, "contentType" to "image/jpeg", "data" to ""))
        )
      }
    }
    val alerts = AlertRepositoryFirestore(firestore)
    val alert = alertFor(pet, alerts.getNewId())
    alerts.publishAlert(alert).getOrThrow()
    firestore.awaitServerAnswers()
    try {
      assertTrue(repository.deletePet(pet.id).isFailure)
      assertTrue(onServer(firestore.collection("pets").document(pet.id)).exists())
      // The alert copied the photos' URLs: finders must still see them
      photoIds.forEach { id -> assertTrue(id, onServer(photos.document(id)).exists()) }
    } finally {
      withContext(Dispatchers.IO) { photoIds.forEach { Tasks.await(photos.document(it).delete()) } }
      // The alert first, then its lock, so cleanUp can delete the pet
      withContext(Dispatchers.IO) {
        Tasks.await(firestore.collection("alerts").document(alert.id).delete())
        Tasks.await(firestore.collection("openPetAlerts").document(pet.id).delete())
      }
    }
  }

  @Test
  fun deletePet_onceItsAlertIsClosed_deletesIt() = runTest {
    // #624: the pet is home, so it can be deleted; its alert stays in the owner's history
    val pet = pet(id = repository.getNewId(), ownerId = currentUserId())
    insertedPetIds += pet.id
    repository.addPet(pet).getOrThrow()
    val alerts = AlertRepositoryFirestore(firestore, now = { 5_000L })
    val alert = alertFor(pet, alerts.getNewId())
    alerts.publishAlert(alert).getOrThrow()
    alerts.closeAlert(alert.id).getOrThrow()
    firestore.awaitServerAnswers()
    try {
      assertTrue(repository.deletePet(pet.id).isSuccess)
      assertFalse(onServer(firestore.collection("pets").document(pet.id)).exists())
      insertedPetIds -= pet.id
    } finally {
      withContext(Dispatchers.IO) {
        Tasks.await(firestore.collection("alerts").document(alert.id).delete())
        Tasks.await(firestore.collection("openPetAlerts").document(pet.id).delete())
      }
    }
  }

  @Test
  fun deletePet_whenPhotoDeletionFails_stillDeletesThePet() = runTest {
    val pet =
        pet(
            id = repository.getNewId(),
            ownerId = currentUserId(),
            photoUrls = listOf("fake://photo"),
        )
    insertedPetIds += pet.id
    repository.addPet(pet).getOrThrow()
    val failingPhotoRepository =
        FakePhotoRepository().apply { failure = IllegalStateException("photo deletion failed") }
    val failingRepository = PetRepositoryFirestore(firestore, failingPhotoRepository)

    val result = failingRepository.deletePet(pet.id)

    // The pet goes first: a photo that can't be deleted is only left unused in storage
    assertTrue(result.isSuccess)
    insertedPetIds.remove(pet.id)
    assertFalse(onServer(firestore.collection("pets").document(pet.id)).exists())
  }

  @Test
  fun deletePet_whenAMiddlePhotoDeletionFails_stillDeletesThePetAndTheOtherPhotos() = runTest {
    val photos = FakePhotoRepository()
    val ownerId = currentUserId()
    val petId = repository.getNewId()
    val urls = List(3) { photos.addPetPhoto(ownerId, petId, "content://photo-$it").getOrThrow() }
    val pet = pet(id = petId, ownerId = ownerId, photoUrls = urls)
    insertedPetIds += pet.id
    repository.addPet(pet).getOrThrow()
    val failingPhotoRepository =
        object : PhotoRepository by photos {
          override suspend fun deletePetPhoto(ownerId: String, photoUrl: String): Result<Unit> =
              if (photoUrl == urls[1]) Result.failure(IllegalStateException("deletion failed"))
              else photos.deletePetPhoto(ownerId, photoUrl)
        }

    val result = PetRepositoryFirestore(firestore, failingPhotoRepository).deletePet(pet.id)

    assertTrue(result.isSuccess)
    insertedPetIds.remove(pet.id)
    assertFalse(onServer(firestore.collection("pets").document(pet.id)).exists())
    // One failure doesn't stop the others: only the failing photo is left
    assertEquals(listOf(urls[1]), urls.filter { it in photos.uploadedPhotos })
  }

  @Test
  fun addPet_whenOwnerDoesNotMatchAuthenticatedUser_reportsOneRejection() = runTest {
    val pet = pet(id = repository.getNewId(), ownerId = "another-owner")

    assertTrue(repository.addPet(pet).isSuccess)

    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertFalse(isCached(petDocument(pet.id)))
  }

  @Test
  fun getPet_whenDocumentIsMissing_returnsFailure() = runTest {
    val result = repository.getPet(repository.getNewId())

    assertTrue(result.isFailure)
  }

  @Test
  fun getPet_whenStoredPetHasUnknownSpeciesAndBehavior_readsOtherAndSkipsTheBehavior() = runTest {
    val id = repository.getNewId()
    insertedPetIds += id
    writeRawPet(
        id,
        species = "UNKNOWN_SPECIES",
        behaviors = listOf(Behavior.FEARFUL_OF_STRANGERS.name, "UNKNOWN_BEHAVIOR"),
    )

    val pet = repository.getPet(id).getOrThrow()

    assertEquals(Species.OTHER, pet.species)
    assertEquals(setOf(Behavior.FEARFUL_OF_STRANGERS), pet.behaviors)
  }

  @Test
  fun getPetsByOwner_whenOnePetHasUnknownSpecies_stillReturnsAllPets() = runTest {
    val ownerId = currentUserId()
    val knownPet = pet(id = repository.getNewId(), ownerId = ownerId, name = "Known")
    val unknownId = repository.getNewId()
    insertedPetIds += listOf(knownPet.id, unknownId)
    repository.addPet(knownPet).getOrThrow()
    writeRawPet(unknownId, species = "UNKNOWN_SPECIES")

    val foundPets = repository.getPetsByOwner(ownerId).getOrThrow()

    assertEquals(setOf(knownPet.id, unknownId), foundPets.map { it.id }.toSet())
  }

  /** Writes a pet document directly, bypassing the repository, as another app version could. */
  private suspend fun writeRawPet(
      id: String,
      species: String,
      behaviors: List<String> = emptyList(),
      extra: Map<String, Any> = emptyMap(),
  ) =
      withContext(Dispatchers.IO) {
        Tasks.await(
            firestore
                .collection("pets")
                .document(id)
                .set(
                    mapOf(
                        "ownerId" to currentUserId(),
                        "name" to "Milo",
                        "species" to species,
                        "behaviors" to behaviors,
                    ) + extra
                )
        )
      }

  @Test
  fun getPetsByOwner_returnsOnlyThatOwnersPets() = runTest {
    val ownerId = currentUserId()
    val firstPet = pet(id = repository.getNewId(), ownerId = ownerId, name = "First")
    val secondPet = pet(id = repository.getNewId(), ownerId = ownerId, name = "Second")
    insertedPetIds += listOf(firstPet.id, secondPet.id)

    repository.addPet(firstPet).getOrThrow()
    repository.addPet(secondPet).getOrThrow()

    val foundPets = repository.getPetsByOwner(ownerId).getOrThrow()
    assertEquals(setOf(firstPet, secondPet), foundPets.toSet())
  }

  @Test
  fun getPetsByOwner_whenOwnerHasNoPets_returnsEmptyList() = runTest {
    assertTrue(repository.getPetsByOwner(currentUserId()).getOrThrow().isEmpty())
  }

  @Test
  fun getPetsByOwner_whenRequestingAnotherOwner_returnsFailure() = runTest {
    val result = repository.getPetsByOwner("another-owner")

    assertTrue(result.isFailure)
  }

  private fun petDocument(id: String) = firestore.collection("pets").document(id)

  private fun currentUserId(): String =
      requireNotNull(auth.currentUser) { "Test user was not authenticated" }.uid

  /** An open alert for [pet], as Report missing publishes it. */
  private fun alertFor(pet: Pet, id: String) =
      Alert(
          id = id,
          petId = pet.id,
          ownerId = pet.ownerId,
          lastKnownLocation = Location(latitude = 46.0, longitude = 6.0),
          lostAtMillis = 1_000L,
          petName = pet.name,
          petSpecies = pet.species,
      )

  private fun pet(
      id: String,
      ownerId: String,
      name: String = "Buddy",
      species: Species = Species.DOG,
      breed: String = "",
      photoUrls: List<String> = emptyList(),
      allergies: List<String> = emptyList(),
      behaviors: Set<Behavior> = emptySet(),
      note: String = "",
  ) =
      Pet(
          id = id,
          ownerId = ownerId,
          name = name,
          species = species,
          breed = breed,
          photoUrls = photoUrls,
          allergies = allergies,
          behaviors = behaviors,
          note = note,
      )
}
