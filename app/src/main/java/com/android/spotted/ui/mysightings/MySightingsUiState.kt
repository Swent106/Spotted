// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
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
    /** The photo the user took, if any. */
    val photoUrl: String? = null,
) {
  /** What became of this sighting, as the list shows it (Figma 13f). */
  val outcome: SightingOutcome
    get() =
        when {
          alertId == null -> SightingOutcome.STRAY
          petName == null -> SightingOutcome.UNAVAILABLE
          status == SightingStatus.DISMISSED -> SightingOutcome.NOT_YOUR_PET
          status == SightingStatus.VOTED_FALSE -> SightingOutcome.HIDDEN
          status == SightingStatus.CONFIRMED ->
              if (isAlertOpen) SightingOutcome.CONFIRMED else SightingOutcome.HOME
          isAlertOpen -> SightingOutcome.WAITING
          else -> SightingOutcome.NOT_CHECKED
        }
}

/** What became of one of the user's sightings. */
enum class SightingOutcome {
  /** Not linked to any alert. */
  STRAY,
  /** Linked to an alert that was deleted or couldn't be read. */
  UNAVAILABLE,
  /** The owner hasn't checked it yet, and the alert is open. */
  WAITING,
  /** The owner recognised their pet, and the alert is still open. */
  CONFIRMED,
  /** The owner recognised their pet, and the pet is home (alert closed). */
  HOME,
  /** The pet is home, but the owner never checked this sighting. */
  NOT_CHECKED,
  /** The owner says it isn't their pet. */
  NOT_YOUR_PET,
  /** Hidden by other helpers' votes. */
  HIDDEN,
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
  val isEmpty: Boolean
    get() = !isLoading && errorMessage == null && sightings.isEmpty()
}
