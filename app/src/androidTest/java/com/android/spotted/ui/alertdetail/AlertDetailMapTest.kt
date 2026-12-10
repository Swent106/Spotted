// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.ui.components.LIKELY_AREA_OVERLAY_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

/**
 * The real map at the top of Alert detail (Figma 07): centred on the last seen place with the pet's
 * pin there, a pin per sighting, the likely area, and free to pan.
 */
@RunWith(AndroidJUnit4::class)
class AlertDetailMapTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private val alert =
      Alert(
          id = "alert-map",
          petId = "pet-1",
          ownerId = "owner-1",
          lastKnownLocation = LAUSANNE,
          lostAtMillis = 1_700_000_000_000L,
          petName = "Luna",
          petSpecies = Species.CAT,
      )

  private val state = mutableStateOf(AlertDetailUiState(alert = alert))

  private fun show(initial: AlertDetailUiState) {
    state.value = initial
    composeTestRule.setContent { AlertDetailContent(state = state.value) }
    composeTestRule.waitForIdle()
  }

  private fun update(next: AlertDetailUiState) {
    composeTestRule.runOnIdle { state.value = next }
    composeTestRule.waitForIdle()
  }

  @Test
  fun isCentredOnTheLastSeenPlace_withThePetsPin_andFollowsANewPlace() {
    show(AlertDetailUiState(alert = alert))
    assertCentreAndPetPin(LAUSANNE)

    update(AlertDetailUiState(alert = alert.copy(lastKnownLocation = GENEVA)))
    assertCentreAndPetPin(GENEVA)
  }

  @Test
  fun showsAPinPerSighting_underThePetsPin_andTheLikelyArea() {
    show(AlertDetailUiState(alert = alert, sightings = listOf(NEWEST, OLDEST), likelyArea = AREA))

    onMap { map ->
      val markers = map.overlays.filterIsInstance<Marker>()
      assertEquals(
          listOf(sightingPinId(NEWEST.id), sightingPinId(OLDEST.id), PET_PIN_ID),
          markers.map { it.id },
      )
      assertAt(NEWEST.location, markers.first())
      // The area is drawn under every pin
      val area = map.overlays.single { it is Polygon && it.id == LIKELY_AREA_OVERLAY_ID }
      assertEquals(0, map.overlays.indexOf(area))
    }

    // Pins and area follow the state: replaced, not added to
    update(AlertDetailUiState(alert = alert))
    onMap { map ->
      assertEquals(listOf(PET_PIN_ID), map.overlays.filterIsInstance<Marker>().map { it.id })
      assertTrue(map.overlays.none { it is Polygon })
    }
  }

  @Test
  fun theUserCanPanIt_andANewSightingDoesNotBringItBack() {
    show(AlertDetailUiState(alert = alert, sightings = listOf(OLDEST)))

    composeTestRule.onNodeWithTag(AlertDetailTestTags.MAP).performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    val panned = settledLongitude()
    assertTrue("The map did not move: $panned", panned > LAUSANNE.longitude + DELTA)

    update(AlertDetailUiState(alert = alert, sightings = listOf(NEWEST, OLDEST)))
    assertEquals(panned, onMap { it.mapCenter.longitude }, DELTA)
  }

  @Test
  fun thePetsPin_isItsPhoto_orTheRedPinWithoutOne() {
    show(AlertDetailUiState(alert = alert))
    assertTrue(petPin().icon !is BitmapDrawable)

    // A photo from the app's own resources: loaded without network
    val photo = "android.resource://${composeTestRule.activity.packageName}/${R.drawable.hero_pin}"
    update(AlertDetailUiState(alert = alert.copy(petPhotoUrls = listOf(photo))))
    val sizePx =
        (PET_PHOTO_PIN_DP * composeTestRule.activity.resources.displayMetrics.density).toInt()
    composeTestRule.waitUntil(5_000) { (petPin().icon as? BitmapDrawable)?.bitmap?.width == sizePx }
    assertAt(LAUSANNE, petPin())
  }

  private fun petPin(): Marker = onMap { map ->
    map.overlays.filterIsInstance<Marker>().single { it.id == PET_PIN_ID }
  }

  private fun assertCentreAndPetPin(expected: Location) = onMap { map ->
    assertEquals(expected.latitude, map.mapCenter.latitude, DELTA)
    assertEquals(expected.longitude, map.mapCenter.longitude, DELTA)
    assertAt(expected, map.overlays.filterIsInstance<Marker>().single { it.id == PET_PIN_ID })
  }

  private fun assertAt(expected: Location, marker: Marker) {
    assertEquals(expected.latitude, marker.position.latitude, DELTA)
    assertEquals(expected.longitude, marker.position.longitude, DELTA)
  }

  /** The longitude of the map's centre, once a fling after a swipe has stopped moving it. */
  private fun settledLongitude(): Double {
    var previous = onMap { it.mapCenter.longitude }
    repeat(20) {
      Thread.sleep(150)
      val now = onMap { it.mapCenter.longitude }
      if (now == previous) return now
      previous = now
    }
    return previous
  }

  /** Runs [check] on the map on screen, on the UI thread, and returns its result. */
  private fun <T> onMap(check: (MapView) -> T): T {
    var result: T? = null
    composeTestRule.runOnUiThread {
      result = check(findMap(composeTestRule.activity.window.decorView)!!)
    }
    @Suppress("UNCHECKED_CAST")
    return result as T
  }

  private fun findMap(view: View): MapView? =
      view as? MapView
          ?: (view as? ViewGroup)?.let { group ->
            (0 until group.childCount).firstNotNullOfOrNull { findMap(group.getChildAt(it)) }
          }

  private companion object {
    // Latitude and longitude differ, so swapping them would fail the test
    val LAUSANNE = Location(46.5197, 6.6323)
    val GENEVA = Location(46.2044, 6.1432)
    const val DELTA = 0.0001
    val AREA = LikelyArea(center = Location(46.5210, 6.6340), radiusMeters = 400.0)
    val OLDEST = Sighting("oldest", "r1", Location(46.5230, 6.6290), 1_000L, Species.CAT)
    val NEWEST =
        OLDEST.copy(id = "newest", location = Location(46.5180, 6.6360), seenAtMillis = 2_000L)
  }
}
