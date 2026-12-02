// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.android.spotted.ui.theme.jakarta

object FullScreenPhotoTestTags {
  const val SCREEN = "fullScreenPhoto"
  const val IMAGE = "fullScreenPhoto_image"
  const val CLOSE = "fullScreenPhoto_close"
}

/**
 * The photo at [url] over the whole screen, on black, to look at it closely: pinch to zoom (up to
 * ×5) and drag to move, double tap to zoom in or back out. "✕" and the system Back call [onClose].
 *
 * The image is loaded at its original size, not at the size of the screen, so zooming shows its
 * real details.
 */
@Composable
fun FullScreenPhoto(url: String, contentDescription: String, onClose: () -> Unit) {
  Dialog(
      onDismissRequest = onClose,
      properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().background(Color.Black).testTag(FullScreenPhotoTestTags.SCREEN)) {
      AsyncImage(
          model = ImageRequest.Builder(LocalContext.current).data(url).size(Size.ORIGINAL).build(),
          contentDescription = contentDescription,
          contentScale = ContentScale.Fit,
          modifier =
              Modifier.fillMaxSize()
                  .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                      scale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                      // Back to the centre once fully zoomed out
                      offset = if (scale == MIN_ZOOM) Offset.Zero else offset + pan
                    }
                  }
                  .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                          scale = if (scale > MIN_ZOOM) MIN_ZOOM else DOUBLE_TAP_ZOOM
                          offset = Offset.Zero
                        }
                    )
                  }
                  .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                  }
                  .testTag(FullScreenPhotoTestTags.IMAGE),
      )
      IconButton(
          onClick = onClose,
          modifier =
              Modifier.align(Alignment.TopEnd)
                  .padding(16.dp)
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.5f))
                  .semantics { this.contentDescription = "Close photo" }
                  .testTag(FullScreenPhotoTestTags.CLOSE),
      ) {
        Text("✕", style = jakarta(20, 24f, 700, Color.White))
      }
    }
  }
}

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
