// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.mysightings

import com.android.spotted.model.sighting.SightingStatus

/** A single row in the signed-in user's "My sightings" list. */
data class MySightingRow(
    val id: String,
    val petName: String?,
    val seenAtMillis: Long,
    val place: String,
    val status: SightingStatus,
    val alertId: String?,
    val isAlertOpen: Boolean,
) {
  val dateMillis: Long
    get() = seenAtMillis
}

/**
 * State of the "My sightings" screen.
 *
 * Tapping an open-alert sighting sets [destinationAlertId]. The screen clears it after navigation.
 */
data class MySightingsUiState(
    val sightings: List<MySightingRow> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val destinationAlertId: String? = null,
) {
  val items: List<MySightingRow>
    get() = sightings

  val isEmpty: Boolean
    get() = !isLoading && errorMessage == null && sightings.isEmpty()
}
