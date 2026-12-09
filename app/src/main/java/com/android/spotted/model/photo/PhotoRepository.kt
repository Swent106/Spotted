// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.photo

interface PhotoRepository {
  /**
   * Uploads the image at [localUri] as the only photo of [petId] (a pet or a sighting), owned by
   * [ownerId], and returns its URL. Uploading again replaces it, so a retry leaves one photo.
   */
  suspend fun uploadPetPhoto(ownerId: String, petId: String, localUri: String): Result<String>

  /**
   * Uploads the image at [localUri] as one more photo of pet [petId], owned by [ownerId], and
   * returns its URL. The photos already uploaded are kept: each one gets its own URL.
   */
  suspend fun addPetPhoto(ownerId: String, petId: String, localUri: String): Result<String>

  /**
   * Deletes the pet photo at [photoUrl], owned by [ownerId]. A missing photo, or a URL that this
   * repository doesn't store, succeeds.
   */
  suspend fun deletePetPhoto(ownerId: String, photoUrl: String): Result<Unit>

  /** Uploads the image at [localUri] as the profile photo of user [userId] and returns its URL. */
  suspend fun uploadProfilePhoto(userId: String, localUri: String): Result<String>

  /** Deletes the profile photo of user [userId]; a missing photo succeeds. */
  suspend fun deleteProfilePhoto(userId: String): Result<Unit>

  /** URL of the profile photo of [userId]; nothing is shown there until one is uploaded. */
  fun profilePhotoUrl(userId: String): String
}
