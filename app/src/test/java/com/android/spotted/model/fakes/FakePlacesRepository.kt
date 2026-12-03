// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.Location
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlacesRepository

/**
 * In-memory [PlacesRepository] for tests.
 * - [places]: what every search returns.
 * - [failure]: set it to make the search fail with it.
 * - [searches]: every (centre, radius) searched, in order.
 */
class FakePlacesRepository(var places: List<Place> = emptyList()) : PlacesRepository {
  var failure: Throwable? = null

  val searches = mutableListOf<Pair<Location, Double>>()

  override suspend fun placesNear(center: Location, radiusMeters: Double): Result<List<Place>> {
    searches += center to radiusMeters
    failure?.let {
      return Result.failure(it)
    }
    return Result.success(places)
  }
}
