// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** How long [writeAndWaitBriefly] waits for the server before leaving the write to Firestore. */
const val SERVER_ANSWER_TIMEOUT_MILLIS = 10_000L

/** Runs listeners on the thread that ends the task: Firestore's own, never the main thread. */
private val onFirestoreThread = Executor { it.run() }

/**
 * Starts [write] on [document] and returns without waiting for the server.
 *
 * Firestore applies the write to the phone's cache at once (screens observing it update) and sends
 * it to the server when it can, even after a restart. Its [Task] only ends when the server answers,
 * which offline never happens: waiting for it would leave the screen on "Saving…". So this returns
 * success as soon as the write is started, and a later refusal goes to [rejections], exactly once.
 *
 * Fails only if the write can't even start (e.g. invalid data): Firestore then throws at once.
 *
 * Known limit: if the app is killed before the server answers, the write is still sent on the next
 * start, but this listener is gone, so a refusal of it is not reported.
 */
fun startWrite(
    rejections: WriteRejectionReporter,
    document: DocumentReference,
    write: (DocumentReference) -> Task<*>,
): Result<Unit> =
    try {
      write(document).addOnFailureListener(onFirestoreThread) { error ->
        rejections.report(rejectionOf(error, document))
      }
      Result.success(Unit)
    } catch (exception: Exception) {
      Result.failure(exception)
    }

/**
 * Starts [write] on [document] and waits for the server's answer for at most [timeoutMillis]: for
 * writes made online, whose refusal the caller must see (sign-up, sending a sighting).
 * - The server answers in time: its answer is returned, a refusal as a failure.
 * - It doesn't (the network dropped): success, as Firestore keeps the write and sends it later,
 *   like [startWrite]; a later refusal goes to [rejections].
 *
 * Each refusal is returned or reported, never both. Never waits longer than [timeoutMillis], so it
 * can't hang like awaiting the [Task] did. Cancelling the caller stops the wait, not the write, and
 * a refusal then goes to [rejections].
 */
suspend fun writeAndWaitBriefly(
    rejections: WriteRejectionReporter,
    document: DocumentReference,
    timeoutMillis: Long = SERVER_ANSWER_TIMEOUT_MILLIS,
    write: (DocumentReference) -> Task<*>,
): Result<Unit> {
  val task =
      try {
        write(document)
      } catch (exception: Exception) {
        return Result.failure(exception)
      }
  // Whoever sets it to false first owns a refusal: the waiting caller, or the reporter after it
  val callerWaiting = AtomicBoolean(true)
  task.addOnFailureListener(onFirestoreThread) { error ->
    if (!callerWaiting.compareAndSet(true, false)) {
      rejections.report(rejectionOf(error, document))
    }
  }
  val answer =
      try {
        withTimeoutOrNull(timeoutMillis) {
          try {
            task.await()
            Result.success(Unit)
          } catch (exception: CancellationException) {
            throw exception
          } catch (exception: Exception) {
            Result.failure<Unit>(exception)
          }
        }
      } catch (cancelled: CancellationException) {
        // The caller stopped waiting (e.g. its screen closed): hand a refusal to the reporter
        if (!callerWaiting.compareAndSet(true, false)) {
          task.exception?.let { rejections.report(rejectionOf(it, document)) }
        }
        throw cancelled
      }
  return when {
    answer != null -> answer
    // No answer yet: from now on a refusal is reported
    callerWaiting.compareAndSet(true, false) -> Result.success(Unit)
    // Refused just as the time ran out: the listener left it to the caller
    else -> Result.failure(task.exception ?: IllegalStateException("The write was refused"))
  }
}

/** The [WriteRejectionReason] of a write that failed with [error]. */
fun rejectionReasonOf(error: Throwable): WriteRejectionReason =
    when ((error as? FirebaseFirestoreException)?.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED -> WriteRejectionReason.PERMISSION_DENIED
      FirebaseFirestoreException.Code.NOT_FOUND -> WriteRejectionReason.NOT_FOUND
      else -> WriteRejectionReason.OTHER
    }

private fun rejectionOf(error: Throwable, document: DocumentReference) =
    WriteRejection(rejectionReasonOf(error), document.path)
