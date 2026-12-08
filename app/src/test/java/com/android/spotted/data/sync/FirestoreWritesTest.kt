// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sync.WriteRejectionReason
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [startWrite] with a [TaskCompletionSource] standing in for a Firestore write: offline, its task
 * never ends, which is what made the saves of #621 hang.
 */
class FirestoreWritesTest {
  private val rejections = FakeWriteRejectionReporter()

  @Test
  fun aWriteTheServerNeverAnswers_succeedsAtOnce() {
    val serverAnswer = TaskCompletionSource<Void>()

    val result = startWrite(rejections) { serverAnswer.task }

    assertTrue(result.isSuccess)
    assertTrue(rejections.reported.isEmpty())
  }

  @Test
  fun aWriteTheServerAccepts_reportsNothing() {
    val serverAnswer = TaskCompletionSource<Void>()
    startWrite(rejections) { serverAnswer.task }

    serverAnswer.setResult(null)

    assertTrue(rejections.reported.isEmpty())
  }

  @Test
  fun aWriteTheRulesRefuseLater_isReportedExactlyOnce() {
    val serverAnswer = TaskCompletionSource<Void>()
    startWrite(rejections) { serverAnswer.task }

    serverAnswer.setException(FirebaseFirestoreException("denied", Code.PERMISSION_DENIED))

    assertEquals(listOf(WriteRejectionReason.PERMISSION_DENIED), rejections.reported)
  }

  @Test
  fun eachRefusedWrite_isReportedOnce_inTheOrderTheyArrive() {
    val first = TaskCompletionSource<Void>()
    val second = TaskCompletionSource<Void>()
    startWrite(rejections) { first.task }
    startWrite(rejections) { second.task }

    second.setException(FirebaseFirestoreException("gone", Code.NOT_FOUND))
    first.setException(FirebaseFirestoreException("denied", Code.PERMISSION_DENIED))

    assertEquals(
        listOf(WriteRejectionReason.NOT_FOUND, WriteRejectionReason.PERMISSION_DENIED),
        rejections.reported,
    )
  }

  @Test
  fun aWriteThatCantStart_failsAtOnce_andReportsNothing() {
    val invalid = IllegalArgumentException("Invalid data")

    val result = startWrite(rejections) { throw invalid }

    assertSame(invalid, result.exceptionOrNull())
    assertTrue(rejections.reported.isEmpty())
  }

  @Test
  fun firestoreCodes_mapToTheirReason_andEverythingElseIsOther() {
    Code.entries
        .filter { it != Code.OK } // Firestore refuses to create an exception for OK
        .forEach { code ->
          val expected =
              when (code) {
                Code.PERMISSION_DENIED -> WriteRejectionReason.PERMISSION_DENIED
                Code.NOT_FOUND -> WriteRejectionReason.NOT_FOUND
                else -> WriteRejectionReason.OTHER
              }
          assertEquals(code.name, expected, rejectionReasonOf(FirebaseFirestoreException("", code)))
        }
    assertEquals(WriteRejectionReason.OTHER, rejectionReasonOf(IOException("not Firestore")))
  }
}
