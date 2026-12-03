// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.places

import com.android.spotted.model.Location

/** The kinds of places that matter to guess where a lost pet hides or can't be. */
enum class PlaceKind {
  /** A public park. */
  PARK,
  /** A garden, public or private. */
  GARDEN,
  /** A meadow, a lawn or farmland: open grass. */
  FIELD,
  /** A wood or a forest. */
  WOOD,
  /** A lake, a pond or a river: a pet can't be in it. */
  WATER,
  /** A main road with heavy traffic, which a scared pet avoids. */
  BUSY_ROAD,
  /** An area of houses and flats, with gardens, sheds and cars to hide under. */
  RESIDENTIAL,
}

/**
 * A real place near a point, from the map.
 *
 * @property kind what the place is.
 * @property name its name on the map, or null if it has none (most fields and woods).
 * @property location the point of the place closest to the point that was searched: the nearest
 *   point of its outline (a lake's shore, not its middle), or the searched point itself when it is
 *   inside the place.
 * @property distanceMeters distance from the point that was searched to [location], rounded; 0 when
 *   the searched point is inside the place.
 * @property direction direction from the point that was searched to [location]: "N", "NE", ..., or
 *   "here" when the searched point is inside the place.
 */
data class Place(
    val kind: PlaceKind,
    val name: String?,
    val location: Location,
    val distanceMeters: Int,
    val direction: String,
)
