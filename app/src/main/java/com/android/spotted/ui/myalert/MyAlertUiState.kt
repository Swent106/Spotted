// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.thanks.helperIdsOf
import com.android.spotted.model.trust.TrustLevel

/**
 * State of the owner's "My alert" screen: one of their alerts, the sightings reported on it, and
 * where the pet most likely is. Filled by [MyAlertViewModel].
 *
 * @property alert The owner's alert, or null while it loads or if it couldn't be loaded.
 * @property sightings Sightings linked to the alert, newest first, with the owner's decision.
 *   Sightings by users the owner blocked are left out, everywhere (the likely area too).
 * @property likelyArea Where the pet most likely is; null until a sighting is confirmed.
 * @property isLoading True while the alert is being loaded; the screen starts loading.
 * @property errorMessage Message to show, or null. Set with an [alert] when an action on it failed.
 * @property isClosed True once the owner said the pet is home; the screen then navigates away.
 * @property placeName Where the pet was last seen, e.g. "Ouchy, Lausanne"; null while unknown.
 * @property hiddenVoteCounts How many users flagged each hidden sighting as false, by sighting ID;
 *   absent while unknown or when the read fails.
 * @property streetNames The street of each sighting, e.g. "Rue de Veyrier", by sighting ID; absent
 *   while unknown or when the geocoder has none.
 * @property nowMillis Time of the last sightings update, for "20 min ago".
 * @property showFoundNextSteps True after this owner confirms that the pet is home, while the
 *   full-screen "pet is home" celebration with its optional next steps is shown.
 * @property moderationMessage Confirmation of a block or a report ("Reported. Thank you."), shown
 *   once: the screen calls [MyAlertViewModel.clearModerationMessage] after showing it.
 * @property reportedSightingIds Sightings reported from this screen, which can't be reported again.
 * @property moderationErrorMessage Failure of a block or a report; null otherwise. Kept apart from
 *   [errorMessage], so a block or a report never clears an unrelated error.
 * @property reporterNames The short name of each reporter ("Marc D."), by reporter ID; absent while
 *   unknown, when the read fails or when they have none: the card then says "A Spotted user".
 * @property isOffline The phone has no connection: confirming and restoring a sighting update the
 *   reporter's trust on the server, so they are disabled ([canConfirmOrRestore]). Dismissing is a
 *   plain write that is sent later, so it stays possible.
 *
 * "Mark as found" goes through four states: idle ([canMarkFound]), closing ([isClosing]), closed
 * ([isClosed], the hook the thanks and found form flows start from) and failure ([errorMessage]).
 */
data class MyAlertUiState(
    val alert: Alert? = null,
    val sightings: List<Sighting> = emptyList(),
    /** Available reporter trust levels, keyed by reporter ID; absent when the read fails. */
    val reporterTrustLevels: Map<String, TrustLevel> = emptyMap(),
    val likelyArea: LikelyArea? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    /**
     * Navigation flag set when the alert is closed on load or after [MyAlertViewModel.markFound].
     */
    val isClosed: Boolean = false,
    val placeName: String? = null,
    /** True while [MyAlertViewModel.markFound] is closing the alert. */
    val isClosing: Boolean = false,
    val hiddenVoteCounts: Map<String, Int> = emptyMap(),
    val streetNames: Map<String, String> = emptyMap(),
    val nowMillis: Long = 0L,
    /** True after a successful close, so the optional next-steps dialog can be shown. */
    val showFoundNextSteps: Boolean = false,
    val moderationMessage: String? = null,
    val moderationErrorMessage: String? = null,
    val reportedSightingIds: Set<String> = emptySet(),
    val isOffline: Boolean = false,
    val reporterNames: Map<String, String> = emptyMap(),
) {
  /** "It's my pet" and "Restore" can be used: they need the server (trust score). */
  val canConfirmOrRestore: Boolean
    get() = !isOffline

  /** Why "It's my pet" and "Restore" are disabled; null online or when neither is shown. */
  @get:StringRes
  val offlineReason: Int?
    get() =
        if (
            isOffline &&
                (hiddenSightings.isNotEmpty() ||
                    sightings.any { it.status == SightingStatus.PENDING })
        )
            R.string.my_alert_offline
        else null

  /** Hidden sightings that the owner can restore. */
  val hiddenSightings: List<Sighting>
    get() = sightings.filter { it.status == SightingStatus.VOTED_FALSE }

  /** Sightings in "Latest sightings": all of them but the hidden ones, which have their section. */
  val latestSightings: List<Sighting>
    get() = sightings.filter { it.status != SightingStatus.VOTED_FALSE }

  /**
   * How many people helped find the pet: the reporters of the sightings the owner confirmed, the
   * owner excluded. The same people the thanks step lists.
   */
  val helperCount: Int
    get() = alert?.let { helperIdsOf(sightings, it.ownerId).size } ?: 0

  /**
   * The owner can say the pet is home: the alert is open and not being closed. Only the owner gets
   * an [alert] (anyone else gets an error instead), so this is never true for someone else.
   */
  val canMarkFound: Boolean
    get() = alert?.status == AlertStatus.OPEN && !isClosed && !isClosing

  /**
   * Sightings drawn on the map: dismissed ones and those voted false are hidden there, but stay in
   * the list (greyed, or labelled "Hidden").
   */
  val mapSightings: List<Sighting>
    get() = sightings.filter { it.status !in HIDDEN_FROM_MAP }

  private companion object {
    val HIDDEN_FROM_MAP = setOf(SightingStatus.DISMISSED, SightingStatus.VOTED_FALSE)
  }
}
