// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.Pet

interface PetRepository {
  fun getNewId(): String

  suspend fun addPet(pet: Pet): Result<Unit>

  /**
   * Replaces the stored pet with [pet]. The Firestore version returns before the server answers:
   * saving a pet that is missing or not the user's is reported later to the
   * [com.android.spotted.model.sync.WriteRejectionReporter] (the rules refuse both as
   * `PERMISSION_DENIED`).
   */
  suspend fun updatePet(pet: Pet): Result<Unit>

  suspend fun getPet(id: String): Result<Pet>

  suspend fun getPetsByOwner(ownerId: String): Result<List<Pet>>

  /** Deletes the pet [id] and its photos. */
  suspend fun deletePet(id: String): Result<Unit>
}
