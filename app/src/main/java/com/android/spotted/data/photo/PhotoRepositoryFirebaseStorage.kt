// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.photo

import android.net.Uri
import com.android.spotted.model.photo.PhotoRepository
import com.google.android.gms.tasks.Tasks
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PhotoRepositoryFirebaseStorage(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
) : PhotoRepository {

  override suspend fun uploadPetPhoto(
      ownerId: String,
      petId: String,
      localUri: String,
  ): Result<String> = upload(petPhotoPath(ownerId, petId), localUri)

  override suspend fun addPetPhoto(
      ownerId: String,
      petId: String,
      localUri: String,
  ): Result<String> =
      upload(petPhotoPath(ownerId, petId, fileName = "${UUID.randomUUID()}.jpg"), localUri)

  override suspend fun deletePetPhoto(ownerId: String, photoUrl: String): Result<Unit> {
    // The last segment of a download URL is the whole Storage path, encoded
    val path = Uri.parse(photoUrl).lastPathSegment
    if (path == null || !path.startsWith("$PETS_FOLDER/")) return Result.success(Unit)
    if (!path.startsWith("$PETS_FOLDER/$ownerId/")) {
      return Result.failure(SecurityException("Photo $path belongs to another owner"))
    }
    return delete(path)
  }

  override suspend fun deleteProfilePhoto(userId: String): Result<Unit> =
      delete(profilePhotoPath(userId))

  /** Deletes the file at [path]; a missing file succeeds. */
  private suspend fun delete(path: String): Result<Unit> = storageResult {
    withContext(Dispatchers.IO) {
      try {
        Tasks.await(storage.reference.child(path).delete())
      } catch (exception: Exception) {
        val isMissingPhoto =
            generateSequence(exception as Throwable?) { it.cause }
                .filterIsInstance<StorageException>()
                .any { it.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND }
        if (!isMissingPhoto) throw exception
      }
      Unit
    }
  }

  override suspend fun uploadProfilePhoto(userId: String, localUri: String): Result<String> =
      upload(profilePhotoPath(userId), localUri)

  /** Uploads the image at [localUri] to [path] and returns its download URL. */
  private suspend fun upload(path: String, localUri: String): Result<String> = storageResult {
    withContext(Dispatchers.IO) {
      val photoRef = storage.reference.child(path)
      val metadata = StorageMetadata.Builder().setContentType(PHOTO_CONTENT_TYPE).build()
      Tasks.await(photoRef.putFile(Uri.parse(localUri), metadata))
      Tasks.await(photoRef.downloadUrl).toString()
    }
  }

  /** The Storage path; Storage download URLs carry a token, so this can't be loaded directly. */
  override fun profilePhotoUrl(userId: String) =
      "gs://${storage.reference.bucket}/${profilePhotoPath(userId)}"

  private suspend fun <T> storageResult(action: suspend () -> T): Result<T> =
      try {
        Result.success(action())
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  companion object {
    private const val PETS_FOLDER = "pets"
    private const val PHOTO_FILE = "photo.jpg"
    private const val PHOTO_CONTENT_TYPE = "image/jpeg"

    /** Storage path of a pet's photo. The owner is part of the path so rules can check it. */
    fun petPhotoPath(ownerId: String, petId: String, fileName: String = PHOTO_FILE): String =
        "$PETS_FOLDER/$ownerId/$petId/$fileName"

    /** Storage path of a user's profile photo. */
    fun profilePhotoPath(userId: String): String = "users/$userId/$PHOTO_FILE"
  }
}
