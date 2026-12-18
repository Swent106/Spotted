// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeBlockRepository
import com.android.spotted.model.fakes.FakeReportRepository
import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.model.moderation.UserReport
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Blocking and reporting an alert's owner from Alert detail (#414). */
@OptIn(ExperimentalCoroutinesApi::class)
class AlertDetailModerationTest {
  private val testDispatcher = StandardTestDispatcher()
  private lateinit var alertRepository: FakeAlertRepository
  private lateinit var authRepository: FakeAuthRepository
  private lateinit var blockRepository: FakeBlockRepository
  private lateinit var reportRepository: FakeReportRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    alertRepository = FakeAlertRepository()
    authRepository = FakeAuthRepository()
    blockRepository = FakeBlockRepository()
    reportRepository = FakeReportRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  /** Alert detail of [alert], loaded, for the signed-in user. */
  private suspend fun loaded(alert: Alert = OTHERS): AlertDetailViewModel {
    authRepository.signInWithGoogle("token")
    alertRepository.publishAlert(alert)
    return AlertDetailViewModel(
            alertRepository,
            authRepository = authRepository,
            now = { NOW },
            blockRepository = blockRepository,
            reportRepository = reportRepository,
        )
        .apply { loadAlert(alert.id) }
  }

  @Test
  fun blockOwner_blocksThem_andTheScreenGoesBack() =
      runTest(testDispatcher) {
        val viewModel = loaded()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canModerate)

        viewModel.blockOwner()
        advanceUntilIdle()

        assertEquals(setOf(OWNER), blockRepository.blockedBy(ME))
        // The block list will say they own Luna
        assertEquals(
            BlockContext(BlockedRole.OWNER, "Luna"),
            blockRepository.contextOf(ME, OWNER),
        )
        assertTrue(viewModel.uiState.value.ownerBlocked)
        assertNull(viewModel.uiState.value.moderationErrorMessage)
      }

  @Test
  fun blockFails_showsAnError_andStays() =
      runTest(testDispatcher) {
        val viewModel = loaded()
        advanceUntilIdle()
        blockRepository.failure = IOException("offline")

        viewModel.blockOwner()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.ownerBlocked)
        assertEquals(
            AlertDetailViewModel.BLOCK_FAILED,
            viewModel.uiState.value.moderationErrorMessage,
        )
      }

  @Test
  fun reportOwner_sendsTheReportAboutThisAlert_once() =
      runTest(testDispatcher) {
        val viewModel = loaded()
        advanceUntilIdle()

        viewModel.reportOwner(ReportReason.SPAM)
        advanceUntilIdle()

        assertEquals(
            listOf(UserReport(ME, OWNER, OTHERS.id, ReportReason.SPAM, NOW)),
            reportRepository.reports,
        )
        assertTrue(viewModel.uiState.value.isReported)
        assertEquals(AlertDetailViewModel.REPORTED, viewModel.uiState.value.moderationMessage)
        viewModel.clearModerationMessage()
        assertNull(viewModel.uiState.value.moderationMessage)

        viewModel.reportOwner(ReportReason.OTHER)
        advanceUntilIdle()

        assertEquals(1, reportRepository.reports.size)
        assertEquals(
            AlertDetailViewModel.ALREADY_REPORTED,
            viewModel.uiState.value.moderationErrorMessage,
        )
      }

  @Test
  fun reportFails_showsAnError() =
      runTest(testDispatcher) {
        val viewModel = loaded()
        advanceUntilIdle()
        reportRepository.failure = IOException("offline")

        viewModel.reportOwner(ReportReason.INAPPROPRIATE)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isReported)
        assertEquals(
            AlertDetailViewModel.REPORT_FAILED,
            viewModel.uiState.value.moderationErrorMessage,
        )
      }

  @Test
  fun ownAlert_cantBeModerated() =
      runTest(testDispatcher) {
        val viewModel = loaded(OTHERS.copy(id = "mine", ownerId = ME))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canModerate)
        viewModel.blockOwner()
        viewModel.reportOwner(ReportReason.SPAM)
        advanceUntilIdle()

        assertTrue(blockRepository.blockedBy(ME).isEmpty())
        assertTrue(reportRepository.reports.isEmpty())
      }

  @Test
  fun signedOut_doesNothing() =
      runTest(testDispatcher) {
        val viewModel = loaded()
        advanceUntilIdle()
        authRepository.signOut()

        viewModel.blockOwner()
        viewModel.reportOwner(ReportReason.SPAM)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.ownerBlocked)
        assertTrue(reportRepository.reports.isEmpty())
      }

  private companion object {
    const val ME = "fake_uid_from_token"
    const val OWNER = "owner-1"
    const val NOW = 1_700_000_000_000L
    val OTHERS =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            ownerId = OWNER,
            lastKnownLocation = Location(46.2, 6.1),
            lostAtMillis = NOW,
            petName = "Luna",
            petSpecies = Species.CAT,
        )
  }
}
