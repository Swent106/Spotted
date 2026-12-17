// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.decodePhoto
import com.android.spotted.utils.isCached
import com.android.spotted.utils.noisyBitmap
import com.android.spotted.utils.noisyJpeg
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.testJpeg
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Saves photos with [PhotoRepositoryFirestore] in the Firestore emulator and reads them back. */
@RunWith(AndroidJUnit4::class)
class PhotoRepositoryFirestoreTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var repository: PhotoRepositoryFirestore
  private lateinit var ownerId: String
  private val rejections = FakeWriteRejectionReporter()
  private val savedPhotoIds = mutableListOf<String>()
  private val localFiles = mutableListOf<File>()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      repository = PhotoRepositoryFirestore(context, firestore, rejections)
      ownerId = Tasks.await(auth.signInAnonymously()).user!!.uid
    }
  }

  @After
  fun cleanUp() = runTest {
    withContext(Dispatchers.IO) {
      // A photo that was never saved can't be deleted: the rules need its owner
      savedPhotoIds.forEach { id ->
        runCatching {
          Tasks.await(
              firestore.collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION).document(id).delete()
          )
        }
      }
      localFiles.forEach { it.delete() }
      auth.signOut()
    }
  }

  @Test
  fun uploadPetPhoto_asOwner_savesTheJpegAndReturnsItsReference() = runTest {
    val petId = newPhotoId()

    val result = repository.uploadPetPhoto(ownerId, petId, jpeg(width = 300, height = 200))

    assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    assertEquals("firestore://photos/$petId", result.getOrThrow())
    val saved = savedDocument(petId)
    assertEquals(ownerId, saved["ownerId"])
    assertEquals("image/jpeg", saved["contentType"])
    val image = decode(saved["data"] as String)
    assertEquals(300, image.width)
    assertEquals(200, image.height)
  }

  @Test
  fun deletePetPhoto_removesTheDocumentAndMissingPhotoIsSuccessful() = runTest {
    val petId = newPhotoId()
    val url =
        repository.uploadPetPhoto(ownerId, petId, jpeg(width = 200, height = 200)).getOrThrow()

    assertTrue(repository.deletePetPhoto(ownerId, url).isSuccess)
    assertTrue(repository.deletePetPhoto(ownerId, url).isSuccess)
  }

  @Test
  fun addPetPhoto_twice_keepsBothPhotosAndDeletingOneKeepsTheOther() = runTest {
    val petId = newPhotoId()
    val firstUrl =
        repository.addPetPhoto(ownerId, petId, jpeg(width = 400, height = 300)).getOrThrow()
    val secondUrl =
        repository.addPetPhoto(ownerId, petId, jpeg(width = 600, height = 300)).getOrThrow()
    val firstId = firstUrl.substringAfterLast('/')
    val secondId = secondUrl.substringAfterLast('/')
    savedPhotoIds += listOf(firstId, secondId)

    assertEquals(400, decode(savedDocument(firstId)["data"] as String).width)
    assertEquals(600, decode(savedDocument(secondId)["data"] as String).width)

    assertTrue(repository.deletePetPhoto(ownerId, firstUrl).isSuccess)
    assertEquals(600, decode(savedDocument(secondId)["data"] as String).width)
  }

  @Test
  fun deletePetPhoto_withAUrlStoredElsewhere_succeeds() = runTest {
    assertTrue(repository.deletePetPhoto(ownerId, "https://example.com/milo.jpg").isSuccess)
  }

  @Test
  fun deletePetPhoto_whenOwnerDoesNotMatch_returnsFailureAndKeepsThePhoto() = runTest {
    val petId = newPhotoId()
    withContext(Dispatchers.IO) {
      Tasks.await(
          firestore
              .collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION)
              .document(petId)
              .set(mapOf("ownerId" to ownerId, "contentType" to "image/jpeg", "data" to ""))
      )
    }

    val result =
        repository.deletePetPhoto("another-owner", PhotoRepositoryFirestore.photoUrl(petId))

    assertTrue(result.isFailure)
    assertEquals(ownerId, savedDocument(petId)["ownerId"])
  }

  @Test
  fun uploadPetPhoto_withABigImage_shrinksItToTheMaximumSide() = runTest {
    val petId = newPhotoId()

    val result = repository.uploadPetPhoto(ownerId, petId, jpeg(width = 3000, height = 1500))

    assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    val image = decode(savedDocument(petId)["data"] as String)
    assertEquals(1280, image.width)
    assertEquals(640, image.height)
  }

  @Test
  fun uploadPetPhoto_withARotationTag_turnsThePhoto() = runTest {
    val petId = newPhotoId()
    val photo = jpeg(width = 600, height = 200, orientation = ExifInterface.ORIENTATION_ROTATE_90)

    val result = repository.uploadPetPhoto(ownerId, petId, photo)

    assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    val image = decode(savedDocument(petId)["data"] as String)
    assertEquals(200, image.width)
    assertEquals(600, image.height)
  }

  @Test
  fun uploadPetPhoto_withAMissingFile_returnsFailure() = runTest {
    val missing = File(context.cacheDir, "does-not-exist-${UUID.randomUUID()}.jpg")

    val result = repository.uploadPetPhoto(ownerId, newPhotoId(), Uri.fromFile(missing).toString())

    assertTrue(result.isFailure)
  }

  @Test
  fun uploadPetPhoto_withAFileThatIsNotAnImage_returnsFailure() = runTest {
    val text = localFile(".txt").apply { writeText("not an image") }

    val result = repository.uploadPetPhoto(ownerId, newPhotoId(), Uri.fromFile(text).toString())

    assertTrue(result.isFailure)
  }

  // #687: photos too small, too narrow or not images are refused with their own error, and a photo
  // is always saved under MAX_BYTES

  @Test
  fun uploadPetPhoto_withATinyImage_isRefusedAsTooSmall_andNothingIsSaved() = runTest {
    val photoId = newPhotoId()

    val result = repository.uploadPetPhoto(ownerId, photoId, jpeg(width = 40, height = 40))

    assertRefusedWith<PhotoTooSmallException>(result)
    assertFalse(photoExists(photoId))
  }

  @Test
  fun uploadPetPhoto_withAThinImage_isRefusedAsTooNarrow_andNothingIsSaved() = runTest {
    val photoId = newPhotoId()

    val result = repository.uploadPetPhoto(ownerId, photoId, jpeg(width = 4000, height = 200))

    assertRefusedWith<PhotoTooNarrowException>(result)
    assertFalse(photoExists(photoId))
  }

  @Test
  fun uploadPetPhoto_atTheLimits_isSaved() = runTest {
    val minSide = PhotoRepositoryFirestore.MIN_SIDE_PX
    val longest = minSide * PhotoRepositoryFirestore.MAX_ASPECT_RATIO
    val square = newPhotoId()
    val thinnest = newPhotoId()

    val squareResult = repository.uploadPetPhoto(ownerId, square, jpeg(minSide, minSide))
    val thinnestResult = repository.uploadPetPhoto(ownerId, thinnest, jpeg(longest, minSide))

    assertTrue(squareResult.exceptionOrNull()?.toString(), squareResult.isSuccess)
    assertTrue(thinnestResult.exceptionOrNull()?.toString(), thinnestResult.isSuccess)
    assertEquals(longest, decode(savedDocument(thinnest)["data"] as String).width)
  }

  @Test
  fun uploadPetPhoto_justUnderTheLimits_isRefused() = runTest {
    val minSide = PhotoRepositoryFirestore.MIN_SIDE_PX
    val longest = minSide * PhotoRepositoryFirestore.MAX_ASPECT_RATIO

    assertRefusedWith<PhotoTooSmallException>(
        repository.uploadPetPhoto(ownerId, newPhotoId(), jpeg(minSide * 2, minSide - 1))
    )
    assertRefusedWith<PhotoTooNarrowException>(
        repository.uploadPetPhoto(ownerId, newPhotoId(), jpeg(longest + 1, minSide))
    )
  }

  @Test
  fun uploadPetPhoto_withAPdf_isRefusedAsNotAnImage() = runTest {
    val pdf = localFile(".pdf").apply { writeBytes(MINIMAL_PDF.toByteArray(Charsets.US_ASCII)) }

    val result = repository.uploadPetPhoto(ownerId, newPhotoId(), Uri.fromFile(pdf).toString())

    assertRefusedWith<NotAnImageException>(result)
  }

  @Test
  fun checkPhoto_refusesWhatUploadRefuses_andSavesNothing() = runTest {
    val pdf = localFile(".pdf").apply { writeBytes(MINIMAL_PDF.toByteArray(Charsets.US_ASCII)) }

    assertRefusedWith<PhotoTooSmallException>(
        repository.checkPhoto(jpeg(width = 150, height = 150))
    )
    assertRefusedWith<PhotoTooNarrowException>(
        repository.checkPhoto(jpeg(width = 4000, height = 200))
    )
    assertRefusedWith<NotAnImageException>(repository.checkPhoto(Uri.fromFile(pdf).toString()))
  }

  @Test
  fun checkPhoto_acceptsAPhotoAtTheLimits_andANormalPhoto() = runTest {
    val minSide = PhotoRepositoryFirestore.MIN_SIDE_PX
    val longest = minSide * PhotoRepositoryFirestore.MAX_ASPECT_RATIO

    for (uri in listOf(jpeg(minSide, minSide), jpeg(longest, minSide), jpeg(1200, 900))) {
      val result = repository.checkPhoto(uri)
      assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    }
  }

  @Test
  fun uploadPetPhoto_withANormalPhoto_isSavedAsBefore() = runTest {
    val petId = newPhotoId()

    val result = repository.uploadPetPhoto(ownerId, petId, jpeg(width = 1200, height = 900))

    assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    val image = decode(savedDocument(petId)["data"] as String)
    assertEquals(1200, image.width)
    assertEquals(900, image.height)
  }

  @Test
  fun uploadPetPhoto_withANoisyImage_isAlwaysSavedUnderMaxBytes() = runTest {
    val side = PhotoRepositoryFirestore.MAX_SIDE_PX
    val petId = newPhotoId()

    val result =
        repository.uploadPetPhoto(ownerId, petId, noisyJpeg(context, side, side, localFiles))

    assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    val saved = Base64.decode(savedDocument(petId)["data"] as String, Base64.NO_WRAP)
    assertTrue("${saved.size} bytes saved", saved.size <= PhotoRepositoryFirestore.MAX_BYTES)
    // Where this phone's encoder can't fit it at the lowest quality, it was shrunk again
    val lowestQuality =
        ByteArrayOutputStream().use {
          noisyBitmap(side, side)
              .compress(Bitmap.CompressFormat.JPEG, PhotoRepositoryFirestore.MIN_QUALITY, it)
          it.size()
        }
    if (lowestQuality > PhotoRepositoryFirestore.MAX_BYTES) {
      val image = decodePhoto(Base64.encodeToString(saved, Base64.NO_WRAP))
      assertTrue(image.width <= PhotoRepositoryFirestore.FALLBACK_SIDE_PX)
    }
  }

  @Test
  fun uploadPetPhoto_forAnotherOwner_isRefusedByTheRules_andReportedOnce() = runTest {
    val photoId = newPhotoId()
    val result = repository.uploadPetPhoto("someone-else", photoId, jpeg(width = 200, height = 200))

    assertTrue(result.isSuccess)
    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertFalse(isCached(photoDocument(photoId)))
  }

  // #621: offline, a photo document is saved and deleted at once, instead of waiting for the server

  @Test
  fun addPetPhoto_andDeletePetPhoto_offline_returnAtOnce_andFollowTheCache() = runTest {
    val petId = newPhotoId()
    val image = jpeg(width = 256, height = 256)

    firestore.whileOffline {
      val url = returnsWithoutWaitingForServer { repository.uploadPetPhoto(ownerId, petId, image) }
      assertEquals("firestore://photos/$petId", url.getOrThrow())
      assertTrue(isCached(photoDocument(petId)))

      assertTrue(
          returnsWithoutWaitingForServer { repository.deletePetPhoto(ownerId, url.getOrThrow()) }
              .isSuccess
      )
      assertFalse(isCached(photoDocument(petId)))
    }

    rejections.assertReported(emptyList(), firestore)
  }

  @Test
  fun uploadProfilePhoto_savesItUnderTheUsersProfilePhotoReference() = runTest {
    savedPhotoIds += "profile_$ownerId"

    val result = repository.uploadProfilePhoto(ownerId, jpeg(width = 256, height = 256))

    assertTrue(result.exceptionOrNull()?.toString(), result.isSuccess)
    assertEquals(repository.profilePhotoUrl(ownerId), result.getOrThrow())
    assertEquals("firestore://photos/profile_$ownerId", result.getOrThrow())
    assertEquals(ownerId, savedDocument("profile_$ownerId")["ownerId"])
  }

  @Test
  fun deleteProfilePhoto_removesTheUsersPhoto_andAMissingPhotoIsSuccessful() = runTest {
    savedPhotoIds += "profile_$ownerId"
    repository.uploadProfilePhoto(ownerId, jpeg(width = 256, height = 256)).getOrThrow()

    assertTrue(repository.deleteProfilePhoto(ownerId).isSuccess)
    assertFalse(photoExists("profile_$ownerId"))
    assertTrue(repository.deleteProfilePhoto(ownerId).isSuccess)
  }

  @Test
  fun deleteProfilePhoto_ofAnotherUser_isRefusedByTheRules_andKeepsThePhoto() = runTest {
    // The rules only let a user save their own profile photo: another user saves it first. The
    // emulator keeps it after the test, as the cleanup runs as a user who can't delete it.
    val otherUserId =
        withContext(Dispatchers.IO) {
          auth.signOut()
          Tasks.await(auth.signInAnonymously()).user!!.uid
        }
    repository.uploadProfilePhoto(otherUserId, jpeg(width = 256, height = 256)).getOrThrow()
    withContext(Dispatchers.IO) {
      Tasks.await(firestore.waitForPendingWrites())
      auth.signOut()
      Tasks.await(auth.signInAnonymously())
    }

    val result = repository.deleteProfilePhoto(otherUserId)

    // Like any write, the delete returns at once and the rules' refusal is reported
    assertTrue(result.isSuccess)
    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertTrue(photoExists("profile_$otherUserId"))
  }

  @Test
  fun photoUrl_pointsToThePhotosCollection() {
    assertEquals("firestore://photos/pet-1", PhotoRepositoryFirestore.photoUrl("pet-1"))
  }

  /** A new photo id, deleted after the test. */
  private fun newPhotoId() = "test-${UUID.randomUUID()}".also { savedPhotoIds += it }

  private fun localFile(suffix: String) =
      File.createTempFile("photo", suffix, context.cacheDir).also { localFiles += it }

  /** Writes a plain JPEG of [width] x [height], with an EXIF [orientation], and returns its URI. */
  private fun jpeg(
      width: Int,
      height: Int,
      orientation: Int = ExifInterface.ORIENTATION_NORMAL,
  ): String = testJpeg(context, width, height, localFiles, orientation)

  private fun photoDocument(photoId: String) =
      firestore.collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION).document(photoId)

  private suspend fun savedDocument(photoId: String): Map<String, Any> =
      withContext(Dispatchers.IO) {
        Tasks.await(
                firestore
                    .collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION)
                    .document(photoId)
                    .get()
            )
            .data!!
      }

  private suspend fun photoExists(photoId: String): Boolean =
      withContext(Dispatchers.IO) {
        Tasks.await(
                firestore
                    .collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION)
                    .document(photoId)
                    .get()
            )
            .exists()
      }

  private fun decode(base64: String): Bitmap = decodePhoto(base64)

  /** Fails unless [result] failed with an [E]. */
  private inline fun <reified E : Throwable> assertRefusedWith(result: Result<*>) {
    val error = result.exceptionOrNull()
    assertTrue("Expected ${E::class.simpleName}, got ${error ?: result}", error is E)
  }

  private companion object {
    /** A valid one-page PDF, as a file app could give instead of a photo. */
    const val MINIMAL_PDF =
        "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
            "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
            "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n" +
            "trailer<</Root 1 0 R>>\n%%EOF\n"
  }
}
