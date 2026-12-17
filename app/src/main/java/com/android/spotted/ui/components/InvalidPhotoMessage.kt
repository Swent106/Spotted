// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.photo.InvalidPhotoException
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException

/** What the user is told when the photo they picked is refused, the same on every form. */
@StringRes
internal fun InvalidPhotoException.messageRes(): Int =
    when (this) {
      is NotAnImageException -> R.string.photo_not_an_image
      is PhotoTooSmallException -> R.string.photo_too_small
      is PhotoTooNarrowException -> R.string.photo_too_narrow
    }
