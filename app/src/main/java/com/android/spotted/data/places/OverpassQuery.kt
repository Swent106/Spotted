// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import java.util.Locale
import kotlin.math.cos

/**
 * Builds the Overpass request for the places within [radiusMeters] of [center].
 *
 * It only asks for the map tags [OverpassParser] understands, so the answer stays small. `nwr`
 * means nodes, ways and relations. `out geom(box)` returns each shape's tags and outline, cut to
 * the square around the search circle: [OverpassParser] needs the outline to find the point of a
 * big shape (a lake, a forest, a long road) closest to [center], since the middle of the whole
 * shape can be kilometres away. Points outside the square come back as `null`.
 */
internal fun overpassQuery(center: Location, radiusMeters: Double): String {
  val around =
      String.format(
          Locale.US,
          "(around:%.0f,%.6f,%.6f)",
          radiusMeters,
          center.latitude,
          center.longitude,
      )
  // The square around the circle: south, west, north, east
  val latitudeDelta = radiusMeters / METERS_PER_DEGREE
  val longitudeDelta = radiusMeters / (METERS_PER_DEGREE * cos(Math.toRadians(center.latitude)))
  val box =
      String.format(
          Locale.US,
          "%.6f,%.6f,%.6f,%.6f",
          center.latitude - latitudeDelta,
          center.longitude - longitudeDelta,
          center.latitude + latitudeDelta,
          center.longitude + longitudeDelta,
      )
  return buildString {
    append("[out:json][timeout:$SERVER_TIMEOUT_SECONDS];(")
    for ((key, values) in OverpassParser.KNOWN_TAGS) {
      append("nwr$around[\"$key\"~\"^(${values.joinToString("|")})$\"];")
    }
    append(");out geom($box);")
  }
}

/** How long the Overpass server may work on the request before giving up. */
private const val SERVER_TIMEOUT_SECONDS = 15

/** Metres in one degree of latitude (and of longitude at the equator), on the mean Earth radius. */
internal const val METERS_PER_DEGREE = 111_195.0
