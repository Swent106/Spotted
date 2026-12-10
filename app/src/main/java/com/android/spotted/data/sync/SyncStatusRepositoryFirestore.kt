// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.sighting.PendingSightingRepository
import com.android.spotted.model.sync.SyncStatusRepository
import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Counts the user's documents Firestore still has to send (`hasPendingWrites`), with the sightings
 * queued in [pendingSightings].
 */
class SyncStatusRepositoryFirestore(
    private val pendingSightings: PendingSightingRepository,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    reporter: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
) : SyncStatusRepository {

  override val rejections: Flow<WriteRejection> = reporter.rejections

  override fun pendingChanges(uid: String): Flow<Int> =
      combine(
              pendingIn(db.collection("pets").whereEqualTo("ownerId", uid)),
              pendingIn(db.collection("alerts").whereEqualTo("ownerId", uid)),
              profilePending(uid),
              pendingSightings.observeQueue().map { it.getOrNull()?.size ?: 0 },
          ) { counts ->
            counts.sum()
          }
          .distinctUntilChanged()

  /** How many documents of [query] are not on the server yet; 0 if it can't be read. */
  private fun pendingIn(query: Query): Flow<Int> = callbackFlow {
    val registration =
        query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, _ ->
          trySend(snapshot?.documents?.count { it.metadata.hasPendingWrites() } ?: 0)
        }
    awaitClose { registration.remove() }
  }

  /** 1 while the profile of [uid] is not on the server yet, else 0. */
  private fun profilePending(uid: String): Flow<Int> = callbackFlow {
    val registration =
        db.collection("users").document(uid).addSnapshotListener(MetadataChanges.INCLUDE) {
            snapshot,
            _ ->
          trySend(if (snapshot?.metadata?.hasPendingWrites() == true) 1 else 0)
        }
    awaitClose { registration.remove() }
  }
}
