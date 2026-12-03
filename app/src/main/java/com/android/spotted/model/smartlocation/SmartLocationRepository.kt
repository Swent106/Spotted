// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.smartlocation

import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting

/** Asks an AI where a lost pet most likely is, among the real places around its likely area. */
interface SmartLocationRepository {

  /**
   * The place where the pet of [alert] most likely is, from its [sightings] and our [likelyArea].
   *
   * A failure when there are no places around the area, the AI can't be reached, takes too long, or
   * answers something that doesn't pass the checks: the caller then keeps showing [likelyArea].
   */
  suspend fun suggest(
      alert: Alert,
      sightings: List<Sighting>,
      likelyArea: LikelyArea,
  ): Result<SmartLocationSuggestion>
}
