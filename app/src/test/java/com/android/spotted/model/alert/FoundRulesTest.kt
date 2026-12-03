// Portions of this code were generated with the help of Copilot.
package com.android.spotted.model.alert

import com.android.spotted.model.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoundRulesTest {
  @Test
  fun foundDistance_normal_returnsHaversineDistance() {
    val lost = Location(46.0, 6.0)
    val found = Location(46.01, 6.02)

    val distance = foundDistanceKm(lost, found)

    assertTrue(distance != null)
    assertEquals(1.72, distance!!, 0.2)
  }

  @Test
  fun foundDistance_missingPosition_returnsNull() {
    assertNull(foundDistanceKm(null, Location(46.0, 6.0)))
    assertNull(foundDistanceKm(Location(46.0, 6.0), null))
    assertNull(foundDistanceKm(null, null))
  }

  @Test
  fun lostDuration_normalAndBoundary_areExact() {
    assertEquals(0L, lostDurationMillis(100L, 100L))
    assertEquals(3_600_000L, lostDurationMillis(100L, 3_600_100L))
  }

  @Test
  fun lostDuration_missingOrFutureTime_returnsSafeValue() {
    assertNull(lostDurationMillis(null, 100L))
    assertNull(lostDurationMillis(100L, null))
    assertNull(lostDurationMillis(0L, 100L))
    assertNull(lostDurationMillis(100L, 0L))
    assertNull(lostDurationMillis(-1L, 100L))
    assertEquals(0L, lostDurationMillis(200L, 100L))
  }
}
