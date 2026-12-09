// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.android.spotted.R
import com.android.spotted.ui.components.CameraPhotoFile
import com.android.spotted.ui.components.rememberPhotoPickerActions
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object PetPhotoPickerTestTags {
  const val ADD_BUTTON = "pet_photo_add_button"
  const val TAKE_PHOTO_BUTTON = "pet_photo_take_photo_button"
  const val LIMIT_MESSAGE = "pet_photo_limit_message"

  /** Photo number [index], from 0 (the cover). */
  fun preview(index: Int) = "pet_photo_preview_$index"

  fun removeButton(index: Int) = "pet_photo_remove_button_$index"
}

/**
 * Lets the user add optional pet photos one at a time, either from the gallery or with the camera.
 * - Gallery: the system Photo Picker. No storage permission: the user explicitly chooses the photo.
 * - Camera: the device's camera app, through [TakePicture]. It writes the photo into a file we
 *   share with a FileProvider (see [CameraPhotoFile]). No camera permission is needed because the
 *   camera app takes the picture, not us.
 *
 * Both send the photo up as a URI string through [onPhotoAdded], so the ViewModel and the upload
 * don't care where the photo came from.
 *
 * Do not add the CAMERA permission to the manifest: if the app declares it without the user
 * granting it, launching the camera app throws a SecurityException.
 *
 * @param photoUris the photos, cover first.
 * @param canAddPhoto false once the pet has its most photos: the add buttons are replaced by a
 *   message.
 * @param canTakePhoto whether to offer the camera; false on devices without a camera.
 */
@Composable
fun PetPhotoPicker(
    photoUris: List<String>,
    canAddPhoto: Boolean,
    onPhotoAdded: (String) -> Unit,
    onPhotoRemoved: (String) -> Unit,
    onPhotoError: () -> Unit,
    modifier: Modifier = Modifier,
    canTakePhoto: Boolean = rememberDeviceHasCamera(),
    isSaving: Boolean = false,
) {
  val actions =
      rememberPhotoPickerActions(
          onPhotoSelected = { uri -> uri?.let { onPhotoAdded(it.toString()) } },
          onCameraUnavailable = onPhotoError,
      )

  PetPhotoPickerContent(
      photoUris = photoUris,
      canAddPhoto = canAddPhoto,
      onPickPhoto = actions.pickFromGallery,
      onTakePhoto = actions.takePhoto,
      onRemovePhoto = onPhotoRemoved,
      canTakePhoto = canTakePhoto,
      enabled = !isSaving && !actions.isPicking,
      modifier = modifier,
  )
}

@Composable
private fun rememberDeviceHasCamera(): Boolean {
  val context = LocalContext.current
  return remember(context) { CameraPhotoFile.deviceHasCamera(context) }
}

/**
 * Stateless part, tested directly: the system picker and the camera app cannot be automated in UI
 * tests.
 *
 * Without photos, follows the photo row of the Figma "03 · Add a pet" screen: the placeholder on
 * the left, the actions on the right. With photos, they are in a row above the actions.
 */
@Composable
fun PetPhotoPickerContent(
    photoUris: List<String>,
    canAddPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    modifier: Modifier = Modifier,
    canTakePhoto: Boolean = true,
    enabled: Boolean = true,
) {
  if (photoUris.isEmpty()) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
      Box(
          Modifier.size(84.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(SpottedTheme.colors.inputBackground)
      )
      AddPhotoButtons(onPickPhoto, onTakePhoto, canTakePhoto, enabled, Modifier.weight(1f))
    }
  } else {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
      // Five photos are wider than a phone
      Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      ) {
        photoUris.forEachIndexed { index, uri ->
          key(uri) { PhotoThumbnail(uri, index, photoUris.size, { onRemovePhoto(uri) }, enabled) }
        }
      }
      if (canAddPhoto) {
        AddPhotoButtons(onPickPhoto, onTakePhoto, canTakePhoto, enabled)
      } else {
        Text(
            stringResource(R.string.pet_photo_limit_reached),
            style = jakarta(13, 16f, 500, SpottedTheme.colors.inkSoft),
            modifier = Modifier.testTag(PetPhotoPickerTestTags.LIMIT_MESSAGE),
        )
      }
    }
  }
}

/** Photo number [index] (from 0) of [count], with a button to remove it. */
@Composable
private fun PhotoThumbnail(
    uri: String,
    index: Int,
    count: Int,
    onRemove: () -> Unit,
    enabled: Boolean,
) {
  Box(
      Modifier.size(84.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(SpottedTheme.colors.inputBackground)
  ) {
    AsyncImage(
        model = uri,
        contentDescription = stringResource(R.string.pet_photo_description, index + 1, count),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(84.dp).testTag(PetPhotoPickerTestTags.preview(index)),
    )
    val removeLabel = stringResource(R.string.pet_photo_remove, index + 1)
    // The touch target is larger than the round button it shows
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.align(Alignment.TopEnd)
                .size(48.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = removeLabel }
                .testTag(PetPhotoPickerTestTags.removeButton(index)),
    ) {
      Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(24.dp).clip(CircleShape).background(SpottedTheme.colors.surface),
      ) {
        Text(
            "×",
            style = jakarta(16, 18f, 700, SpottedTheme.colors.inkSoft),
            modifier = Modifier.clearAndSetSemantics {},
        )
      }
    }
  }
}

@Composable
private fun AddPhotoButtons(
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    canTakePhoto: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
    PhotoButton(
        stringResource(R.string.pet_photo_upload),
        PetPhotoPickerTestTags.ADD_BUTTON,
        onPickPhoto,
        enabled,
    )
    if (canTakePhoto) {
      PhotoButton(
          stringResource(R.string.photo_take),
          PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON,
          onTakePhoto,
          enabled,
      )
    }
  }
}

@Composable
private fun PhotoButton(text: String, testTag: String, onClick: () -> Unit, enabled: Boolean) {
  val shape = RoundedCornerShape(14.dp)
  Box(
      contentAlignment = Alignment.Center,
      modifier =
          Modifier.fillMaxWidth()
              .clip(shape)
              .background(SpottedTheme.colors.surface)
              .border(1.5.dp, SpottedTheme.colors.buttonBorder, shape)
              .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
              .padding(vertical = 12.dp)
              .testTag(testTag),
  ) {
    Text(text, style = jakarta(13, 16f, 700, SpottedTheme.colors.inkSoft))
  }
}
