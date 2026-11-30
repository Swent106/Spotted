// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import com.android.spotted.model.distanceKm
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.compassLabel
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.json.JSONObject

/** Turns an Overpass JSON answer into [Place]s. */
internal object OverpassParser {

  /** Most places returned: the closest ones. Enough context for Gemini, a short prompt. */
  const val MAX_PLACES = 30

  /** For each map tag key, the values we keep and what they mean. The first match wins. */
  private val KINDS: List<Pair<String, Map<String, PlaceKind>>> =
      listOf(
          "leisure" to mapOf("park" to PlaceKind.PARK, "garden" to PlaceKind.GARDEN),
          "landuse" to
              mapOf(
                  "meadow" to PlaceKind.FIELD,
                  "grass" to PlaceKind.FIELD,
                  "farmland" to PlaceKind.FIELD,
                  "forest" to PlaceKind.WOOD,
                  "residential" to PlaceKind.RESIDENTIAL,
              ),
          "natural" to
              mapOf(
                  "grassland" to PlaceKind.FIELD,
                  "wood" to PlaceKind.WOOD,
                  "water" to PlaceKind.WATER,
              ),
          "waterway" to mapOf("river" to PlaceKind.WATER, "canal" to PlaceKind.WATER),
          "highway" to
              mapOf(
                  "motorway" to PlaceKind.BUSY_ROAD,
                  "trunk" to PlaceKind.BUSY_ROAD,
                  "primary" to PlaceKind.BUSY_ROAD,
                  "secondary" to PlaceKind.BUSY_ROAD,
              ),
      )

  /** The tags the query asks for: each key with its kept values. */
  val KNOWN_TAGS: List<Pair<String, List<String>>> = KINDS.map { (key, values) ->
    key to values.keys.toList()
  }

  /**
   * The places in [json], closest to [center] first, at most [limit].
   * - An element with no known tag or no position is skipped.
   * - A long road or river is split into many pieces on the map: only the closest piece of each
   *   named one is kept, so one road doesn't fill the list.
   *
   * @throws org.json.JSONException if [json] isn't an Overpass answer.
   */
  fun parse(json: String, center: Location, limit: Int = MAX_PLACES): List<Place> {
    val elements = JSONObject(json).getJSONArray("elements")
    val places =
        (0 until elements.length()).mapNotNull { index ->
          placeOf(elements.getJSONObject(index), center)
        }
    return places
        .sortedBy { it.distanceMeters }
        .distinctBy { place -> place.name?.let { place.kind to it } ?: place }
        .take(limit)
  }

  private fun placeOf(element: JSONObject, center: Location): Place? {
    val tags = element.optJSONObject("tags") ?: return null
    val kind = kindOf(tags) ?: return null
    // A node has its own position; a way or a relation has the "center" the query asked for
    val position = element.optJSONObject("center") ?: element
    if (!position.has("lat") || !position.has("lon")) return null
    val location = Location(position.getDouble("lat"), position.getDouble("lon"))
    return Place(
        kind = kind,
        name = tags.optString("name").takeIf { it.isNotBlank() },
        location = location,
        distanceMeters = (center.distanceKm(location) * METERS_PER_KILOMETER).roundToInt(),
        direction = compassLabel(bearingDegrees(center, location)),
    )
  }

  private fun kindOf(tags: JSONObject): PlaceKind? = KINDS.firstNotNullOfOrNull { (key, values) ->
    values[tags.optString(key)]
  }

  /** The compass direction from [from] to [to], in whole degrees from north, clockwise. */
  private fun bearingDegrees(from: Location, to: Location): Int {
    val fromLatitude = Math.toRadians(from.latitude)
    val toLatitude = Math.toRadians(to.latitude)
    val longitudeDifference = Math.toRadians(to.longitude - from.longitude)
    val y = sin(longitudeDifference) * cos(toLatitude)
    val x =
        cos(fromLatitude) * sin(toLatitude) -
            sin(fromLatitude) * cos(toLatitude) * cos(longitudeDifference)
    return Math.toDegrees(atan2(y, x)).roundToInt()
  }

  private const val METERS_PER_KILOMETER = 1000.0
}
