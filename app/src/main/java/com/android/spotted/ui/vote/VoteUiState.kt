// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.vote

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
    val notEligibleReason: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isOffline: Boolean = false,
) {
  /** Why voting is disabled offline; null online. */
  val offlineReason: String?
    get() = if (isOffline) OFFLINE_REASON else null

  /** Offline, a user who could vote online: the button is shown, disabled, with [offlineReason]. */
  val isBlockedOffline: Boolean
    get() = isOffline && !isLoading && !alreadyVoted && notEligibleReason == null

  companion object {
    const val OFFLINE_REASON = "Needs a connection: votes are counted on the server."
  }
}
