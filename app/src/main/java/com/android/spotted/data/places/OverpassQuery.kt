// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import java.util.Locale

/**
 * Builds the Overpass request for the places within [radiusMeters] of [center].
 *
 * It only asks for the map tags [OverpassParser] understands, so the answer stays small. `nwr`
 * means nodes, ways and relations; `out center tags` returns, for each shape, its tags and the
 * middle of it instead of every point of its outline.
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
  return buildString {
    append("[out:json][timeout:$SERVER_TIMEOUT_SECONDS];(")
    for ((key, values) in OverpassParser.KNOWN_TAGS) {
      append("nwr$around[\"$key\"~\"^(${values.joinToString("|")})$\"];")
    }
    append(");out center tags;")
  }
}

/** How long the Overpass server may work on the request before giving up. */
private const val SERVER_TIMEOUT_SECONDS = 15
