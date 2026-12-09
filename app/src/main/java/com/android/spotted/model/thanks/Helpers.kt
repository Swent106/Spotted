// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.thanks

import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus

/**
 * The sightings that count as help on an alert owned by [ownerId]: the ones the owner confirmed,
 * sent by someone else. The owner's own sightings never make them a helper.
 *
 * Shared by the "pet is home" screen (how many people helped) and the thanks step (whom to thank),
 * so both always agree.
 */
fun helpSightingsOf(sightings: List<Sighting>, ownerId: String): List<Sighting> = sightings.filter {
  it.status == SightingStatus.CONFIRMED && it.reporterId != ownerId
}

/** The ids of the people who helped on an alert owned by [ownerId], each once. */
fun helperIdsOf(sightings: List<Sighting>, ownerId: String): Set<String> =
    helpSightingsOf(sightings, ownerId).mapTo(LinkedHashSet()) { it.reporterId }
