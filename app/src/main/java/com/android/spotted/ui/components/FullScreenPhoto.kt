// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.android.spotted.R
import com.android.spotted.ui.theme.jakarta
import kotlin.math.min

object FullScreenPhotoTestTags {
  const val SCREEN = "fullScreenPhoto"
  /** The photos, one per page: swipe to go to the next one. */
  const val PAGER = "fullScreenPhoto_pager"
  /** Each photo; with several, only the one on screen is composed once the pager settles. */
  const val IMAGE = "fullScreenPhoto_image"
  /** "2 / 3", only with several photos. */
  const val POSITION = "fullScreenPhoto_position"
  const val CLOSE = "fullScreenPhoto_close"
}

/**
 * The photos at [urls] over the whole screen, on black, to look at them closely: swipe to go from
 * one to the next; pinch to zoom (up to ×5) and drag to move, double tap to zoom in or back out.
 * [contentDescriptions] has one entry per photo. "✕" and the system Back call [onClose].
 *
 * The images are loaded at their original size, not at the size of the screen, so zooming shows
 * their real details.
 */
@Composable
fun FullScreenPhotos(urls: List<String>, contentDescriptions: List<String>, onClose: () -> Unit) {
  Dialog(
      onDismissRequest = onClose,
      properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    val pagerState = rememberPagerState { urls.size }
    val closeDescription = stringResource(R.string.full_screen_photo_close)
    Box(Modifier.fillMaxSize().background(Color.Black).testTag(FullScreenPhotoTestTags.SCREEN)) {
      HorizontalPager(
          state = pagerState,
          modifier = Modifier.fillMaxSize().testTag(FullScreenPhotoTestTags.PAGER),
      ) { page ->
        ZoomablePhoto(urls[page], contentDescriptions[page])
      }
      if (urls.size > 1) {
        Text(
            "${pagerState.currentPage + 1} / ${urls.size}",
            style = jakarta(14, 18f, 600, Color.White),
            modifier =
                Modifier.align(Alignment.TopStart)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag(FullScreenPhotoTestTags.POSITION),
        )
      }
      IconButton(
          onClick = onClose,
          modifier =
              Modifier.align(Alignment.TopEnd)
                  .padding(16.dp)
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.5f))
                  .semantics { this.contentDescription = closeDescription }
                  .testTag(FullScreenPhotoTestTags.CLOSE),
      ) {
        Text("✕", style = jakarta(20, 24f, 700, Color.White))
      }
    }
  }
}

/** One photo of [FullScreenPhotos], with its own zoom: the next page starts back at ×1. */
@Composable
private fun ZoomablePhoto(url: String, contentDescription: String) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  var screen by remember { mutableStateOf(Size.Zero) }
  var photo by remember { mutableStateOf(Size.Unspecified) }
  // Zooms to [newScale] around [focus] (on the screen), moved by [pan], within the photo's edges
  fun zoom(newScale: Float, focus: Offset, pan: Offset = Offset.Zero) {
    val clamped = newScale.coerceIn(MIN_ZOOM, MAX_ZOOM)
    offset =
        zoomedOffset(
            offset,
            scale,
            clamped,
            focus - screen.center,
            pan,
            fittedSize(photo, screen),
            screen,
        )
    scale = clamped
  }
  AsyncImage(
      model = ImageRequest.Builder(LocalContext.current).data(url).size(CoilSize.ORIGINAL).build(),
      contentDescription = contentDescription,
      contentScale = ContentScale.Fit,
      onState = { state ->
        if (state is AsyncImagePainter.State.Success) photo = state.painter.intrinsicSize
      },
      modifier =
          Modifier.fillMaxSize()
              .onSizeChanged { screen = it.toSize() }
              .pointerInput(Unit) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false)
                  do {
                    val event = awaitPointerEvent()
                    val fingers = event.changes.count { it.pressed }
                    // One finger at ×1 is a swipe to the next photo: it is left to the pager
                    if (fingers > 1 || (fingers == 1 && scale > MIN_ZOOM)) {
                      zoom(
                          scale * event.calculateZoom(),
                          event.calculateCentroid(),
                          event.calculatePan(),
                      )
                      event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                  } while (event.changes.any { it.pressed })
                }
              }
              .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                      zoom(if (scale > MIN_ZOOM) MIN_ZOOM else DOUBLE_TAP_ZOOM, tap)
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
}

/**
 * The translation of a photo zoomed from [scale] to [newScale]: the point under [focus] (from the
 * screen's centre, e.g. between the fingers) stays where it is, then the photo moves by [pan]. The
 * result is kept so the zoomed photo ([photo] is its size at ×1) never leaves an edge of [screen]
 * open, and stays centred on an axis where it is smaller than the screen (so at ×1, always).
 */
internal fun zoomedOffset(
    offset: Offset,
    scale: Float,
    newScale: Float,
    focus: Offset,
    pan: Offset,
    photo: Size,
    screen: Size,
): Offset {
  val zoom = newScale / scale
  val moved = focus * (1 - zoom) + offset * zoom + pan
  val maxX = ((photo.width * newScale - screen.width) / 2).coerceAtLeast(0f)
  val maxY = ((photo.height * newScale - screen.height) / 2).coerceAtLeast(0f)
  return Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
}

/** [photo] fitted in [screen] ([ContentScale.Fit]); the whole screen while the photo is unknown. */
internal fun fittedSize(photo: Size, screen: Size): Size {
  if (photo.isUnspecified || photo.width <= 0f || photo.height <= 0f) return screen
  val ratio = min(screen.width / photo.width, screen.height / photo.height)
  return Size(photo.width * ratio, photo.height * ratio)
}

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
