// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.data.Pet

import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Lifestyle
import com.android.spotted.model.Pet.Microchipped
import com.android.spotted.model.Pet.Neutered
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.sync.Synced
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * Pets stored in Firestore. [photoRepository] has no default: it must be the backend the app saves
 * pet photos with, or [deletePet] would look for the photos in the wrong place and leave them
 * behind.
 *
 * [addPet] and [updatePet] don't wait for the server (see [startWrite]): they return once the phone
 * has the change, and a refusal goes to [rejections].
 */
class PetRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val photoRepository: PhotoRepository,
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
) : PetRepository {
  private val pets = firestore.collection(PETS_COLLECTION)

  override fun getNewId(): String {
    return pets.document().id
  }

  override suspend fun addPet(pet: Pet): Result<Unit> =
      startWrite(rejections, pets.document(pet.id)) { it.set(PetDocument.from(pet)) }

  override suspend fun updatePet(original: Pet, updated: Pet): Result<Unit> {
    if (original.id != updated.id) {
      return Result.failure(IllegalArgumentException("Both versions must be of the same pet"))
    }
    val changes =
        changedPetFields(original, updated).mapValues { (_, value) -> value ?: FieldValue.delete() }
    // update() refuses an empty map, and there is nothing to send
    if (changes.isEmpty()) return Result.success(Unit)
    return startWrite(rejections, pets.document(updated.id)) { it.update(changes) }
  }

  override suspend fun getPet(id: String): Result<Pet> = firestoreResult {
    withContext(Dispatchers.IO) {
      val snapshot = Tasks.await(pets.document(id).get())
      if (snapshot.exists()) {
        val petDocument =
            snapshot.toObject(PetDocument::class.java)
                ?: throw IllegalStateException("Pet document $id could not be decoded")
        petDocument.toPet(snapshot.id)
      } else {
        throw NoSuchElementException("Pet with id $id was not found")
      }
    }
  }

  override suspend fun getPetsByOwner(ownerId: String): Result<List<Pet>> = firestoreResult {
    withContext(Dispatchers.IO) {
      val snapshots = Tasks.await(pets.whereEqualTo("ownerId", ownerId).get())
      snapshots.documents.map { it.toPet() }
    }
  }

  override fun observePetsByOwner(ownerId: String): Flow<Result<List<Synced<Pet>>>> = callbackFlow {
    // With metadata changes, Firestore also calls back when a change saved on the phone reaches the
    // server: only hasPendingWrites changes then, and the pet stops being "waiting to sync"
    val registration =
        pets.whereEqualTo("ownerId", ownerId).addSnapshotListener(
            Dispatchers.Default.asExecutor(),
            MetadataChanges.INCLUDE,
        ) { snapshots, error ->
          if (error != null) {
            trySend(Result.failure(error))
            close()
          } else if (snapshots != null) {
            trySend(
                runCatching {
                  snapshots.documents.map {
                    Synced(it.toPet(), syncPending = it.metadata.hasPendingWrites())
                  }
                }
            )
          }
        }
    // Runs when the collector is cancelled, so the listener does not leak
    awaitClose { registration.remove() }
  }
      .conflate()

  private fun DocumentSnapshot.toPet(): Pet {
    val petDocument =
        toObject(PetDocument::class.java)
            ?: throw IllegalStateException("Pet document $id could not be decoded")
    return petDocument.toPet(id)
  }

  override suspend fun deletePet(id: String): Result<Unit> = firestoreResult {
    withContext(Dispatchers.IO) {
      val petReference = pets.document(id)
      val snapshot = Tasks.await(petReference.get())
      if (snapshot.exists()) {
        val petDocument =
            snapshot.toObject(PetDocument::class.java)
                ?: throw IllegalStateException("Pet document $id could not be decoded")
        // The cover (the first photo) goes last: if another photo can't be deleted, the pet is kept
        // and its card still shows the cover
        petDocument.photoUrls.asReversed().forEach { url ->
          photoRepository.deletePetPhoto(petDocument.ownerId, url).getOrThrow()
        }
        Tasks.await(petReference.delete())
      }
      Unit
    }
  }

  private suspend fun <T> firestoreResult(action: suspend () -> T): Result<T> =
      try {
        Result.success(action())
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  private class PetDocument {
    var ownerId: String = ""
    var name: String = ""
    var species: String = Species.OTHER.name
    var breed: String = ""
    var photoUrls: List<String> = emptyList()
    var allergies: List<String> = emptyList()
    var behaviors: List<String> = emptyList()
    var note: String = ""
    // Optional details (#388): missing in pets saved before they existed
    var birthYear: Int? = null
    var breedId: String? = null
    var sex: String = Sex.UNKNOWN.name
    var neutered: String = Neutered.UNKNOWN.name
    var size: String = PetSize.UNKNOWN.name
    var lifestyle: String = Lifestyle.UNKNOWN.name
    var microchipped: String = Microchipped.UNKNOWN.name

    // The rules don't check species and behaviors, so a value this version doesn't know (e.g.
    // added by a newer app) is read as OTHER or skipped: it must not hide all of the owner's pets
    fun toPet(id: String): Pet =
        Pet(
            id = id,
            ownerId = ownerId,
            name = name,
            species = Species.entries.firstOrNull { it.name == species } ?: Species.OTHER,
            breed = breed,
            photoUrls = photoUrls,
            allergies = allergies,
            behaviors =
                behaviors.mapNotNullTo(mutableSetOf()) { name ->
                  Behavior.entries.firstOrNull { it.name == name }
                },
            note = note,
            birthYear = birthYear,
            breedId = breedId,
            sex = sex.toEnumOr(Sex.entries, Sex.UNKNOWN),
            neutered = neutered.toEnumOr(Neutered.entries, Neutered.UNKNOWN),
            size = size.toEnumOr(PetSize.entries, PetSize.UNKNOWN),
            lifestyle = lifestyle.toEnumOr(Lifestyle.entries, Lifestyle.UNKNOWN),
            microchipped = microchipped.toEnumOr(Microchipped.entries, Microchipped.UNKNOWN),
        )

    companion object {
      fun from(pet: Pet): PetDocument =
          PetDocument().apply {
            ownerId = pet.ownerId
            name = pet.name
            species = pet.species.name
            breed = pet.breed
            photoUrls = pet.photoUrls
            allergies = pet.allergies
            behaviors = pet.behaviors.map(Behavior::name)
            note = pet.note
            birthYear = pet.birthYear
            breedId = pet.breedId
            sex = pet.sex.name
            neutered = pet.neutered.name
            size = pet.size.name
            lifestyle = pet.lifestyle.name
            microchipped = pet.microchipped.name
          }
    }
  }

  private companion object {
    const val PETS_COLLECTION = "pets"
  }
}

/** The value with this name, or [default] if this version does not know the name. */
private fun <E : Enum<E>> String.toEnumOr(entries: List<E>, default: E): E =
    entries.firstOrNull { it.name == this } ?: default
