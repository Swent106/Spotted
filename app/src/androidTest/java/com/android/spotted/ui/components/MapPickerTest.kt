// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.spotted.model.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

class MapPickerTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun setContent(
      location: Location?,
      radiusKm: Int? = 3,
      onLocationChange: (Location) -> Unit = {},
  ) {
    composeTestRule.setContent {
      MapPicker(
          location = location,
          radiusKm = radiusKm,
          onLocationChange = onLocationChange,
          modifier = Modifier.fillMaxWidth().height(200.dp),
      )
    }
  }

  @Test
  fun noLocation_showsMapAndHint_withoutRadiusLabel() {
    setContent(location = null)

    composeTestRule.onNodeWithTag(MapPickerTestTags.MAP).assertIsDisplayed()
    composeTestRule
        .onNodeWithTag(MapPickerTestTags.HINT, useUnmergedTree = true)
        .assertTextEquals("Tap the map to place a pin")
    composeTestRule
        .onNodeWithTag(MapPickerTestTags.RADIUS_LABEL, useUnmergedTree = true)
        .assertDoesNotExist()
  }

  @Test
  fun withLocation_showsRadiusLabel_insteadOfHint() {
    setContent(location = DefaultMapCenter, radiusKm = 5)

    composeTestRule
        .onNodeWithTag(MapPickerTestTags.RADIUS_LABEL, useUnmergedTree = true)
        .assertTextEquals("Within 5 km")
    composeTestRule
        .onNodeWithTag(MapPickerTestTags.HINT, useUnmergedTree = true)
        .assertDoesNotExist()
  }

  @Test
  fun withoutRadius_showsPinPickerHint() {
    setContent(location = DefaultMapCenter, radiusKm = null)

    composeTestRule
        .onNodeWithTag(MapPickerTestTags.HINT, useUnmergedTree = true)
        .assertTextEquals("Tap the map to place a pin")
    composeTestRule
        .onNodeWithTag(MapPickerTestTags.RADIUS_LABEL, useUnmergedTree = true)
        .assertDoesNotExist()
  }

  @Test
  fun customTexts_areShown() {
    composeTestRule.setContent {
      MapPicker(
          location = DefaultMapCenter,
          radiusKm = 10,
          onLocationChange = {},
          modifier = Modifier.fillMaxWidth().height(200.dp),
          radiusLabel = { "Alerts within $it km" },
      )
    }

    composeTestRule
        .onNodeWithTag(MapPickerTestTags.RADIUS_LABEL, useUnmergedTree = true)
        .assertTextEquals("Alerts within 10 km")
  }

  @Test
  fun tappingTheMap_reportsTheTappedLocation() {
    var tapped: Location? = null
    setContent(location = null, onLocationChange = { tapped = it })

    composeTestRule.onNodeWithTag(MapPickerTestTags.MAP).performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) { tapped != null }

    // The click lands on the centre of the map, which shows DefaultMapCenter when no location is
    // set. The tolerance (~1 km) covers rounding to the nearest pixel.
    val location = tapped!!
    assertEquals(DefaultMapCenter.latitude, location.latitude, COORDINATE_TOLERANCE)
    assertEquals(DefaultMapCenter.longitude, location.longitude, COORDINATE_TOLERANCE)
  }

  @Test
  fun tappingPinOnlyMap_reportsTheTappedLocation() {
    var tapped: Location? = null
    setContent(location = null, radiusKm = null, onLocationChange = { tapped = it })

    composeTestRule.onNodeWithTag(MapPickerTestTags.MAP).performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) { tapped != null }

    val location = tapped ?: error("Map tap did not report a location")
    assertEquals(DefaultMapCenter.latitude, location.latitude, COORDINATE_TOLERANCE)
    assertEquals(DefaultMapCenter.longitude, location.longitude, COORDINATE_TOLERANCE)
  }

  @Test
  fun createMapView_showsASingleWorld_andStopsAtItsEdges() {
    lateinit var mapView: MapView
    composeTestRule.setContent {
      AndroidView(
          factory = { context -> createMapView(context).also { mapView = it } },
          modifier = Modifier.size(300.dp),
      )
    }

    composeTestRule.runOnIdle {
      assertFalse("world repeated sideways", mapView.isHorizontalMapRepetitionEnabled)
      assertFalse("world repeated up and down", mapView.isVerticalMapRepetitionEnabled)
      mapView.controller.setZoom(0.0)
      mapView.controller.setCenter(GeoPoint(0.0, 179.9))
    }
    composeTestRule.waitForIdle()

    composeTestRule.runOnIdle {
      assertEquals(MIN_MAP_ZOOM, mapView.zoomLevelDouble, 0.0)
      // The east edge of the world stays at the edge of the map, so the centre can't reach it
      assertTrue(mapView.mapCenter.longitude < 179.0)
    }
  }

  private companion object {
    const val COORDINATE_TOLERANCE = 0.01
  }
}
