// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.moderation

/**
 * A user on someone's block list.
 *
 * @property uid the blocked user.
 * @property context who they were when they were blocked; null for a block saved before it was
 *   recorded (#415).
 */
data class BlockedUser(val uid: String, val context: BlockContext? = null)

/**
 * Who a blocked user was when they were blocked, so the block list can say more than a uid: other
 * users' profiles can't be read. Only plain values are stored: the screen writes the sentence, in
 * the user's language.
 *
 * @property role what the blocked user did on the alert.
 * @property petName the name of the pet of that alert.
 */
data class BlockContext(val role: BlockedRole, val petName: String) {
  companion object {
    /** Longest pet name kept, as for a pet's name; a longer one is cut. */
    const val MAX_PET_NAME_LENGTH = 100
  }
}

/** What a blocked user did on the alert they were blocked from. */
enum class BlockedRole {
  /** Sent a sighting on the alert of the user who blocked them. */
  HELPER,
  /** Owns the alert the user was looking at. */
  OWNER,
}
