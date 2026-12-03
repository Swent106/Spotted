// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import com.android.spotted.model.distanceKm
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.compassLabel
import java.io.IOException
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import org.json.JSONArray
import org.json.JSONObject

/**
 * Overpass answered 200 but couldn't finish, e.g. "runtime error: Query timed out". Its places are
 * missing or partial, so they can't be trusted.
 */
class OverpassRemarkException(remark: String) : IOException("Overpass: $remark")

/** Turns an Overpass JSON answer into [Place]s. */
internal object OverpassParser {

  /** Most places returned: the closest ones. Enough context for Gemini, a short prompt. */
  const val MAX_PLACES = 30

  /** [Place.direction] when the searched point is inside the place. */
  const val HERE = "here"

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
   * - Each place is at its point closest to [center]: the nearest point of its outline, or [center]
   *   itself when [center] is inside it. The middle of a big shape (a lake) can be kilometres away
   *   while its shore is next to us.
   * - An element with no known tag or no position is skipped.
   * - A long road or river is split into many pieces on the map: only the closest piece of each
   *   named one is kept, so one road doesn't fill the list.
   *
   * Limit: "inside" is only checked for closed outlines (a closed way, or a relation member that is
   * a closed ring on its own). A big area drawn with several open pieces, or cut by the search box,
   * gives the distance to its nearest edge instead of 0.
   *
   * @throws org.json.JSONException if [json] isn't an Overpass answer.
   * @throws OverpassRemarkException if Overpass says it couldn't finish (a `remark`).
   */
  fun parse(json: String, center: Location, limit: Int = MAX_PLACES): List<Place> {
    val root = JSONObject(json)
    root.optString("remark").takeIf { it.isNotBlank() }?.let { throw OverpassRemarkException(it) }
    val elements = root.getJSONArray("elements")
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
    val outline = Outline(center)
    outline.addElement(element)
    val closest = outline.closestPoint() ?: return null
    return Place(
        kind = kind,
        name = tags.optString("name").takeIf { it.isNotBlank() },
        location = closest.location,
        distanceMeters =
            if (closest.inside) 0
            else (center.distanceKm(closest.location) * METERS_PER_KILOMETER).roundToInt(),
        direction =
            if (closest.inside) HERE else compassLabel(bearingDegrees(center, closest.location)),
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

/** The point of a place closest to the searched point, and whether that point is inside it. */
private data class ClosestPoint(val location: Location, val inside: Boolean)

/**
 * The outline of one map element, as pieces of lines in metres around [center] (x east, y north).
 * Over a few kilometres, treating the Earth as flat there is accurate to well under a metre.
 */
private class Outline(private val center: Location) {
  private val metersPerLongitudeDegree = METERS_PER_DEGREE * cos(Math.toRadians(center.latitude))

  /** Lines (or single points) of the outline. */
  private val pieces = mutableListOf<List<Pair<Double, Double>>>()

  /** Closed rings of the area, to check whether [center] is inside the place. */
  private val rings = mutableListOf<List<Pair<Double, Double>>>()

  /** Closed holes in the area (a relation's "inner" members, e.g. an island in a lake). */
  private val holes = mutableListOf<List<Pair<Double, Double>>>()

  fun addElement(element: JSONObject) {
    when (element.optString("type")) {
      "node" -> addPoint(element)
      "way" -> addGeometry(element.optJSONArray("geometry"), isHole = false)
      "relation" -> {
        val members = element.optJSONArray("members") ?: return
        for (index in 0 until members.length()) {
          val member = members.optJSONObject(index) ?: continue
          if (member.has("geometry")) {
            // An "inner" ring is a hole in the area (an island in a lake): being in it is outside
            addGeometry(
                member.optJSONArray("geometry"),
                isHole = member.optString("role") == "inner",
            )
          } else {
            addPoint(member)
          }
        }
      }
    }
  }

  fun closestPoint(): ClosestPoint? {
    if (rings.any { it.contains(0.0, 0.0) } && holes.none { it.contains(0.0, 0.0) }) {
      return ClosestPoint(center, inside = true)
    }
    val closest =
        pieces
            .mapNotNull { piece ->
              if (piece.size == 1) piece.single()
              else piece.zipWithNext { a, b -> closestOnSegment(a, b) }.minByOrNull { length(it) }
            }
            .minByOrNull { length(it) } ?: return null
    return ClosestPoint(toLocation(closest), inside = false)
  }

  private fun addPoint(json: JSONObject) {
    toMeters(json)?.let { pieces += listOf(it) }
  }

  /** Points outside the search box come back as `null`: they cut the line into pieces. */
  private fun addGeometry(geometry: JSONArray?, isHole: Boolean) {
    if (geometry == null) return
    val points = (0 until geometry.length()).map { toMeters(geometry.optJSONObject(it)) }
    var piece = mutableListOf<Pair<Double, Double>>()
    for (point in points) {
      if (point == null) {
        if (piece.isNotEmpty()) pieces += piece
        piece = mutableListOf()
      } else {
        piece += point
      }
    }
    if (piece.isNotEmpty()) pieces += piece
    val whole = points.filterNotNull()
    // A ring cut by the search box (a null in it) isn't whole: we can't tell what's inside
    if (whole.size == points.size && whole.size >= 4 && whole.first() == whole.last()) {
      if (isHole) holes += whole else rings += whole
    }
  }

  private fun toMeters(json: JSONObject?): Pair<Double, Double>? {
    if (json == null || !json.has("lat") || !json.has("lon")) return null
    return Pair(
        (json.getDouble("lon") - center.longitude) * metersPerLongitudeDegree,
        (json.getDouble("lat") - center.latitude) * METERS_PER_DEGREE,
    )
  }

  private fun toLocation(point: Pair<Double, Double>) =
      Location(
          latitude = center.latitude + point.second / METERS_PER_DEGREE,
          longitude = center.longitude + point.first / metersPerLongitudeDegree,
      )

  private fun length(point: Pair<Double, Double>) = hypot(point.first, point.second)

  /** The point of the segment [a]-[b] closest to the origin ([center]). */
  private fun closestOnSegment(
      a: Pair<Double, Double>,
      b: Pair<Double, Double>,
  ): Pair<Double, Double> {
    val dx = b.first - a.first
    val dy = b.second - a.second
    val lengthSquared = dx * dx + dy * dy
    if (lengthSquared == 0.0) return a
    val t = (-(a.first * dx + a.second * dy) / lengthSquared).coerceIn(0.0, 1.0)
    return Pair(a.first + t * dx, a.second + t * dy)
  }

  /** Ray casting: whether the point ([x], [y]) is inside this closed ring. */
  private fun List<Pair<Double, Double>>.contains(x: Double, y: Double): Boolean {
    var inside = false
    for ((a, b) in zipWithNext()) {
      if (
          (a.second > y) != (b.second > y) &&
              x < a.first + (y - a.second) * (b.first - a.first) / (b.second - a.second)
      ) {
        inside = !inside
      }
    }
    return inside
  }
}
