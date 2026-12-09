// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.model.Pet

import com.android.spotted.model.sync.Synced
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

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

  /**
   * The pets of [ownerId], each with whether a change to it is still waiting for the server, then
   * again after every change, including when such a change reaches the server. An error is emitted
   * as a failure and ends the flow.
   *
   * By default it is read once, as already on the server: repositories that can follow changes
   * override it.
   */
  fun observePetsByOwner(ownerId: String): Flow<Result<List<Synced<Pet>>>> = flow {
    emit(getPetsByOwner(ownerId).map { pets -> pets.map { Synced(it) } })
  }

  /** Deletes the pet [id] and its photos. */
  suspend fun deletePet(id: String): Result<Unit>
}
