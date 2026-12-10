// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/** What the phone still has to send, and what the server refused (#623). */
interface SyncStatusRepository {
  /**
   * How many changes made on this phone, signed in as [uid], the server doesn't have yet: every
   * write still waiting for its answer, plus queued sightings. Emits again on every change.
   */
  fun pendingChanges(uid: String): Flow<Int>

  /** Each write the server refused, once. */
  val rejections: Flow<WriteRejection>
}

/** Nothing pending and nothing refused: for tests that don't look at the sync status. */
class FakeSyncStatusRepository(
    private val pending: Flow<Int> = flowOf(0),
    override val rejections: Flow<WriteRejection> = emptyFlow(),
) : SyncStatusRepository {
  override fun pendingChanges(uid: String): Flow<Int> = pending
}
