// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sighting numbers and the confirmed count derived from Alert detail's state (#591). */
class AlertDetailUiStateTest {

  @Test
  fun sightingNumbers_startAtOneForTheOldest_whateverTheOrderOfTheList() {
    val oldest = sighting("oldest", 1_000L)
    val middle = sighting("middle", 2_000L)
    val newest = sighting("newest", 3_000L)
    val expected = mapOf("oldest" to 1, "middle" to 2, "newest" to 3)

    assertEquals(
        expected,
        AlertDetailUiState(sightings = listOf(newest, middle, oldest)).sightingNumbers,
    )
    assertEquals(
        expected,
        AlertDetailUiState(sightings = listOf(middle, oldest, newest)).sightingNumbers,
    )
  }

  @Test
  fun confirmedSightingCount_countsOnlyTheConfirmedOnes() {
    val state =
        AlertDetailUiState(
            sightings =
                listOf(
                    sighting("c1", 1L, SightingStatus.CONFIRMED),
                    sighting("p", 2L),
                    sighting("c2", 3L, SightingStatus.CONFIRMED),
                )
        )

    assertEquals(2, state.confirmedSightingCount)
  }

  @Test
  fun withoutSightings_thereAreNoNumbersAndNoConfirmedOne() {
    val state = AlertDetailUiState()

    assertTrue(state.sightingNumbers.isEmpty())
    assertEquals(0, state.confirmedSightingCount)
  }

  private fun sighting(
      id: String,
      seenAtMillis: Long,
      status: SightingStatus = SightingStatus.PENDING,
  ) = Sighting(id, "reporter-$id", Location(46.2, 6.1), seenAtMillis, Species.CAT, status = status)
}
