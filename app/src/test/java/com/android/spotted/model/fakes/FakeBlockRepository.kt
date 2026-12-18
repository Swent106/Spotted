// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.moderation.BlockedUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [BlockRepository] for ViewModel tests.
 * - Each user has their own list, and [observeBlockedUsers] is live: blocking or unblocking emits
 *   again. Like Firestore, the list is sorted by uid.
 * - [failure]: set it to make every call fail with it.
 * - Like the real one, blocking yourself fails, and blocking twice or unblocking someone not
 *   blocked succeeds. Blocking again replaces the context.
 */
class FakeBlockRepository : BlockRepository {
  /** For each user, the uids they blocked and the context given when blocking each one. */
  private val blocked = MutableStateFlow<Map<String, Map<String, BlockContext?>>>(emptyMap())

  var failure: Throwable? = null

  /** The block list of [userId], as stored. */
  fun blockedBy(userId: String): Set<String> = blocked.value[userId].orEmpty().keys

  /** The context saved when [userId] blocked [blockedUserId]; null if none or not blocked. */
  fun contextOf(userId: String, blockedUserId: String): BlockContext? =
      blocked.value[userId]?.get(blockedUserId)

  override fun observeBlockedUsers(userId: String): Flow<Result<List<BlockedUser>>> {
    failure?.let {
      return flowOf(Result.failure(it))
    }
    return blocked
        .map { all ->
          val users = all[userId].orEmpty().map { (uid, context) -> BlockedUser(uid, context) }
          Result.success(users.sortedBy { it.uid })
        }
        .distinctUntilChanged()
  }

  override suspend fun block(
      userId: String,
      blockedUserId: String,
      context: BlockContext?,
  ): Result<Unit> {
    failure?.let {
      return Result.failure(it)
    }
    if (userId == blockedUserId) {
      return Result.failure(IllegalArgumentException("A user can't block themselves"))
    }
    blocked.update { it + (userId to (it[userId].orEmpty() + (blockedUserId to context))) }
    return Result.success(Unit)
  }

  override suspend fun unblock(userId: String, blockedUserId: String): Result<Unit> {
    failure?.let {
      return Result.failure(it)
    }
    blocked.update { it + (userId to (it[userId].orEmpty() - blockedUserId)) }
    return Result.success(Unit)
  }
}
