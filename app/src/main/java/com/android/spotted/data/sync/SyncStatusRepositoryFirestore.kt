// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.sighting.PendingSightingRepository
import com.android.spotted.model.sync.SyncStatusRepository
import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReporter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Counts the writes the server hasn't answered yet ([PendingWrites]), with the sightings queued in
 * [pendingSightings].
 */
class SyncStatusRepositoryFirestore(
    private val pendingSightings: PendingSightingRepository,
    reporter: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
    private val pendingWrites: StateFlow<Int> = PendingWrites.count,
) : SyncStatusRepository {

  override val rejections: Flow<WriteRejection> = reporter.rejections

  override fun pendingChanges(uid: String): Flow<Int> =
      combine(pendingWrites, pendingSightings.observeQueue().map { it.getOrNull()?.size ?: 0 }) {
              writes,
              sightings ->
            writes + sightings
          }
          .distinctUntilChanged()
}
