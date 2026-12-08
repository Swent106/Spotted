// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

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

  @Test
  fun aCollector_getsEachReportOnce_inOrder() =
      runTest(UnconfinedTestDispatcher()) {
        val reporter = WriteRejectionReporterDefault()
        val collected =
            async(start = CoroutineStart.UNDISPATCHED) { reporter.rejections.take(2).toList() }

        reporter.report(WriteRejectionReason.PERMISSION_DENIED)
        reporter.report(WriteRejectionReason.NOT_FOUND)

        assertEquals(
            listOf(WriteRejectionReason.PERMISSION_DENIED, WriteRejectionReason.NOT_FOUND),
            collected.await(),
        )
      }

  @Test
  fun aReportMadeBeforeCollecting_isNotReplayed() =
      runTest(UnconfinedTestDispatcher()) {
        val reporter = WriteRejectionReporterDefault()
        reporter.report(WriteRejectionReason.OTHER)

        val collected =
            async(start = CoroutineStart.UNDISPATCHED) { reporter.rejections.take(1).toList() }
        reporter.report(WriteRejectionReason.NOT_FOUND)

        assertEquals(listOf(WriteRejectionReason.NOT_FOUND), collected.await())
      }
}
