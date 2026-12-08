// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.utils

import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull

/** Helpers for the offline tests of #621, against the Firestore emulator. */

/** The longest an offline save may take: it must not wait for the server. */
const val OFFLINE_SAVE_LIMIT_MILLIS = 1_000L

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
 * Runs [block] and fails if it takes more than [OFFLINE_SAVE_LIMIT_MILLIS] of real time.
 *
 * [block] runs outside the caller's job: a save that blocks its thread (`Tasks.await` on a write,
 * the bug of #621) can't be cancelled, and waiting for it would hang the test until the network
 * comes back, which [whileOffline] only does once this returns. So this stops waiting at the limit
 * and fails, and the stuck save ends on its own after the test turns the network back on.
 */
suspend fun <T : Any> returnsWithinASecond(block: suspend () -> T): T {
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

/** [WriteRejectionReporter] that keeps every refusal, so a test can check there was one. */
class RecordingWriteRejectionReporter : WriteRejectionReporter {
  val reported: MutableList<WriteRejectionReason> = CopyOnWriteArrayList()
  private val emitted = MutableSharedFlow<WriteRejectionReason>(extraBufferCapacity = 16)

  override val rejections: Flow<WriteRejectionReason> = emitted

  override fun report(reason: WriteRejectionReason) {
    reported += reason
    emitted.tryEmit(reason)
  }

  /**
   * Waits for the server to answer [firestore]'s writes, then asserts that exactly one refusal,
   * [expected], was reported: none would be lost, two would be shown twice.
   */
  suspend fun assertExactlyOne(expected: WriteRejectionReason, firestore: FirebaseFirestore) {
    firestore.awaitServerAnswers()
    withContext(Dispatchers.Default) {
      // The failure listener runs just after the write's answer: give it a moment
      withTimeout(ANSWER_TIMEOUT_MILLIS) { while (reported.isEmpty()) delay(POLL_MILLIS) }
      delay(SETTLE_MILLIS)
    }
    assertEquals(listOf(expected), reported.toList())
  }

  /** Waits for the server to answer, then asserts nothing was refused. */
  suspend fun assertNone(firestore: FirebaseFirestore) {
    firestore.awaitServerAnswers()
    withContext(Dispatchers.Default) { delay(SETTLE_MILLIS) }
    assertEquals(emptyList<WriteRejectionReason>(), reported.toList())
  }

  private companion object {
    const val ANSWER_TIMEOUT_MILLIS = 10_000L
    const val POLL_MILLIS = 20L
    const val SETTLE_MILLIS = 300L
  }
}
