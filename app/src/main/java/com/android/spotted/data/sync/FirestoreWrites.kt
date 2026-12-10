// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** How long [writeAndWaitBriefly] waits for the server before leaving the write to Firestore. */
const val SERVER_ANSWER_TIMEOUT_MILLIS = 10_000L

/** Runs listeners on the thread that ends the task: Firestore's own, never the main thread. */
private val onFirestoreThread = Executor { it.run() }

/**
 * How many writes started here the server hasn't answered yet (#623): every offline write goes
 * through [startWrite] or [writeAndWaitBriefly], whatever it changes, deletes included.
 *
 * shortcut: kept in memory, so it starts at 0 again if the app is killed with writes still waiting
 * (Firestore still sends them); count Firestore's own pending writes if that matters.
 */
object PendingWrites {
  private val waiting = MutableStateFlow(0)
  val count: StateFlow<Int> = waiting.asStateFlow()

  /** Counts [task] until the server answers it, accepted or refused. */
  fun track(task: Task<*>) {
    waiting.update { it + 1 }
    task.addOnCompleteListener(onFirestoreThread) { waiting.update { it - 1 } }
  }
}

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
    kind: WriteKind,
    write: (DocumentReference) -> Task<*>,
): Result<Unit> =
    try {
      val task = write(document)
      PendingWrites.track(task)
      task.addOnFailureListener(onFirestoreThread) { error ->
        rejections.report(rejectionOf(error, document, kind))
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
    kind: WriteKind,
    timeoutMillis: Long = SERVER_ANSWER_TIMEOUT_MILLIS,
    write: (DocumentReference) -> Task<*>,
): Result<Unit> {
  val task =
      try {
        write(document)
      } catch (exception: Exception) {
        return Result.failure(exception)
      }
  PendingWrites.track(task)
  // Whoever sets it to false first owns a refusal: the waiting caller, or the reporter after it
  val callerWaiting = AtomicBoolean(true)
  task.addOnFailureListener(onFirestoreThread) { error ->
    if (!callerWaiting.compareAndSet(true, false)) {
      rejections.report(rejectionOf(error, document, kind))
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
          task.exception?.let { rejections.report(rejectionOf(it, document, kind)) }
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

private fun rejectionOf(error: Throwable, document: DocumentReference, kind: WriteKind) =
    WriteRejection(rejectionReasonOf(error), document.path, kind)
