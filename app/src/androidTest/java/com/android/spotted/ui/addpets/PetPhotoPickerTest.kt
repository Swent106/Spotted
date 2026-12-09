// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.ui.components.CameraPhotoFile
import com.android.spotted.ui.components.rememberPhotoPickerActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private object PhotoPickerActionTestTags {
  const val GALLERY = "gallery"
  const val CAMERA = "camera"
  const val PICKER_STATE = "picker_state"
}

class PetPhotoPickerTest {

  @get:Rule val composeRule = createComposeRule()

  private val context = InstrumentationRegistry.getInstrumentation().targetContext

  // ---------- Stateless content: rendering and callbacks ----------

  private var pickCalls = 0
  private var takeCalls = 0
  private val removed = mutableListOf<String>()

  private fun setContent(
      photoUris: List<String>,
      canTakePhoto: Boolean = true,
      canAddPhoto: Boolean = true,
  ) {
    composeRule.setContent {
      PetPhotoPickerContent(
          photoUris = photoUris,
          canAddPhoto = canAddPhoto,
          onPickPhoto = { pickCalls++ },
          onTakePhoto = { takeCalls++ },
          onRemovePhoto = { removed += it },
          canTakePhoto = canTakePhoto,
      )
    }
  }

  @Test
  fun withoutPhoto_showsAddAndTakeButtonsOnly() {
    setContent(photoUris = emptyList())

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).assertIsDisplayed()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).assertIsDisplayed()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.preview(0)).assertDoesNotExist()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.removeButton(0)).assertDoesNotExist()
  }

  @Test
  fun addButton_requestsThePicker() {
    setContent(photoUris = emptyList())

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).performClick()

    assertEquals(1, pickCalls)
    assertEquals(0, takeCalls)
  }

  @Test
  fun takePhotoButton_requestsTheCamera() {
    setContent(photoUris = emptyList())

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).performClick()

    assertEquals(1, takeCalls)
    assertEquals(0, pickCalls)
  }

  @Test
  fun withoutCamera_takePhotoButtonIsHidden() {
    setContent(photoUris = emptyList(), canTakePhoto = false)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).assertIsDisplayed()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).assertDoesNotExist()
  }

  @Test
  fun withPhotos_showsEachOneWithItsRemoveButtonAndTheAddButtons() {
    setContent(photoUris = uris(3))

    repeat(3) { index ->
      preview(index).performScrollTo().assertIsDisplayed()
      preview(index).assertContentDescriptionEquals("Pet photo ${index + 1} of 3")
      removeButton(index).assertIsDisplayed()
    }
    preview(3).assertDoesNotExist()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).assertIsDisplayed()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).assertIsDisplayed()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.LIMIT_MESSAGE).assertDoesNotExist()
  }

  @Test
  fun whenNoPhotoCanBeAdded_showsAMessageInsteadOfTheAddButtons() {
    setContent(photoUris = uris(5), canAddPhoto = false)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.LIMIT_MESSAGE).assertIsDisplayed()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).assertDoesNotExist()
    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).assertDoesNotExist()
    // The last photo is off screen until the row is scrolled
    removeButton(4).performScrollTo().performClick()
    assertEquals(listOf(uris(5).last()), removed)
  }

  private fun uris(count: Int) = List(count) { "content://test/$it.jpg" }

  private fun preview(index: Int) = composeRule.onNodeWithTag(PetPhotoPickerTestTags.preview(index))

  private fun removeButton(index: Int) =
      composeRule.onNodeWithTag(PetPhotoPickerTestTags.removeButton(index))

  @Test
  fun withPhoto_takePhotoButtonRequestsTheCamera() {
    setContent(photoUris = listOf("content://test/photo.jpg"))

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).performClick()

    assertEquals(1, takeCalls)
    assertEquals(0, pickCalls)
    assertTrue(removed.isEmpty())
  }

  @Test
  fun withPhoto_addButtonRequestsThePickerAgain() {
    setContent(photoUris = uris(1))

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).performClick()

    assertEquals(1, pickCalls)
    assertTrue(removed.isEmpty())
  }

  @Test
  fun removeButton_removesOnlyItsPhoto() {
    setContent(photoUris = uris(3))

    removeButton(1).performClick()

    assertEquals(listOf(uris(3)[1]), removed)
    assertEquals(0, pickCalls)
  }

  // ---------- PetPhotoPicker wired to the system picker and the camera app ----------

  /**
   * Replaces the real system activities (Photo Picker, camera app): when one is launched, it
   * records the contract and input, then immediately answers with [result].
   * - Photo Picker: a Uri = photo chosen, null = cancelled.
   * - Camera: true = photo saved, false = cancelled.
   */
  private class FakeActivityRegistry(
      var result: Any?,
      private val launchFailure: ActivityNotFoundException? = null,
      private val autoDispatch: Boolean = true,
  ) : ActivityResultRegistry() {
    val launchedContracts = mutableListOf<ActivityResultContract<*, *>>()
    val launchedInputs = mutableListOf<Any?>()
    private var pendingResult: (() -> Unit)? = null

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
      launchedContracts += contract
      launchedInputs += input
      launchFailure?.let { throw it }
      val dispatch: () -> Unit = {
        @Suppress("UNCHECKED_CAST") dispatchResult(requestCode, result as O)
        Unit
      }
      if (autoDispatch) dispatch() else pendingResult = dispatch
    }

    fun dispatchPendingResult() {
      val dispatch = requireNotNull(pendingResult)
      pendingResult = null
      dispatch()
    }
  }

  @Test
  fun picker_ignoresSecondLaunchAndClearsPickingStateOnCancel() {
    val registry = FakeActivityRegistry(result = null, autoDispatch = false)
    val owner =
        object : ActivityResultRegistryOwner {
          override val activityResultRegistry: ActivityResultRegistry = registry
        }

    composeRule.setContent {
      CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
        val actions =
            rememberPhotoPickerActions(
                onPhotoSelected = {},
                onCameraUnavailable = {},
            )
        Column {
          Button(
              onClick = actions.pickFromGallery,
              modifier = Modifier.testTag(PhotoPickerActionTestTags.GALLERY),
          ) {
            Text("Gallery")
          }
          Button(
              onClick = actions.takePhoto,
              modifier = Modifier.testTag(PhotoPickerActionTestTags.CAMERA),
          ) {
            Text("Camera")
          }
          Text(
              if (actions.isPicking) "picking" else "idle",
              Modifier.testTag(PhotoPickerActionTestTags.PICKER_STATE),
          )
        }
      }
    }

    composeRule.onNodeWithTag(PhotoPickerActionTestTags.GALLERY).performClick()
    composeRule.onNodeWithTag(PhotoPickerActionTestTags.CAMERA).performClick()

    assertEquals(1, registry.launchedInputs.size)
    composeRule.onNodeWithTag(PhotoPickerActionTestTags.PICKER_STATE).assertTextEquals("picking")

    composeRule.runOnUiThread { registry.dispatchPendingResult() }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag(PhotoPickerActionTestTags.PICKER_STATE).assertTextEquals("idle")
    registry.result = false
    composeRule.onNodeWithTag(PhotoPickerActionTestTags.CAMERA).performClick()
    assertEquals(2, registry.launchedInputs.size)
    composeRule.runOnUiThread { registry.dispatchPendingResult() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag(PhotoPickerActionTestTags.PICKER_STATE).assertTextEquals("idle")
  }

  /** Every photo PetPhotoPicker sends to onPhotoAdded. */
  private val selections = mutableListOf<String>()

  private fun setPicker(
      photoUris: List<String>,
      registry: FakeActivityRegistry,
      onPhotoError: () -> Unit = {},
  ) {
    val owner =
        object : ActivityResultRegistryOwner {
          override val activityResultRegistry: ActivityResultRegistry = registry
        }
    composeRule.setContent {
      CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
        PetPhotoPicker(
            photoUris = photoUris,
            canAddPhoto = true,
            onPhotoAdded = { selections += it },
            onPhotoRemoved = { removed += it },
            onPhotoError = onPhotoError,
            // CI emulators may have no camera: force the button so the wiring is always tested.
            canTakePhoto = true,
        )
      }
    }
  }

  // Gallery

  @Test
  fun choosingAPhoto_sendsItsUriToOnPhotoAdded() {
    val registry = FakeActivityRegistry(result = Uri.parse("content://media/picked/1"))
    setPicker(photoUris = emptyList(), registry = registry)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).performClick()
    composeRule.waitForIdle()

    assertEquals(listOf("content://media/picked/1"), selections)
  }

  @Test
  fun picker_isLaunchedForImagesOnly() {
    val registry = FakeActivityRegistry(result = null)
    setPicker(photoUris = emptyList(), registry = registry)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).performClick()
    composeRule.waitForIdle()

    val request = registry.launchedInputs.single() as PickVisualMediaRequest
    assertEquals(PickVisualMedia.ImageOnly, request.mediaType)
  }

  @Test
  fun cancellingThePicker_doesNotReportASelection() {
    val registry = FakeActivityRegistry(result = null)
    val owner =
        object : ActivityResultRegistryOwner {
          override val activityResultRegistry: ActivityResultRegistry = registry
        }
    val selections = mutableListOf<Uri?>()

    composeRule.setContent {
      CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
        val actions =
            rememberPhotoPickerActions(
                onPhotoSelected = { selections += it },
                onCameraUnavailable = {},
            )
        androidx.compose.foundation.layout.Box(
            Modifier.clickable(onClick = actions.pickFromGallery)
                .testTag(PhotoPickerActionTestTags.GALLERY)
        )
      }
    }

    composeRule.onNodeWithTag(PhotoPickerActionTestTags.GALLERY).performClick()
    composeRule.waitForIdle()

    assertTrue(selections.isEmpty())
  }

  @Test
  fun cancellingThePicker_withAPhoto_addsNothing() {
    val registry = FakeActivityRegistry(result = null)
    setPicker(photoUris = listOf("content://test/current.jpg"), registry = registry)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.ADD_BUTTON).performClick()
    composeRule.waitForIdle()

    assertEquals(1, registry.launchedInputs.size) // the picker did open
    assertTrue(selections.isEmpty()) // but nothing was sent: the photos stay the same
  }

  @Test
  fun removeButton_sendsItsPhotoToOnPhotoRemoved() {
    val registry = FakeActivityRegistry(result = null)
    setPicker(photoUris = listOf("content://test/current.jpg"), registry = registry)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.removeButton(0)).performClick()
    composeRule.waitForIdle()

    assertEquals(listOf("content://test/current.jpg"), removed)
    assertTrue(selections.isEmpty())
    assertTrue(registry.launchedInputs.isEmpty()) // removing never opens anything
  }

  // Camera

  @Test
  fun takePhoto_launchesCameraWithAFileProviderUri() {
    val registry = FakeActivityRegistry(result = false)
    setPicker(photoUris = emptyList(), registry = registry)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).performClick()
    composeRule.waitForIdle()

    assertTrue(registry.launchedContracts.single() is TakePicture)
    val target = registry.launchedInputs.single() as Uri
    assertEquals("content", target.scheme)
    assertEquals(CameraPhotoFile.authority(context), target.authority)
  }

  @Test
  fun cameraUnavailable_notifiesTheScreen() {
    var errorReported = false
    val registry =
        FakeActivityRegistry(
            result = null,
            launchFailure = ActivityNotFoundException(),
        )
    setPicker(photoUris = emptyList(), registry = registry, onPhotoError = { errorReported = true })

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).performClick()
    composeRule.waitForIdle()

    assertTrue(errorReported)
    assertTrue(selections.isEmpty())
  }

  @Test
  fun takingAPhoto_sendsTheFileUriToOnPhotoAdded() {
    val registry = FakeActivityRegistry(result = true)
    setPicker(photoUris = emptyList(), registry = registry)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).performClick()
    composeRule.waitForIdle()

    val target = registry.launchedInputs.single() as Uri
    assertEquals(listOf(target.toString()), selections)
  }

  @Test
  fun cancellingTheCamera_addsNothing() {
    val registry = FakeActivityRegistry(result = false)
    setPicker(photoUris = listOf("content://test/current.jpg"), registry = registry)

    composeRule.onNodeWithTag(PetPhotoPickerTestTags.TAKE_PHOTO_BUTTON).performClick()
    composeRule.waitForIdle()

    assertEquals(1, registry.launchedInputs.size) // the camera did open
    assertTrue(selections.isEmpty()) // but nothing was sent: the photos stay the same
  }

  // ---------- CameraPhotoFile ----------

  @Test
  fun newPhotoUri_createsAWritableFileSharedByOurProvider() {
    val uri = CameraPhotoFile.newPhotoUri(context)

    assertEquals(CameraPhotoFile.authority(context), uri.authority)
    // The camera app writes through this URI; check we can too.
    requireNotNull(context.contentResolver.openOutputStream(uri)).use {
      it.write(byteArrayOf(1, 2, 3))
    }
    requireNotNull(context.contentResolver.openInputStream(uri)).use {
      assertEquals(3, it.readBytes().size)
    }

    context.contentResolver.delete(uri, null, null)
  }

  @Test
  fun newPhotoUri_givesEachPhotoItsOwnFile() {
    val first = CameraPhotoFile.newPhotoUri(context)
    val second = CameraPhotoFile.newPhotoUri(context)

    assertTrue(first != second)

    context.contentResolver.delete(first, null, null)
    context.contentResolver.delete(second, null, null)
  }
}
