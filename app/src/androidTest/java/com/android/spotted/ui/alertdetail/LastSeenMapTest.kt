// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * The real map of the "Last seen area": centred on the last known location with one pin there,
 * following a new location, and not moved by the user's swipes.
 */
@RunWith(AndroidJUnit4::class)
class LastSeenMapTest {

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

  private fun showAlert() {
    composeTestRule.setContent { AlertDetailContent(state = state.value) }
    composeTestRule.onNodeWithTag(AlertDetailTestTags.MAP).performScrollTo()
    composeTestRule.waitForIdle()
  }

  @Test
  fun map_isCentredOnTheLastKnownLocation_withOnePinThere_andFollowsANewLocation() {
    showAlert()

    assertCentreAndPin(LAUSANNE)

    composeTestRule.runOnIdle {
      state.value = AlertDetailUiState(alert = alert.copy(lastKnownLocation = GENEVA))
    }
    composeTestRule.waitForIdle()

    assertCentreAndPin(GENEVA)
  }

  @Test
  fun swipingTheMap_doesNotMoveIt() {
    showAlert()

    composeTestRule.onNodeWithTag(AlertDetailTestTags.OPEN_MAP).performTouchInput { swipeLeft() }
    composeTestRule.onNodeWithTag(AlertDetailTestTags.OPEN_MAP).performTouchInput { swipeRight() }
    composeTestRule.waitForIdle()

    assertCentreAndPin(LAUSANNE)
  }

  /** The map is centred on [expected], with a single pin exactly there. */
  private fun assertCentreAndPin(expected: Location) {
    composeTestRule.runOnUiThread {
      val map = mapView()
      assertEquals(expected.latitude, map.mapCenter.latitude, DELTA)
      assertEquals(expected.longitude, map.mapCenter.longitude, DELTA)
      val pin = map.overlays.filterIsInstance<Marker>().single()
      assertEquals(expected.latitude, pin.position.latitude, DELTA)
      assertEquals(expected.longitude, pin.position.longitude, DELTA)
    }
  }

  /** The map currently on screen. */
  private fun mapView(): MapView =
      checkNotNull(findMap(composeTestRule.activity.window.decorView)) { "No map on screen" }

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
  }
}
