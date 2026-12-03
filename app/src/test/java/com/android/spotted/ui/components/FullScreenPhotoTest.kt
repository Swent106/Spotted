// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

/** The zoom of [FullScreenPhoto]: [zoomedOffset] and [fittedSize], without a screen. */
class FullScreenPhotoTest {

  private val screen = Size(1000f, 2000f)

  @Test
  fun zoom_keepsThePointUnderTheFingersInPlace() {
    val focus = Offset(200f, -300f)
    val offset = zoomedOffset(Offset.Zero, 1f, 2f, focus, Offset.Zero, screen, screen)

    // The photo point under the fingers, (focus - offset) / scale, is the same before and after
    assertEquals((focus - Offset.Zero) / 1f, (focus - offset) / 2f)
  }

  @Test
  fun drag_stopsAtThePhotoEdges() {
    val offset =
        zoomedOffset(Offset.Zero, 2f, 2f, Offset.Zero, Offset(5000f, -5000f), screen, screen)

    // ×2 on a photo filling the screen: at most half the screen on each side
    assertEquals(Offset(500f, -1000f), offset)
  }

  @Test
  fun zoomingBackToOne_centresThePhoto() {
    val offset =
        zoomedOffset(Offset(400f, 700f), 3f, 1f, Offset(100f, 100f), Offset.Zero, screen, screen)

    assertEquals(Offset.Zero, offset)
  }

  @Test
  fun aPhotoShorterThanTheScreen_staysCentredVertically() {
    // A square photo fitted in a tall screen is 1000 x 1000; at ×1.5 it is 1500 x 1500
    val photo = fittedSize(Size(500f, 500f), screen)
    val offset =
        zoomedOffset(Offset.Zero, 1.5f, 1.5f, Offset.Zero, Offset(900f, 900f), photo, screen)

    assertEquals(Size(1000f, 1000f), photo)
    // 250 px wider than the screen on each side, but shorter than its 2000 px height
    assertEquals(Offset(250f, 0f), offset)
  }

  @Test
  fun anUnknownPhoto_fillsTheScreen() {
    assertEquals(screen, fittedSize(Size.Unspecified, screen))
  }
}
