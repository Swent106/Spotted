// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.thanks

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpersTest {

  @Test
  fun helpSightings_keepOnlyConfirmedOnesFromOtherPeople() {
    val confirmed = sighting("confirmed", "anna", SightingStatus.CONFIRMED)
    val sightings =
        listOf(
            confirmed,
            sighting("pending", "ben", SightingStatus.PENDING),
            sighting("dismissed", "carla", SightingStatus.DISMISSED),
            sighting("voted-false", "dan", SightingStatus.VOTED_FALSE),
            sighting("own", OWNER, SightingStatus.CONFIRMED),
        )

    assertEquals(listOf(confirmed), helpSightingsOf(sightings, OWNER))
  }

  @Test
  fun helperIds_countEachReporterOnce_inFirstSeenOrder() {
    val sightings =
        listOf(
            sighting("s1", "anna", SightingStatus.CONFIRMED),
            sighting("s2", "ben", SightingStatus.CONFIRMED),
            sighting("s3", "anna", SightingStatus.CONFIRMED),
        )

    assertEquals(listOf("anna", "ben"), helperIdsOf(sightings, OWNER).toList())
  }

  @Test
  fun helperIds_ownerConfirmingTheirOwnSighting_isNoHelper() {
    val sightings = listOf(sighting("own", OWNER, SightingStatus.CONFIRMED))

    assertTrue(helperIdsOf(sightings, OWNER).isEmpty())
  }

  @Test
  fun helperIds_noSightings_isEmpty() {
    assertTrue(helperIdsOf(emptyList(), OWNER).isEmpty())
  }

  @Test
  fun helperIds_aReporterWithOneConfirmedAndOneDismissed_stillHelped() {
    val sightings =
        listOf(
            sighting("s1", "anna", SightingStatus.DISMISSED),
            sighting("s2", "anna", SightingStatus.CONFIRMED),
        )

    assertEquals(setOf("anna"), helperIdsOf(sightings, OWNER))
  }

  private companion object {
    const val OWNER = "owner"

    fun sighting(id: String, reporterId: String, status: SightingStatus) =
        Sighting(
            id = id,
            reporterId = reporterId,
            location = Location(46.52, 6.63),
            seenAtMillis = 1_000L,
            species = Species.CAT,
            alertId = "alert-1",
            status = status,
        )
  }
}
