// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.model.Pet

interface PetRepository {
  fun getNewId(): String

  suspend fun addPet(pet: Pet): Result<Unit>

  /**
   * Saves the changes from [original], the pet as it was loaded, to [updated]. Only the fields that
   * differ are written, so a change made to another field on another phone is kept. Fails if the
   * two aren't the same pet. The Firestore version returns before the server answers: saving a pet
   * that is missing or not the user's is reported later to the
   * [com.android.spotted.model.sync.WriteRejectionReporter] (the rules refuse both as
   * `PERMISSION_DENIED`).
   */
  suspend fun updatePet(original: Pet, updated: Pet): Result<Unit>

  suspend fun getPet(id: String): Result<Pet>

  suspend fun getPetsByOwner(ownerId: String): Result<List<Pet>>

  /** Deletes the pet [id] and its photos. */
  suspend fun deletePet(id: String): Result<Unit>
}
