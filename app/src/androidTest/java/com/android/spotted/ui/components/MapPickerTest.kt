// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.pressBack
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.android.spotted.model.Location
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

class MapPickerTest {

  // An activity rule, to reach the preview's MapView from the view tree
  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private fun setContent(
      location: Location?,
      radiusKm: Int = 3,
      onLocationChange: (Location) -> Unit = {},
  ) {
    composeTestRule.setContent {
      MapPicker(
          location = location,
          radiusKm = radiusKm,
          onLocationChange = onLocationChange,
          title = TITLE,
          modifier = Modifier.fillMaxWidth().height(200.dp),
      )
    }
  }

  private fun openFullScreen() {
    composeTestRule.onNodeWithTag(MapPickerTestTags.EXPAND).performClick()
    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertIsDisplayed()
  }

  /** A node with [text] on the full-screen map, not on the preview behind it. */
  private fun inFullScreen(text: String) =
      composeTestRule.onNode(
          hasText(text) and hasAnyAncestor(hasTestTag(MapPickerTestTags.FULL_SCREEN))
      )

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
  fun withoutRadius_showsPinPickerHint_andASinglePinWithoutACircle() {
    setContent(location = DefaultMapCenter, radiusKm = 0)

    composeTestRule
        .onNodeWithTag(MapPickerTestTags.HINT, useUnmergedTree = true)
        .assertTextEquals("Tap the map to place a pin")
    composeTestRule
        .onNodeWithTag(MapPickerTestTags.RADIUS_LABEL, useUnmergedTree = true)
        .assertDoesNotExist()
    val map = composeTestRule.runOnIdle { findMapView(composeTestRule.activity.window.decorView) }
    composeTestRule.runOnIdle {
      assertTrue("No circle should be drawn", map.overlays.none { it is Polygon })
      assertEquals(1, map.overlays.count { it is Marker })
    }
  }

  @Test
  fun customTexts_areShown() {
    composeTestRule.setContent {
      MapPicker(
          location = DefaultMapCenter,
          radiusKm = 10,
          onLocationChange = {},
          title = TITLE,
          modifier = Modifier.fillMaxWidth().height(200.dp),
          radiusLabel = { "Alerts within $it km" },
      )
    }

    composeTestRule
        .onNodeWithTag(MapPickerTestTags.RADIUS_LABEL, useUnmergedTree = true)
        .assertTextEquals("Alerts within 10 km")
  }

  @Test
  fun dragOnThePreview_scrollsThePage_andLeavesTheMapAndPinStill() {
    lateinit var scroll: ScrollState
    var tapped: Location? = null
    composeTestRule.setContent {
      scroll = rememberScrollState()
      Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        MapPicker(
            location = DefaultMapCenter,
            radiusKm = 3,
            onLocationChange = { tapped = it },
            title = TITLE,
            modifier = Modifier.fillMaxWidth().height(118.dp),
        )
        Spacer(Modifier.height(2000.dp))
      }
    }
    val map = composeTestRule.runOnIdle { findMapView(composeTestRule.activity.window.decorView) }
    val before = composeTestRule.runOnIdle { map.mapCenter.latitude }

    composeTestRule.onNodeWithTag(MapPickerTestTags.MAP).performTouchInput { swipeUp() }
    composeTestRule.waitForIdle()

