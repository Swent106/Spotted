// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.sync.WriteRejectionReporter
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * [WriteRejectionReporter] for tests: [reported] keeps every refusal, in order, so a test can check
 * there was exactly one. Safe to call from any thread, like Firestore does.
 */
class FakeWriteRejectionReporter : WriteRejectionReporter {
  val reported: MutableList<WriteRejectionReason> = CopyOnWriteArrayList()
  private val emitted = MutableSharedFlow<WriteRejectionReason>(extraBufferCapacity = 16)

  override val rejections: Flow<WriteRejectionReason> = emitted

  override fun report(reason: WriteRejectionReason) {
    reported += reason
    emitted.tryEmit(reason)
  }
}
