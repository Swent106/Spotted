// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.File
import kotlin.random.Random

/**
 * Images for the photo tests: files the photo picker could give, and the photos saved from them.
 */

/**
 * Writes a plain JPEG of [width] x [height] in the app's cache, with an EXIF [orientation], and
 * returns its URI, as the photo picker gives. The file is added to [files], for the test to delete.
 */
fun testJpeg(
    context: Context,
    width: Int,
    height: Int,
    files: MutableList<File>,
    orientation: Int = ExifInterface.ORIENTATION_NORMAL,
): String {
  val file = File.createTempFile("photo", ".jpg", context.cacheDir).also { files += it }
  val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
  bitmap.eraseColor(Color.rgb(200, 140, 90))
  file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
  if (orientation != ExifInterface.ORIENTATION_NORMAL) {
    ExifInterface(file.absolutePath).apply {
      setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
      saveAttributes()
    }
  }
  return Uri.fromFile(file).toString()
}

/**
 * A [width] x [height] image of random pixels (always the same ones), as a bitmap: the hardest case
 * for JPEG, whose size barely drops when the quality is lowered.
 */
fun noisyBitmap(width: Int, height: Int): Bitmap {
  val random = Random(687)
  val pixels =
      IntArray(width * height) {
        Color.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256))
      }
  return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

/** Writes [noisyBitmap] as a JPEG at full quality, and returns its URI (see [testJpeg]). */
fun noisyJpeg(context: Context, width: Int, height: Int, files: MutableList<File>): String {
  val file = File.createTempFile("noisy", ".jpg", context.cacheDir).also { files += it }
  file.outputStream().use {
    noisyBitmap(width, height).compress(Bitmap.CompressFormat.JPEG, 100, it)
  }
  return Uri.fromFile(file).toString()
}

/** The image in [base64], as a photo document holds it; fails clearly if it isn't one. */
fun decodePhoto(base64: String?): Bitmap {
  checkNotNull(base64) { "The photo has no data" }
  val bytes = Base64.decode(base64, Base64.NO_WRAP)
  return checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) {
    "The photo's data is not an image"
  }
}
