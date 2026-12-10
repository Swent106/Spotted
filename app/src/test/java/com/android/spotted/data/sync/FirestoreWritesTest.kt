// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejection
import com.android.spotted.model.sync.WriteRejectionReason
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/**
 * The write helpers, with a [TaskCompletionSource] standing in for a Firestore write: offline, its
 * task never ends, which is what made the saves of #621 hang.
 */
class FirestoreWritesTest {
  private val rejections = FakeWriteRejectionReporter()
  private val document = mock<DocumentReference> { on { path } doReturn "pets/milo" }
  private val serverAnswer = TaskCompletionSource<Void>()

  private fun denied() = FirebaseFirestoreException("denied", Code.PERMISSION_DENIED)

  // startWrite: never waits

  @Test
  fun pendingWrites_countsAWriteUntilTheServerAnswers_acceptedOrRefused() {
    val before = PendingWrites.count.value
    val refused = TaskCompletionSource<Void>()
    startWrite(rejections, document, WriteKind.PET) { serverAnswer.task }
    startWrite(rejections, document, WriteKind.PET) { refused.task }
    assertEquals(before + 2, PendingWrites.count.value)

    serverAnswer.setResult(null)
    refused.setException(denied())

    assertEquals(before, PendingWrites.count.value)
  }

  @Test
  fun pendingWrites_doesNotCountAWriteThatCannotStart() {
    val before = PendingWrites.count.value

    startWrite(rejections, document, WriteKind.PET) { throw IllegalArgumentException("invalid") }

    assertEquals(before, PendingWrites.count.value)
  }

  @Test
  fun startWrite_whenTheServerNeverAnswers_succeedsAtOnce() {
    val result = startWrite(rejections, document, WriteKind.PET) { serverAnswer.task }

    assertTrue(result.isSuccess)
    assertTrue(rejections.reported.isEmpty())
  }

  @Test
  fun startWrite_whenTheServerAccepts_reportsNothing() {
    startWrite(rejections, document, WriteKind.PET) { serverAnswer.task }

    serverAnswer.setResult(null)

    assertTrue(rejections.reported.isEmpty())
  }

  @Test
  fun startWrite_whenTheRulesRefuseLater_reportsItOnce_withTheDocument() {
    startWrite(rejections, document, WriteKind.PET) { serverAnswer.task }

    serverAnswer.setException(denied())

    assertEquals(
        listOf(WriteRejection(WriteRejectionReason.PERMISSION_DENIED, "pets/milo", WriteKind.PET)),
        rejections.reported,
    )
  }

  @Test
  fun startWrite_reportsEachRefusedWriteOnce_inTheOrderTheyArrive() {
    val first = TaskCompletionSource<Void>()
    val second = TaskCompletionSource<Void>()
    startWrite(rejections, document, WriteKind.PET) { first.task }
    startWrite(rejections, document, WriteKind.PET) { second.task }

    second.setException(FirebaseFirestoreException("gone", Code.NOT_FOUND))
    first.setException(denied())

    assertEquals(
        listOf(WriteRejectionReason.NOT_FOUND, WriteRejectionReason.PERMISSION_DENIED),
        rejections.reasons,
    )
  }

  @Test
  fun startWrite_whenTheWriteCantStart_failsAtOnce_andReportsNothing() {
    val invalid = IllegalArgumentException("Invalid data")

    val result = startWrite(rejections, document, WriteKind.PET) { throw invalid }

    assertSame(invalid, result.exceptionOrNull())
    assertTrue(rejections.reported.isEmpty())
  }

  @Test
  fun startWrite_passesTheDocumentToTheWrite() {
    var written: DocumentReference? = null

    startWrite(rejections, document, WriteKind.PET) {
      written = it
      serverAnswer.task
    }

    assertSame(document, written)
  }

  // writeAndWaitBriefly: waits for the server, but never longer than the limit

  @Test
  fun writeAndWaitBriefly_whenTheServerAccepts_succeeds() = runTest {
    val result = async {
      writeAndWaitBriefly(rejections, document, WriteKind.PET) { serverAnswer.task }
    }
    runCurrent()

    serverAnswer.setResult(null)

    assertTrue(result.await().isSuccess)
    assertTrue(rejections.reported.isEmpty())
  }

  @Test
  fun writeAndWaitBriefly_whenTheServerRefusesInTime_failsWithTheRefusal_andDoesntReportIt() =
      runTest {
        val refusal = denied()
        val result = async {
          writeAndWaitBriefly(rejections, document, WriteKind.PET) { serverAnswer.task }
        }
        runCurrent()

        serverAnswer.setException(refusal)

        assertSame(refusal, result.await().exceptionOrNull())
        // Returned to the caller: reporting it too would tell the user twice
        assertTrue(rejections.reported.isEmpty())
      }

  @Test
  fun writeAndWaitBriefly_whenTheServerDoesntAnswer_succeedsAtTheLimit_notBefore() = runTest {
    val result = async {
      writeAndWaitBriefly(rejections, document, WriteKind.PET) { serverAnswer.task }
    }

    advanceTimeBy(SERVER_ANSWER_TIMEOUT_MILLIS - 1)
    assertFalse("returned before the limit", result.isCompleted)
    advanceTimeBy(2)

    // Firestore keeps the write and sends it later
    assertTrue(result.await().isSuccess)
  }

  @Test
  fun writeAndWaitBriefly_aRefusalAfterTheLimit_isReportedOnce() = runTest {
    val result = async {
      writeAndWaitBriefly(rejections, document, WriteKind.PET) { serverAnswer.task }
    }
    advanceTimeBy(SERVER_ANSWER_TIMEOUT_MILLIS + 1)
    assertTrue(result.await().isSuccess)

    serverAnswer.setException(denied())

    assertEquals(listOf(WriteRejectionReason.PERMISSION_DENIED), rejections.reasons)
  }

  @Test
  fun writeAndWaitBriefly_whenTheCallerIsCancelled_aLaterRefusalIsReportedOnce() = runTest {
    // e.g. the form closed while sending: the write goes on, its refusal must not be lost
    val result = async {
      writeAndWaitBriefly(rejections, document, WriteKind.PET) { serverAnswer.task }
    }
    runCurrent()
    result.cancel()
    runCurrent()

    serverAnswer.setException(denied())

    assertEquals(listOf(WriteRejectionReason.PERMISSION_DENIED), rejections.reasons)
  }

  @Test
  fun writeAndWaitBriefly_usesTheGivenLimit() = runTest {
    val result = async {
      writeAndWaitBriefly(rejections, document, WriteKind.PET, timeoutMillis = 200) {
        serverAnswer.task
      }
    }

    advanceTimeBy(201)

    assertTrue(result.isCompleted)
    assertTrue(result.await().isSuccess)
  }

  @Test
  fun writeAndWaitBriefly_whenTheWriteCantStart_failsAtOnce() = runTest {
    val invalid = IllegalArgumentException("Invalid data")

    val result = writeAndWaitBriefly(rejections, document, WriteKind.PET) { throw invalid }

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
