// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.thanks

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.ui.components.UiText

/**
 * A helper the owner can thank: someone who sent at least one confirmed sighting on the alert.
 * Names are not shown (a user's profile is readable only by that user), so a helper is shown by
 * their latest confirmed sighting.
 *
 * @property helperId The helper's user id.
 * @property sightingId Their latest confirmed sighting on the alert: the proof stored in the
 *   thanks.
 * @property photoUrl That sighting's photo, if any.
 * @property seenAtMillis When that sighting was seen, in epoch milliseconds.
 * @property confirmedSightings How many of their sightings on the alert the owner confirmed.
 * @property selected Picked by the owner to be thanked.
 * @property thanked Already thanked for this alert: shown as done, can't be picked again.
 */
data class ThankableHelper(
    val helperId: String,
    val sightingId: String,
    val photoUrl: String?,
    val seenAtMillis: Long,
    val confirmedSightings: Int,
    val selected: Boolean = false,
    val thanked: Boolean = false,
)

/**
 * State of the "Thank your helpers" step, once the owner has closed their alert.
 *
 * @property helpers Each helper once, latest sighting first.
 * @property loadErrorMessage Why the helpers couldn't be loaded: shown instead of the list.
 * @property submitErrorMessage Why some thanks couldn't be sent: shown with the list, which stays.
 * @property done Every selected helper was thanked: the View can leave the screen.
 * @property isOffline The phone has no connection: thanks are checked by the server (one per helper
 *   and alert), so [canSubmit] is false and [offlineReason] says why. Picking stays possible.
 */
data class ThanksUiState(
    val helpers: List<ThankableHelper> = emptyList(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val loadErrorMessage: UiText? = null,
    val submitErrorMessage: UiText? = null,
    val done: Boolean = false,
    val isOffline: Boolean = false,
) {
  /** Why sending thanks is disabled; null online. */
  @get:StringRes
  val offlineReason: Int?
    get() = if (isOffline) R.string.thanks_offline else null

  /** Loaded without error, but nobody sent a confirmed sighting. */
  val isEmpty: Boolean
    get() = !isLoading && loadErrorMessage == null && helpers.isEmpty()

  /** At least one picked helper still has to be thanked, and nothing is in progress. */
  val canSubmit: Boolean
    get() = !isLoading && !isSubmitting && !isOffline && helpers.any { it.selected && !it.thanked }
}
