// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.photo

/**
 * The file at [uri] can't be saved as a photo, so uploading it again fails the same way: the form
 * tells the user why, and a queued sighting with it is dropped.
 *
 * Still an [IllegalArgumentException], so code catching that keeps working.
 */
sealed class InvalidPhotoException(uri: Any, reason: String) :
    IllegalArgumentException("$uri $reason")

/** The file can't be decoded as an image (e.g. a PDF picked through a file app). */
class NotAnImageException(uri: Any) : InvalidPhotoException(uri, "is not an image")

/** The image is too small to be shown full screen without a blur. */
class PhotoTooSmallException(uri: Any, width: Int, height: Int) :
    InvalidPhotoException(uri, "is too small ($width x $height)")

/** The image is so long and thin that the round and square frames would show almost nothing. */
class PhotoTooNarrowException(uri: Any, width: Int, height: Int) :
    InvalidPhotoException(uri, "is too narrow ($width x $height)")
