// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.photo

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoRepositoryFirebaseStorageTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var storage: FirebaseStorage
  private lateinit var repository: PhotoRepositoryFirebaseStorage
  private lateinit var ownerId: String
  private lateinit var localPhoto: File
  private val uploadedPaths = mutableListOf<String>()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      storage = FirebaseStorage.getInstance()
      repository = PhotoRepositoryFirebaseStorage(storage)
      ownerId = Tasks.await(auth.signInAnonymously()).user!!.uid
      localPhoto =
          File.createTempFile(
              "pet",
              ".jpg",
              ApplicationProvider.getApplicationContext<Context>().cacheDir,
          )
      localPhoto.writeBytes(PHOTO_BYTES)
    }
  }

  @After
  fun cleanUp() = runTest {
    withContext(Dispatchers.IO) {
      uploadedPaths.forEach { path -> Tasks.await(storage.reference.child(path).delete()) }
      localPhoto.delete()
      auth.signOut()
    }
  }

  @Test
  fun uploadPetPhoto_asOwner_returnsUrlOfUploadedPhoto() = runTest {
    val result = repository.uploadPetPhoto(ownerId, "pet-1", Uri.fromFile(localPhoto).toString())

    assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    val path = PhotoRepositoryFirebaseStorage.petPhotoPath(ownerId, "pet-1")
    uploadedPaths += path
    assertFalse(result.getOrThrow().isBlank())
    val storedBytes =
        withContext(Dispatchers.IO) {
          Tasks.await(storage.reference.child(path).getBytes(MAX_DOWNLOAD_BYTES))
        }
    assertArrayEquals(PHOTO_BYTES, storedBytes)
  }

  @Test
  fun deletePetPhoto_removesTheUploadedPhotoAndMissingPhotoIsSuccessful() = runTest {
    val petId = "pet-${UUID.randomUUID()}"
    val path = PhotoRepositoryFirebaseStorage.petPhotoPath(ownerId, petId)
    uploadedPaths += path
    val url =
        repository.uploadPetPhoto(ownerId, petId, Uri.fromFile(localPhoto).toString()).getOrThrow()

    assertTrue(repository.deletePetPhoto(ownerId, url).isSuccess)
    uploadedPaths.remove(path)
    assertTrue(repository.deletePetPhoto(ownerId, url).isSuccess)
    val storageException =
        try {
          Tasks.await(storage.reference.child(path).getMetadata())
          null
        } catch (exception: Exception) {
          generateSequence(exception as Throwable?) { it.cause }
              .filterIsInstance<StorageException>()
              .firstOrNull()
        }
    assertEquals(StorageException.ERROR_OBJECT_NOT_FOUND, storageException?.errorCode)
  }

  @Test
  fun deletePetPhoto_whenOwnerDoesNotMatch_returnsFailureAndKeepsThePhoto() = runTest {
    val petId = "pet-${UUID.randomUUID()}"
    val path = PhotoRepositoryFirebaseStorage.petPhotoPath(ownerId, petId)
    val url =
        repository.uploadPetPhoto(ownerId, petId, Uri.fromFile(localPhoto).toString()).getOrThrow()
    uploadedPaths += path

    // The signed-in user owns the photo, so the Storage rules would allow this deletion
    val result = repository.deletePetPhoto("another-owner", url)

    assertTrue(result.exceptionOrNull().toString(), result.exceptionOrNull() is SecurityException)
    val storedBytes =
        withContext(Dispatchers.IO) {
          Tasks.await(storage.reference.child(path).getBytes(MAX_DOWNLOAD_BYTES))
        }
    assertArrayEquals(PHOTO_BYTES, storedBytes)
  }

  @Test
  fun uploadPetPhoto_forAnotherOwner_returnsFailure() = runTest {
    val result =
        repository.uploadPetPhoto("someone-else", "pet-1", Uri.fromFile(localPhoto).toString())

    assertTrue(result.isFailure)
  }

  @Test
  fun uploadPetPhoto_withMissingLocalFile_returnsFailure() = runTest {
    val missingFile = File(localPhoto.parentFile, "does-not-exist.jpg")

    val result = repository.uploadPetPhoto(ownerId, "pet-1", Uri.fromFile(missingFile).toString())

    assertTrue(result.isFailure)
  }

  @Test
  fun uploadProfilePhoto_isRefusedByTheStorageRules() = runTest {
    // Profile photos are kept in Firestore: the Storage rules only accept pet photos
    val result = repository.uploadProfilePhoto(ownerId, Uri.fromFile(localPhoto).toString())

    assertTrue(result.isFailure)
  }

  @Test
  fun profilePhotoUrl_pointsToTheUsersProfilePhotoPath() {
    val url = repository.profilePhotoUrl("user-1")

    assertEquals(
        "users/user-1/photo.jpg",
        PhotoRepositoryFirebaseStorage.profilePhotoPath("user-1"),
    )
    assertTrue(url, url.startsWith("gs://"))
    assertTrue(url, url.endsWith("/users/user-1/photo.jpg"))
  }

  companion object {
    private val PHOTO_BYTES = byteArrayOf(1, 2, 3, 4, 5)
    private const val MAX_DOWNLOAD_BYTES = 1024L
  }
}
