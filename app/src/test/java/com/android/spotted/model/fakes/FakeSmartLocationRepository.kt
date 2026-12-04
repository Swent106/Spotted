// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.smartlocation.SmartLocationRepository
import com.android.spotted.model.smartlocation.SmartLocationSuggestion

/**
 * In-memory [SmartLocationRepository] for tests.
 * - [result]: what every request returns (a failure until set).
 * - [requests]: every (alert, sightings, likely area) asked about, in order.
 */
class FakeSmartLocationRepository(
    var result: Result<SmartLocationSuggestion> =
        Result.failure(IllegalStateException("No suggestion set")),
) : SmartLocationRepository {

  val requests = mutableListOf<Triple<Alert, List<Sighting>, LikelyArea>>()

  override suspend fun suggest(
      alert: Alert,
      sightings: List<Sighting>,
      likelyArea: LikelyArea,
  ): Result<SmartLocationSuggestion> {
    requests += Triple(alert, sightings, likelyArea)
    return result
  }
}
