// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.utils

import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sync.WriteRejectionReason
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull

/** Helpers for the offline tests of #621, against the Firestore emulator. */

/**
 * The longest an offline save may take. The bug it guards against (#621) is a save that waits for
 * the server, so never returns offline: a generous limit catches it as well, without failing on a
 * slow emulator (the photo saves also compress the image within it).
 */
const val OFFLINE_SAVE_LIMIT_MILLIS = 5_000L

/** Runs [block] with [this] Firestore's network off, then turns it back on, even on failure. */
suspend fun <T> FirebaseFirestore.whileOffline(block: suspend () -> T): T {
  withContext(Dispatchers.IO) { Tasks.await(disableNetwork()) }
  try {
    return block()
  } finally {
    withContext(Dispatchers.IO) { Tasks.await(enableNetwork()) }
  }
}

/**
 * Runs [block], a save made offline, and fails if it takes more than [OFFLINE_SAVE_LIMIT_MILLIS] of
 * real time: then it is waiting for the server.
 *
 * [block] runs outside the caller's job: a save that blocks its thread (`Tasks.await` on a write,
 * the bug of #621) can't be cancelled, and waiting for it would hang the test until the network
 * comes back, which [whileOffline] only does once this returns. So this stops waiting at the limit
 * and fails, and the stuck save ends on its own after the test turns the network back on.
 */
suspend fun <T : Any> returnsWithoutWaitingForServer(block: suspend () -> T): T {
  val save = CoroutineScope(Dispatchers.IO).async { block() }
  val result =
      withContext(Dispatchers.Default) {
        withTimeoutOrNull(OFFLINE_SAVE_LIMIT_MILLIS) { save.await() }
      }
  assertNotNull(
      "Took more than $OFFLINE_SAVE_LIMIT_MILLIS ms offline: the save waits for the server",
      result,
  )
  return result!!
}

/** Waits until the server has answered every write made so far (accepted or refused). */
suspend fun FirebaseFirestore.awaitServerAnswers() {
  withContext(Dispatchers.IO) { Tasks.await(waitForPendingWrites()) }
}

/** [document] as the phone's cache holds it, without asking the server. */
suspend fun cached(document: DocumentReference): DocumentSnapshot =
    withContext(Dispatchers.IO) { Tasks.await(document.get(Source.CACHE)) }

/** True when the phone's cache holds [document]; a document it knows nothing of is false. */
suspend fun isCached(document: DocumentReference): Boolean = runCatching {
  cached(document).exists()
}
    .getOrDefault(false)

/** [document] as the server holds it. */
suspend fun onServer(document: DocumentReference): DocumentSnapshot =
    withContext(Dispatchers.IO) { Tasks.await(document.get(Source.SERVER)) }

/**
 * Waits for the server to answer [firestore]'s writes, then asserts that the refusals reported so
 * far are exactly [expected], in order: none lost, none reported twice.
 *
 * No sleep is needed: [com.android.spotted.data.sync.startWrite] reports on Firestore's thread as
 * the write's task fails, which Firestore does before it ends
 * [FirebaseFirestore.waitForPendingWrites].
 */
suspend fun FakeWriteRejectionReporter.assertReported(
    expected: List<WriteRejectionReason>,
    firestore: FirebaseFirestore,
) {
  firestore.awaitServerAnswers()
  assertEquals(expected, reasons)
}
