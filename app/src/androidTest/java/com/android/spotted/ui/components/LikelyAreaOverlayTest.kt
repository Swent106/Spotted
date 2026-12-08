// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.graphics.DashPathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.model.Location
import com.android.spotted.model.sighting.LikelyArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

/** The likely area drawn by [showLikelyArea]: dashed, under the pins, and never more than one. */
@RunWith(AndroidJUnit4::class)
class LikelyAreaOverlayTest {

  private fun onMap(check: (MapView) -> Unit) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.runOnMainSync { check(createMapView(instrumentation.targetContext)) }
  }

  private fun MapView.areas() =
      overlays.filterIsInstance<Polygon>().filter { it.id == LIKELY_AREA_OVERLAY_ID }

  @Test
  fun drawsALightDashedArea_underThePins() = onMap { map ->
    map.overlays.add(Marker(map))

    map.showLikelyArea(AREA, RED)

    val area = map.areas().single()
    assertSame(area, map.overlays.first())
    assertEquals(RED.toArgb(), area.outlinePaint.color)
    assertEquals(RED.copy(alpha = LIKELY_AREA_FILL_ALPHA).toArgb(), area.fillPaint.color)
    assertTrue(area.outlinePaint.pathEffect is DashPathEffect)
  }

  @Test
  fun aNewArea_replacesTheOld_andNoArea_removesIt_butNotTheOtherOverlays() = onMap { map ->
    val pin = Marker(map)
    map.overlays.add(pin)

    map.showLikelyArea(AREA, RED)
    map.showLikelyArea(AREA.copy(radiusMeters = 2_000.0), RED)
    assertEquals(1, map.areas().size)

    map.showLikelyArea(null, RED)
    assertTrue(map.areas().isEmpty())
    assertTrue(pin in map.overlays)
  }

  private companion object {
    val RED = Color(0xFFE5484D)
    val AREA = LikelyArea(center = Location(46.5197, 6.6323), radiusMeters = 400.0)
  }
}
