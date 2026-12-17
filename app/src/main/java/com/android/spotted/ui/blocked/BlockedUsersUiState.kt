// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.blocked

import androidx.annotation.StringRes
import com.android.spotted.model.moderation.BlockedUser

/**
 * State of the "Blocked users" screen (#415).
 *
 * @property users the users the signed-in user blocked, sorted by uid; live.
 * @property isLoading true until the list is read for the first time.
 * @property loadErrorMessage the list can't be read; the last list read stays shown.
 * @property unblockErrorMessage the last unblock failed; the user is still blocked.
 * @property confirmingUnblock the user whose "Unblock?" confirmation is shown; null otherwise.
 */
data class BlockedUsersUiState(
    val users: List<BlockedUser> = emptyList(),
    val isLoading: Boolean = true,
    @StringRes val loadErrorMessage: Int? = null,
    @StringRes val unblockErrorMessage: Int? = null,
    val confirmingUnblock: BlockedUser? = null,
) {
  /** True when the list was read and nobody is blocked. */
  val isEmpty: Boolean
    get() = !isLoading && loadErrorMessage == null && users.isEmpty()
}
