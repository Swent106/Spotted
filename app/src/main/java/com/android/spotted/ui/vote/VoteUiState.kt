// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.vote

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.ui.components.UiText

/**
 * State for voting on a sighting.
 *
 * @property isOffline The phone has no connection: votes are counted on the server, so [canVote] is
 *   false and [offlineReason] says why. Eligibility ([notEligibleReason]) is kept.
 */
data class VoteUiState(
    val voteCount: Int = 0,
    val alreadyVoted: Boolean = false,
    val canVote: Boolean = false,
    val notEligibleReason: UiText? = null,
    val isLoading: Boolean = true,
    val errorMessage: UiText? = null,
    val isOffline: Boolean = false,
) {
  /** Why voting is disabled offline; null online. */
  @get:StringRes
  val offlineReason: Int?
    get() = if (isOffline) R.string.vote_offline else null

  /**
   * Offline, a user who could vote online: the button is shown, disabled, with [offlineReason].
   *
   * Eligibility loaded before going offline is kept. When the screen is opened offline, the trust
   * score can't be read, so eligibility is unknown: the disabled button is then shown to everyone
   * who hasn't voted, and back online a user who isn't trusted enough sees [notEligibleReason].
   */
  val isBlockedOffline: Boolean
    get() = isOffline && !isLoading && !alreadyVoted && notEligibleReason == null
}
