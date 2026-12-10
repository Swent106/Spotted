// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.smartlocation

import com.android.spotted.model.places.Place

/** How sure Smart location is about its suggestion. */
enum class Confidence {
  LOW,
  MEDIUM,
  HIGH,
}

/**
 * Where Smart location thinks the lost pet most likely is: a real place near the likely area.
 *
 * It's a hint for the owner, not a certainty, and never replaces the confirmed sightings.
 *
 * @property place the place picked, one of the nearby places that were offered.
 * @property confidence how sure the suggestion is.
 * @property reason one sentence for the owner, e.g. "Shy cats hide in quiet green areas".
 */
data class SmartLocationSuggestion(
    val place: Place,
    val confidence: Confidence,
    val reason: String,
)
