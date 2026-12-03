// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.places

import com.android.spotted.model.Location

/** Finds the real places around a point, so Smart location reasons about the actual map. */
interface PlacesRepository {

  /**
   * The places within [radiusMeters] of [center], closest first, at most a few dozen.
   *
   * @return the places (possibly none), or a failure if the map can't be reached or answers
   *   something unreadable. Never throws.
   */
  suspend fun placesNear(center: Location, radiusMeters: Double): Result<List<Place>>
}
