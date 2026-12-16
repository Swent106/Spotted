// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyAlertUiStateTest {

  @Test
  fun mapSightings_hidesDismissedAndVotedFalse_keepsPendingAndConfirmed() {
    val pending = sighting("pending", SightingStatus.PENDING)
    val confirmed = sighting("confirmed", SightingStatus.CONFIRMED)
    val dismissed = sighting("dismissed", SightingStatus.DISMISSED)
    val votedFalse = sighting("voted-false", SightingStatus.VOTED_FALSE)

    val state = MyAlertUiState(sightings = listOf(pending, confirmed, dismissed, votedFalse))

    assertEquals(listOf(pending, confirmed), state.mapSightings)
  }

  @Test
  fun latestSightings_leaveHiddenOnesToTheirSection_keepDismissedGreyed() {
    val pending = sighting("pending", SightingStatus.PENDING)
    val dismissed = sighting("dismissed", SightingStatus.DISMISSED)
    val votedFalse = sighting("voted-false", SightingStatus.VOTED_FALSE)

    val state = MyAlertUiState(sightings = listOf(pending, dismissed, votedFalse))

    assertEquals(listOf(pending, dismissed), state.latestSightings)
    assertEquals(listOf(votedFalse), state.hiddenSightings)
  }

  @Test
  fun helperCount_countsReportersOfConfirmedSightings_onceEach_withoutTheOwner() {
    val state =
        MyAlertUiState(
            alert = ownerAlert,
            sightings =
                listOf(
                    sighting("a1", SightingStatus.CONFIRMED, reporterId = "anna"),
                    sighting("a2", SightingStatus.CONFIRMED, reporterId = "anna"),
                    sighting("b1", SightingStatus.CONFIRMED, reporterId = "ben"),
                    sighting("c1", SightingStatus.PENDING, reporterId = "carla"),
                    sighting("d1", SightingStatus.DISMISSED, reporterId = "dan"),
                    sighting("e1", SightingStatus.VOTED_FALSE, reporterId = "eve"),
                    sighting("own", SightingStatus.CONFIRMED, reporterId = ownerAlert.ownerId),
                ),
        )

    assertEquals(2, state.helperCount)
  }

  @Test
  fun helperCount_noAlertYet_isZero() {
    val state = MyAlertUiState(sightings = listOf(sighting("a1", SightingStatus.CONFIRMED)))

    assertEquals(0, state.helperCount)
  }

  @Test
  fun helperCount_noConfirmedSighting_isZero() {
    val state =
        MyAlertUiState(
            alert = ownerAlert,
            sightings = listOf(sighting("p", SightingStatus.PENDING)),
        )

    assertEquals(0, state.helperCount)
  }

  @Test
  fun canModerate_anyReporterButTheOwner_andOnlyWithAnAlert() {
    val helper = sighting("h", SightingStatus.PENDING, reporterId = "helper")
    val own = sighting("own", SightingStatus.PENDING, reporterId = ownerAlert.ownerId)
    val state = MyAlertUiState(alert = ownerAlert, sightings = listOf(helper, own))

    assertTrue(state.canModerate(helper))
    assertFalse(state.canModerate(own))
    assertFalse(MyAlertUiState(sightings = listOf(helper)).canModerate(helper))
  }

  private val ownerAlert =
      Alert(
          id = "alert-1",
          petId = "milo",
          ownerId = "owner",
          lastKnownLocation = Location(46.52, 6.63),
          lostAtMillis = 0L,
          petName = "Milo",
          petSpecies = Species.DOG,
      )

  private fun sighting(id: String, status: SightingStatus, reporterId: String = "helper") =
      Sighting(
          id = id,
          reporterId = reporterId,
          location = Location(46.52, 6.63),
          seenAtMillis = 1_000L,
          species = Species.DOG,
          alertId = "alert-1",
          status = status,
      )
}
