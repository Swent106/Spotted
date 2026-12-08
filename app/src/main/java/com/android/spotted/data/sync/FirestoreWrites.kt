// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestoreException

/**
 * Starts the Firestore write made by [write] and returns without waiting for the server.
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
fun startWrite(rejections: WriteRejectionReporter, write: () -> Task<*>): Result<Unit> =
    try {
      // Runs on the thread that ends the task: Firestore's own, never the main thread
      write().addOnFailureListener({ it.run() }) { error ->
        rejections.report(rejectionReasonOf(error))
      }
      Result.success(Unit)
    } catch (exception: Exception) {
      Result.failure(exception)
    }

/** The [WriteRejectionReason] of a write that failed with [error]. */
fun rejectionReasonOf(error: Throwable): WriteRejectionReason =
    when ((error as? FirebaseFirestoreException)?.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED -> WriteRejectionReason.PERMISSION_DENIED
      FirebaseFirestoreException.Code.NOT_FOUND -> WriteRejectionReason.NOT_FOUND
      else -> WriteRejectionReason.OTHER
    }
