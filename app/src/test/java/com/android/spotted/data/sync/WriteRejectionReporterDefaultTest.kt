// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReason
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WriteRejectionReporterDefaultTest {
  private val denied =
      WriteRejection(WriteRejectionReason.PERMISSION_DENIED, "pets/milo", WriteKind.PET)
  private val missing = WriteRejection(WriteRejectionReason.NOT_FOUND, "users/u1", WriteKind.PET)
  private val other = WriteRejection(WriteRejectionReason.OTHER, "reports/r1", WriteKind.PET)

  @Test
  fun aCollector_getsEachRefusalOnce_inOrder() =
      runTest(UnconfinedTestDispatcher()) {
        val reporter = WriteRejectionReporterDefault()
        val collected =
            async(start = CoroutineStart.UNDISPATCHED) { reporter.rejections.take(2).toList() }

        reporter.report(denied)
        reporter.report(missing)

        assertEquals(listOf(denied, missing), collected.await())
      }

  @Test
  fun refusalsMadeWhileNobodyCollects_areKeptUntilSomeoneDoes() =
      runTest(UnconfinedTestDispatcher()) {
        // Before #623's collector starts (e.g. a refusal arriving while the app starts)
        val reporter = WriteRejectionReporterDefault()
        reporter.report(denied)
        reporter.report(missing)

        assertEquals(listOf(denied, missing), reporter.rejections.take(2).toList())
      }

  @Test
  fun aRefusalAlreadyCollected_isNotSeenAgainByTheNextCollector() =
      runTest(UnconfinedTestDispatcher()) {
        // A screen collecting again (e.g. back from the background) doesn't show it twice
        val reporter = WriteRejectionReporterDefault()
        reporter.report(denied)
        reporter.rejections.take(1).toList()

        reporter.report(other)

        assertEquals(listOf(other), reporter.rejections.take(1).toList())
      }
}
