// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import android.util.Log
import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReporter
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * [WriteRejectionReporter] backed by a [Channel]: each refusal goes to one collector, once, and the
 * last [BUFFER] refusals made while nobody collects are kept until someone does. [report] never
 * blocks and may be called from any thread: Firestore calls it from its own.
 *
 * Every refusal is also logged. The user is told in #623; until then a refused write is only undone
 * on the phone (Firestore rolls its cache back) and logged here.
 */
class WriteRejectionReporterDefault : WriteRejectionReporter {
  private val pending =
      Channel<WriteRejection>(capacity = BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)

  override val rejections: Flow<WriteRejection> = pending.receiveAsFlow()

  override fun report(rejection: WriteRejection) {
    Log.w(TAG, "The server refused a write to ${rejection.documentPath}: ${rejection.reason}")
    pending.trySend(rejection)
  }

  companion object {
    private const val TAG = "WriteRejection"
    private const val BUFFER = 8

    /** The one the repositories use by default, so a single collector sees every refusal. */
    val shared: WriteRejectionReporter = WriteRejectionReporterDefault()
  }
}
