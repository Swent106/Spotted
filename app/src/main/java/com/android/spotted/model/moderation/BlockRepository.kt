// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.moderation

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * A user's block list: the users whose alerts and sightings they no longer want to see. It is
 * private to its owner; the blocked users are not told.
 */
interface BlockRepository {

  /**
   * The users [userId] blocked, with who they were when blocked, then again after every change. A
   * failure is emitted as [Result.failure]; the flow never throws.
   */
  fun observeBlockedUsers(userId: String): Flow<Result<List<BlockedUser>>>

  /** The uids [userId] blocked, like [observeBlockedUsers] without the context. */
  fun observeBlocked(userId: String): Flow<Result<Set<String>>> =
      observeBlockedUsers(userId).map { result ->
        result.map { users -> users.map { it.uid }.toSet() }
      }

  /**
   * Adds [blockedUserId] to the block list of [userId], with [context] so the list can say who they
   * are. Blocking someone already blocked succeeds and replaces the context; blocking yourself
   * fails with [IllegalArgumentException].
   */
  suspend fun block(
      userId: String,
      blockedUserId: String,
      context: BlockContext? = null,
  ): Result<Unit>

  /** Removes [blockedUserId] from the block list of [userId]. A user not blocked succeeds. */
  suspend fun unblock(userId: String, blockedUserId: String): Result<Unit>
}
