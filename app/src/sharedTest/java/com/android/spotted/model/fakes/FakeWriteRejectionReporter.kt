// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.sync.WriteRejectionReporter
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * [WriteRejectionReporter] for the unit and the instrumented tests: [reported] keeps every refusal,
 * in order, so a test can check how many there were. Safe to call from any thread, like Firestore
 * does.
 */
class FakeWriteRejectionReporter : WriteRejectionReporter {
  val reported: MutableList<WriteRejection> = CopyOnWriteArrayList()
  private val emitted = MutableSharedFlow<WriteRejection>(extraBufferCapacity = 16)

  /** The reasons of [reported], in order. */
  val reasons: List<WriteRejectionReason>
    get() = reported.map { it.reason }

  override val rejections: Flow<WriteRejection> = emitted

  override fun report(rejection: WriteRejection) {
    reported += rejection
    emitted.tryEmit(rejection)
  }
}
