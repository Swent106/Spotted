// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.model.photo.InvalidPhotoException
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [PhotoRepository] that keeps photos in Firestore instead of Firebase Storage.
 *
 * The photo is shrunk to at most [MAX_SIDE_PX] pixels and compressed as JPEG until it is under
 * [MAX_BYTES], then saved in base64 in `photos/{petId}`, or `photos/{petId}_{uuid}` for a pet with
 * several photos: one document per photo, as a Firestore document holds at most 1 MiB. Profile
 * photos go to `photos/profile_{uid}`, so the profile document itself is unchanged. The returned
 * URL is a short `firestore://photos/{petId}` reference, so it fits in pets, alerts and sightings;
 * [FirestorePhotoFetcher] loads it for Coil.
 *
 * Saving and deleting a photo document don't wait for the server (see [startWrite]), so they work
 * offline; a refusal goes to [rejections].
 */
class PhotoRepositoryFirestore(
    private val context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
) : PhotoRepository {

  override suspend fun uploadPetPhoto(
      ownerId: String,
      petId: String,
      localUri: String,
  ): Result<String> = upload(photoId = petId, ownerId = ownerId, localUri = localUri)

  override suspend fun addPetPhoto(
      ownerId: String,
      petId: String,
      localUri: String,
  ): Result<String> =
      upload(photoId = "${petId}_${UUID.randomUUID()}", ownerId = ownerId, localUri = localUri)

  override suspend fun deletePetPhoto(ownerId: String, photoUrl: String): Result<Unit> {
    val prefix = photoUrl("")
    if (!photoUrl.startsWith(prefix)) return Result.success(Unit)
    return delete(photoId = photoUrl.removePrefix(prefix), ownerId = ownerId)
  }

  override suspend fun uploadProfilePhoto(userId: String, localUri: String): Result<String> =
      upload(photoId = profilePhotoId(userId), ownerId = userId, localUri = localUri)

  override suspend fun deleteProfilePhoto(userId: String): Result<Unit> =
      delete(photoId = profilePhotoId(userId), ownerId = userId)

  /** Deletes `photos/{photoId}` if [ownerId] owns it; a missing photo succeeds. */
  private suspend fun delete(photoId: String, ownerId: String): Result<Unit> =
      try {
        withContext(Dispatchers.IO) {
          val photo = firestore.collection(PHOTOS_COLLECTION).document(photoId)
          val snapshot = Tasks.await(photo.get())
          when {
            !snapshot.exists() -> Result.success(Unit)
            snapshot.getString("ownerId") != ownerId ->
                Result.failure(SecurityException("Photo $photoId belongs to another owner"))
            else -> startWrite(rejections, photo, WriteKind.PHOTO) { it.delete() }
          }
        }
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  override fun profilePhotoUrl(userId: String) = photoUrl(profilePhotoId(userId))

  override suspend fun checkPhoto(localUri: String): Result<Unit> =
      try {
        withContext(Dispatchers.IO) { checkedBounds(Uri.parse(localUri)) }
        Result.success(Unit)
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  /** Saves the image at [localUri] as `photos/{photoId}`, owned by [ownerId]. */
  private suspend fun upload(photoId: String, ownerId: String, localUri: String): Result<String> =
      try {
        withContext(Dispatchers.IO) {
          val jpeg = compress(Uri.parse(localUri))
          val document =
              mapOf(
                  "ownerId" to ownerId,
                  "contentType" to CONTENT_TYPE,
                  "data" to Base64.encodeToString(jpeg, Base64.NO_WRAP),
              )
          startWrite(
                  rejections,
                  firestore.collection(PHOTOS_COLLECTION).document(photoId),
                  WriteKind.PHOTO,
              ) {
                it.set(document)
              }
              .map { photoUrl(photoId) }
        }
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  /**
   * Decodes the image at [uri], shrinks it and compresses it until it fits in [MAX_BYTES]. Throws
   * an [InvalidPhotoException] for a file that isn't an image, or an image too small or too narrow.
   */
  private fun compress(uri: Uri): ByteArray {
    val resolver = context.applicationContext.contentResolver
    val bounds = checkedBounds(uri)
    // Decode at a power-of-two fraction first, so a big camera photo doesn't fill the memory
    var sampleSize = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= MAX_SIDE_PX) {
      sampleSize *= 2
    }
    val decoded =
        resolver.openInputStream(uri).use {
          BitmapFactory.decodeStream(
              it,
              null,
              BitmapFactory.Options().apply { inSampleSize = sampleSize },
          )
        } ?: throw NotAnImageException(uri)
    // Cameras save the photo sideways with an EXIF tag saying how to turn it: apply it, or the
    // photo is shown rotated (and cropped wrong in the round and square frames)
    val orientation =
        resolver.openInputStream(uri)?.use {
          ExifInterface(it)
              .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
    val scale = minOf(1f, MAX_SIDE_PX.toFloat() / max(decoded.width, decoded.height))
    val matrix = orientationMatrix(orientation).apply { postScale(scale, scale) }
    val bitmap =
        if (matrix.isIdentity) decoded
        else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

    return fitInMaxBytes(bitmap)
  }

  /**
   * Reads the size of the image at [uri] without decoding it, and refuses it with [checkSize]: a
   * huge or thin image is refused without being loaded into memory. Blocking: call it on
   * [Dispatchers.IO].
   */
  private fun checkedBounds(uri: Uri): BitmapFactory.Options {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.applicationContext.contentResolver.openInputStream(uri).use {
      BitmapFactory.decodeStream(it, null, bounds)
    }
    checkSize(uri, bounds.outWidth, bounds.outHeight)
    return bounds
  }

  /**
   * Refuses an image of [width] x [height] that isn't one (no size could be read), whose short side
   * is under [MIN_SIDE_PX], or whose long side is more than [MAX_ASPECT_RATIO] times its short one.
   */
  private fun checkSize(uri: Uri, width: Int, height: Int) {
    if (width <= 0 || height <= 0) throw NotAnImageException(uri)
    val shortSide = min(width, height)
    if (shortSide < MIN_SIDE_PX) throw PhotoTooSmallException(uri, width, height)
    if (max(width, height) > shortSide * MAX_ASPECT_RATIO) {
      throw PhotoTooNarrowException(uri, width, height)
    }
  }

  /**
   * Compresses [bitmap] as JPEG, lowering the quality until it fits in [MAX_BYTES]. If it is still
   * too big at [MIN_QUALITY] (a very noisy photo), shrinks it to [FALLBACK_SIDE_PX], then by a
   * quarter each time, and tries again: a photo over [MAX_BYTES] is never sent, as its document
   * could pass Firestore's 1 MiB limit.
   */
  private fun fitInMaxBytes(bitmap: Bitmap): ByteArray {
    var image = bitmap
    while (true) {
      var quality = START_QUALITY
      while (true) {
        val bytes = jpeg(image, quality)
        if (bytes.size <= MAX_BYTES) return bytes
        if (quality <= MIN_QUALITY) break
        quality -= QUALITY_STEP
      }
      val longSide = max(image.width, image.height)
      image = shrunk(image, minOf(FALLBACK_SIDE_PX, longSide * 3 / 4))
    }
  }

  private fun jpeg(bitmap: Bitmap, quality: Int): ByteArray =
      ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
      }

  /** [bitmap] scaled so that its long side is [longSide] pixels. */
  private fun shrunk(bitmap: Bitmap, longSide: Int): Bitmap {
    val scale = longSide.toFloat() / max(bitmap.width, bitmap.height)
    return Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * scale).toInt().coerceAtLeast(1),
        (bitmap.height * scale).toInt().coerceAtLeast(1),
        true,
    )
  }

  /** Turns and flips the photo as its EXIF [orientation] says. */
  private fun orientationMatrix(orientation: Int) =
      Matrix().apply {
        when (orientation) {
          ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
          ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
          ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
          ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
          ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
          ExifInterface.ORIENTATION_TRANSPOSE -> {
            postRotate(90f)
            postScale(-1f, 1f)
          }
          ExifInterface.ORIENTATION_TRANSVERSE -> {
            postRotate(270f)
            postScale(-1f, 1f)
          }
        }
      }

  companion object {
    const val PHOTOS_COLLECTION = "photos"
    const val SCHEME = "firestore"
    private const val CONTENT_TYPE = "image/jpeg"
    /** Sharp in full screen on a tablet, and when zooming on a phone (#544). */
    internal const val MAX_SIDE_PX = 1280
    /** Long side a photo still too big at [MIN_QUALITY] is shrunk to first. */
    internal const val FALLBACK_SIDE_PX = 960
    /** Smaller than this on its short side, a photo is a blur when shown full screen. */
    internal const val MIN_SIDE_PX = 200
    /** Longer than this many times its short side, the round and square frames show nothing. */
    internal const val MAX_ASPECT_RATIO = 4
    /** Leaves room for base64 (4/3 larger) under Firestore's 1 MiB document limit. */
    internal const val MAX_BYTES = 500_000
    private const val START_QUALITY = 80
    internal const val MIN_QUALITY = 35
    private const val QUALITY_STEP = 15

    /** Id of a user's profile photo: one per user, replaced when they pick another. */
    private fun profilePhotoId(userId: String) = "profile_$userId"

    /** Reference stored in pets, alerts and sightings for the photo saved as [photoId]. */
    fun photoUrl(photoId: String) = "$SCHEME://$PHOTOS_COLLECTION/$photoId"
  }
}
