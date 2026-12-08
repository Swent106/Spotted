// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.sync.WriteRejectionReporter
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * [WriteRejectionReporter] backed by a [SharedFlow]. [report] never blocks and may be called from
 * any thread: Firestore calls it from its own.
 */
class WriteRejectionReporterDefault : WriteRejectionReporter {
  private val _rejections =
      MutableSharedFlow<WriteRejectionReason>(
          extraBufferCapacity = BUFFER,
          onBufferOverflow = BufferOverflow.DROP_OLDEST,
      )

  override val rejections: SharedFlow<WriteRejectionReason> = _rejections.asSharedFlow()

  override fun report(reason: WriteRejectionReason) {
    _rejections.tryEmit(reason)
  }

  companion object {
    private const val BUFFER = 16

    /** The one the repositories use by default, so a single collector sees every refusal. */
    val shared: WriteRejectionReporter = WriteRejectionReporterDefault()
  }
}
