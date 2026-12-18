// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.profile

import com.android.spotted.model.moderation.BlockedUser
import com.android.spotted.model.trust.TrustLevel
import com.android.spotted.model.trust.TrustScore

/**
 * State of the Helper profile screen (Figma "13 · Helper profile").
 *
 * Sightings are not linked to owners' confirmations yet, so [petsBroughtHome] stays 0 until that
 * data exists; the badges follow from it.
 */
data class HelperProfileUiState(
    val name: String = "",
    /** Shown as "@username" under [name]; empty for a profile saved before it was asked for. */
    val username: String = "",
    val homeArea: String = "",
    /**
     * The user's profile photo; the avatar shows the default one behind it, and alone when there is
     * none (#546).
     */
    val photoUrl: String? = null,
    val petsBroughtHome: Int = 0,
    /** How many sightings the user reported; null while loading or if reading them failed. */
    val sightingsCount: Int? = null,
    /** The user's own trust; null while it isn't loaded or if reading it failed. */
    val trust: TrustScore? = null,
    /** How many times owners thanked the user; null while it isn't loaded or if reading failed. */
    val thanksCount: Int? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /**
     * The users this user blocked, sorted by uid, for the "Blocked users" list; live. Other users'
     * profiles can't be read: each one says who they were when blocked, when it is known.
     */
    val blockedUsers: List<BlockedUser> = emptyList(),
    /** Failure to read the block list or to unblock someone; null otherwise. */
    val blockedErrorMessage: String? = null,
) {
  /** The user's own trust level; null while [trust] isn't loaded or if reading it failed. */
  val trustLevel: TrustLevel?
    get() = trust?.level

  /** "First find" badge: at least one pet brought home. */
  val hasFirstFind: Boolean
    get() = petsBroughtHome >= 1

  /** "5 confirmed" badge: five pets brought home. */
  val hasFiveConfirmed: Boolean
    get() = petsBroughtHome >= FIVE_CONFIRMED

  private companion object {
    const val FIVE_CONFIRMED = 5
  }
}
