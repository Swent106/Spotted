// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapZoomTest {

  @Test
  fun zoomFor_zoomsOutOneLevelEachTimeTheRadiusDoubles() {
    assertEquals(12.0f, zoomFor(1), 0.001f)
    assertEquals(zoomFor(1) - 1f, zoomFor(2), 0.001f)
    assertEquals(zoomFor(5) - 1f, zoomFor(10), 0.001f)
  }

  @Test
  fun zoomFor_largerRadius_isMoreZoomedOut() {
    val zooms = listOf(1, 3, 5, 10).map(::zoomFor)

    assertTrue(zooms.zipWithNext().all { (smaller, larger) -> larger < smaller })
  }

  @Test
  fun withoutARadius_bothMapsZoomOnThePin_insteadOfWithoutEnd() {
    // log2(0) is minus infinity, so a radius of 0 used to give an infinite zoom (#665)
    assertEquals(PIN_PICKER_ZOOM, zoomFor(0), 0f)
    assertEquals(PIN_PICKER_ZOOM, fullScreenZoomFor(0), 0f)
  }

  @Test
  fun fullScreenZoomFor_isAWholeLevel_aboutOneAndAHalfCloser() {
    // A fraction draws the tiles of the level below stretched, so the map looked blurry (#540)
    val expected = mapOf(1 to 14f, 3 to 12f, 5 to 11f, 10 to 10f)

    expected.forEach { (radiusKm, zoom) ->
      assertEquals("$radiusKm km", zoom, fullScreenZoomFor(radiusKm), 0f)
    }
  }
}