    // #540: the same drag used to scroll the page and move the map at once. A drag is not a tap,
    // so it doesn't place the pin either
    assertTrue("The page should scroll", scroll.value > 0)
    assertEquals(before, composeTestRule.runOnIdle { map.mapCenter.latitude }, 0.0)
    assertEquals("A drag should not move the pin", null, tapped)
    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()
  }

  @Test
  fun expandButton_isAButtonLabelledForScreenReaders() {
    setContent(location = DefaultMapCenter)

    composeTestRule
        .onNodeWithTag(MapPickerTestTags.EXPAND)
        .assertIsDisplayed()
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        .assertContentDescriptionEquals("Open the map in full screen")
  }

  @Test
  fun tappingTheExpandButton_opensTheFullScreenMap_withoutPlacingThePin() {
    var tapped: Location? = null
    setContent(location = null, onLocationChange = { tapped = it })
    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()

    composeTestRule.onNodeWithTag(MapPickerTestTags.EXPAND).performClick()

    // #665: the button used to be a picture, so on Report a sighting the tap placed the pin
    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertIsDisplayed()
    composeTestRule.waitForIdle()
    assertEquals("The button should not place the pin", null, tapped)
  }

  @Test
  fun tappingTheExpandButton_opensTheMapInFullScreen_withItsTexts() {
    setContent(location = DefaultMapCenter, radiusKm = 3)
    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()

    openFullScreen()

    composeTestRule
        .onNodeWithTag(MapPickerTestTags.FULL_SCREEN_TITLE)
        .assertIsDisplayed()
        .assertTextEquals(TITLE)
    composeTestRule
        .onNodeWithTag(MapPickerTestTags.FULL_SCREEN_HINT)
        .assertIsDisplayed()
        .assertTextEquals("Tap the map to place a pin")
    inFullScreen("Within 3 km").assertIsDisplayed()
    composeTestRule.onNodeWithTag(MapPickerTestTags.DONE).assertIsDisplayed()
  }

  @Test
  fun tappingTheFullScreenMap_reportsTheTappedLocation() {
    var tapped: Location? = null
    setContent(location = null, onLocationChange = { tapped = it })
    openFullScreen()

    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) { tapped != null }

    // The click lands on the centre of the map, which shows DefaultMapCenter when no location is
    // set. The tolerance (~1 km) covers rounding to the nearest pixel.
    val location = tapped!!
    assertEquals(DefaultMapCenter.latitude, location.latitude, COORDINATE_TOLERANCE)
    assertEquals(DefaultMapCenter.longitude, location.longitude, COORDINATE_TOLERANCE)
  }

  @Test
  fun tappingThePreview_placesThePin_andDoesNotOpenTheFullScreen() {
    var tapped: Location? = null
    // With a circle, as on Edit profile and Report missing, where a tap used to open the full
    // screen wherever it landed (#665)
    setContent(location = null, radiusKm = 3, onLocationChange = { tapped = it })

    composeTestRule.onNodeWithTag(MapPickerTestTags.MAP).performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) { tapped != null }

    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()
    // The click lands on the centre of the preview, which shows DefaultMapCenter
    val location = tapped ?: error("Map tap did not report a location")
    assertEquals(DefaultMapCenter.latitude, location.latitude, COORDINATE_TOLERANCE)
    assertEquals(DefaultMapCenter.longitude, location.longitude, COORDINATE_TOLERANCE)
  }

  @Test
  fun tappingThePreviewWithoutARadius_placesThePin() {
    var tapped: Location? = null
    // As on Report a sighting and the found form
    setContent(location = null, radiusKm = 0, onLocationChange = { tapped = it })

    composeTestRule.onNodeWithTag(MapPickerTestTags.MAP).performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) { tapped != null }

    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()
    val location = tapped ?: error("Map tap did not report a location")
    assertEquals(DefaultMapCenter.latitude, location.latitude, COORDINATE_TOLERANCE)
    assertEquals(DefaultMapCenter.longitude, location.longitude, COORDINATE_TOLERANCE)
  }

  @Test
  fun tappingTheFullScreenMap_keepsTheUsersZoom() {
    var taps = 0
    composeTestRule.setContent {
      var location by remember { mutableStateOf(DefaultMapCenter) }
      MapPicker(
          location = location,
          radiusKm = 3,
          onLocationChange = {
            location = it
            taps++
          },
          title = TITLE,
          modifier = Modifier.fillMaxWidth().height(200.dp),
      )
    }
    openFullScreen()
    lateinit var map: MapView
    onView(isAssignableFrom(MapView::class.java)).inRoot(isDialog()).check { view, _ ->
      map = view as MapView
    }
    val zoomed = composeTestRule.runOnIdle {
      map.controller.setZoom(map.zoomLevelDouble + 3)
      map.zoomLevelDouble
    }

    // Away from the centre, so the pin really moves to a new place
    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).performTouchInput {
      click(Offset(centerX + 100f, centerY))
    }
    composeTestRule.waitUntil(timeoutMillis = 10_000) { taps == 1 }

    // The tap used to re-centre the map on the pin at the default zoom, undoing the user's zoom
    assertEquals(zoomed, composeTestRule.runOnIdle { map.zoomLevelDouble }, 0.01)
  }

  @Test
  fun done_closesTheFullScreenMap() {
    setContent(location = DefaultMapCenter)
    openFullScreen()

    composeTestRule.onNodeWithTag(MapPickerTestTags.DONE).performClick()

    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()
  }

  @Test
  fun systemBack_closesTheFullScreenMap() {
    setContent(location = DefaultMapCenter)
    openFullScreen()

    // Sent to the dialog's own window: Espresso.pressBack() goes to the focused window, which under
    // load can still be the activity behind the dialog
    onView(isRoot()).inRoot(isDialog()).perform(pressBack())

    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()
  }

  @Test
  fun createMapView_showsASingleWorld_andStopsAtItsEdges() {
    lateinit var mapView: MapView
    composeTestRule.setContent {
      AndroidView(
          factory = { context -> createMapView(context, darkTheme = false).also { mapView = it } },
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

  @Test
  fun mapTiles_areDarkInDarkTheme_andUnchangedInLightTheme() {
    var darkTheme by mutableStateOf(false)
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        // A new map for each theme, as when the screen is opened
        key(darkTheme) {
          MapPicker(
              location = null,
              radiusKm = 3,
              onLocationChange = {},
              title = TITLE,
              modifier = Modifier.fillMaxWidth().height(200.dp),
          )
        }
      }
    }

    assertMapIsLight("preview", previewMap())
    openFullScreen()
    assertMapIsLight("full screen", fullScreenMap())

    // The new key also closes the full-screen map
    darkTheme = true
    composeTestRule.onNodeWithTag(MapPickerTestTags.FULL_SCREEN).assertDoesNotExist()
    assertMapIsDark("preview", previewMap())
    openFullScreen()
    assertMapIsDark("full screen", fullScreenMap())
  }

  private fun assertMapIsLight(name: String, map: MapView) {
    val brightness = brightness(map)
    assertTrue("$name in light theme: $brightness", brightness > 0.6f)
  }

  private fun assertMapIsDark(name: String, map: MapView) {
    val brightness = brightness(map)
    assertTrue("$name in dark theme: $brightness", brightness < 0.4f)
  }

  /**
   * Average brightness (0 black, 1 white) of the middle of [map], away from the labels. The tiles
   * may not be loaded: osmdroid then draws a light placeholder, which goes through the same filter.
   */
  private fun brightness(map: MapView): Float {
    val bitmap = composeTestRule.runOnIdle {
      Bitmap.createBitmap(map.width, map.height, Bitmap.Config.ARGB_8888).also {
        map.draw(Canvas(it))
      }
    }
    val middle =
        (bitmap.width / 4 until bitmap.width * 3 / 4 step 8).flatMap { x ->
          (bitmap.height / 4 until bitmap.height * 3 / 4 step 8).map { y ->
            Color(bitmap.getPixel(x, y)).run { (red + green + blue) / 3 }
          }
        }
    return middle.average().toFloat()
  }

  private fun previewMap(): MapView = composeTestRule.runOnIdle {
    findMapView(composeTestRule.activity.window.decorView)
  }

  /** The map of the full-screen dialog, which has its own window. */
  private fun fullScreenMap(): MapView {
    lateinit var map: MapView
    onView(isRoot()).inRoot(isDialog()).check { root, _ -> map = findMapView(root) }
    return map
  }

  /** The only MapView under [view]. */
  private fun findMapView(view: View): MapView =
      checkNotNull(findMapViewOrNull(view)) { "No MapView on the screen" }

  private fun findMapViewOrNull(view: View): MapView? =
      view as? MapView
          ?: (view as? ViewGroup)?.let { group ->
            (0 until group.childCount).firstNotNullOfOrNull {
              findMapViewOrNull(group.getChildAt(it))
            }
          }

  private companion object {
    const val COORDINATE_TOLERANCE = 0.01
    const val TITLE = "Home location"
  }
}
