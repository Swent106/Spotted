// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.smartlocation.Confidence
import com.android.spotted.model.smartlocation.SmartLocationSuggestion
import com.android.spotted.ui.myalert.SmartLocationButton.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What Smart location shows on My alert for each state (the pin is drawn by osmdroid). */
class SmartLocationTest {

  @Test
  fun noLikelyArea_noButton_noPin() {
    val state = READY.copy(likelyArea = null)

    assertNull(smartLocationButtonOf(state))
    assertNull(smartSpotOf(state))
  }

  @Test
  fun ready_asks() {
    assertEquals(SmartLocationButton("Smart location", Mode.ASK), smartLocationButtonOf(READY))
  }

  @Test
  fun loading_showsTheSpinner() {
    val state = READY.copy(smartLocation = SmartLocationState.Loading)

    assertEquals(
        SmartLocationButton("Finding a likely spot…", Mode.LOADING),
        smartLocationButtonOf(state),
    )
  }

  @Test
  fun suggested_asksAgain_andPinsThePlace() {
    val state = READY.copy(smartLocation = SUGGESTED)

    assertEquals(SmartLocationButton("Ask again", Mode.ASK), smartLocationButtonOf(state))
    assertEquals(SmartSpot(PARK.location, isStale = false), smartSpotOf(state))
  }

  @Test
  fun newConfirmedSighting_makesItOutOfDate() {
    val other = CONFIRMED.copy(id = "s2")
    val state = READY.copy(sightings = listOf(CONFIRMED, other), smartLocation = SUGGESTED)

    assertEquals(SmartLocationButton("Update", Mode.UPDATE), smartLocationButtonOf(state))
    assertEquals(SmartSpot(PARK.location, isStale = true), smartSpotOf(state))
  }

  @Test
  fun failed_canAskAgain_withoutPin() {
    val state = READY.copy(smartLocation = SmartLocationState.Failed("Smart location failed."))

    assertEquals(SmartLocationButton("Smart location", Mode.ASK), smartLocationButtonOf(state))
    assertNull(smartSpotOf(state))
  }

  @Test
  fun closedAlert_noButton() {
    val state = READY.copy(alert = READY.alert?.copy(status = AlertStatus.CLOSED))

    assertNull(smartLocationButtonOf(state))
  }

  @Test
  fun title_isTheName_orWhatThePlaceIs() {
    assertEquals("Parc Bertrand", smartLocationTitle(PARK))
    assertEquals("A field", smartLocationTitle(PARK.copy(kind = PlaceKind.FIELD, name = null)))
    assertEquals("Water", smartLocationTitle(PARK.copy(kind = PlaceKind.WATER, name = null)))
  }

  @Test
  fun confidence_label() {
    assertEquals("Medium confidence", confidenceLabel(Confidence.MEDIUM))
    assertEquals("High confidence", confidenceLabel(Confidence.HIGH))
  }

  private companion object {
    val CONFIRMED =
        Sighting(
            "s1",
            "marc",
            Location(46.193, 6.158),
            0L,
            Species.CAT,
            status = SightingStatus.CONFIRMED,
        )
    val PARK = Place(PlaceKind.PARK, "Parc Bertrand", Location(46.194, 6.159), 150, "NE")
    val SUGGESTED =
        SmartLocationState.Suggested(
            SmartLocationSuggestion(PARK, Confidence.MEDIUM, "Shy cats hide under cover."),
            basedOn = setOf("s1"),
        )
    val READY =
        MyAlertUiState(
            alert =
                Alert(
                    "a",
                    "p",
                    "o",
                    Location(46.19, 6.158),
                    0L,
                    petName = "Milo",
                    petSpecies = Species.CAT,
                ),
            sightings = listOf(CONFIRMED),
            likelyArea = LikelyArea(Location(46.193, 6.158), 400.0),
            isLoading = false,
        )
  }
}
