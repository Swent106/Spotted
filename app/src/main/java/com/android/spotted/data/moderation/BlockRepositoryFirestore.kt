// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.moderation

import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.BlockedUser
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * [BlockRepository] storing one document per blocked user in `users/{uid}/blocks/{blockedUid}`, so
 * the Firestore rules can keep the list private to its owner. Each document also holds who the
 * blocked user was ([BlockContext]), when it is known.
 *
 * [block] and [unblock] return once the phone has the change (see [startWrite]): a refusal goes to
 * [rejections].
 */
class BlockRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
) : BlockRepository {

  private fun blocks(userId: String) =
      firestore.collection(USERS_COLLECTION).document(userId).collection(BLOCKS_COLLECTION)

  // Only the latest list matters: a slow collector skips the lists it missed
  override fun observeBlockedUsers(userId: String): Flow<Result<List<BlockedUser>>> =
      blockedUpdates(userId).conflate()

  private fun blockedUpdates(userId: String): Flow<Result<List<BlockedUser>>> = callbackFlow {
    // Called with the current list, then after every change, off the main thread
    val registration =
        blocks(userId).addSnapshotListener(Dispatchers.Default.asExecutor()) { snapshots, error ->
          if (error != null) {
            trySend(Result.failure(error))
            close()
          } else if (snapshots != null) {
            trySend(Result.success(snapshots.documents.map { it.toBlockedUser() }))
          }
        }
    awaitClose { registration.remove() }
  }

  override suspend fun block(
      userId: String,
      blockedUserId: String,
      context: BlockContext?,
  ): Result<Unit> {
    if (userId == blockedUserId) {
      return Result.failure(IllegalArgumentException("A user can't block themselves"))
    }
    val data = mutableMapOf<String, Any>(BLOCKED_UID_FIELD to blockedUserId)
    // The rules refuse an empty pet name: without one, the block is saved without its context
    val petName = context?.petName?.trim()?.take(BlockContext.MAX_PET_NAME_LENGTH)
    if (context != null && !petName.isNullOrEmpty()) {
      data[ROLE_FIELD] = context.role.name
      data[PET_NAME_FIELD] = petName
    }
    return startWrite(rejections, blocks(userId).document(blockedUserId), WriteKind.BLOCK) {
      it.set(data)
    }
  }

  override suspend fun unblock(userId: String, blockedUserId: String): Result<Unit> =
      startWrite(rejections, blocks(userId).document(blockedUserId), WriteKind.BLOCK) {
        it.delete()
      }

  /** The blocked user of this document; no context if it was saved without one, or is malformed. */
  private fun DocumentSnapshot.toBlockedUser(): BlockedUser {
    // get() as? String, not getString(): a field of another type gives null instead of throwing
    val role =
        (get(ROLE_FIELD) as? String)?.let { name -> BlockedRole.entries.find { it.name == name } }
    val petName = get(PET_NAME_FIELD) as? String
    val context =
        if (role != null && !petName.isNullOrEmpty()) BlockContext(role, petName) else null
    return BlockedUser(uid = id, context = context)
  }

  private companion object {
    const val USERS_COLLECTION = "users"
    const val BLOCKS_COLLECTION = "blocks"
    const val BLOCKED_UID_FIELD = "blockedUid"
    const val ROLE_FIELD = "role"
    const val PET_NAME_FIELD = "petName"
  }
}
