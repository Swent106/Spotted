// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeBlockRepository
import com.android.spotted.model.fakes.FakeReportRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.fakes.FakeTrustRepository
import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.model.moderation.UserReport
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Blocking and reporting a sighting's reporter from My alert (#414). */
@OptIn(ExperimentalCoroutinesApi::class)
class MyAlertModerationTest {
  private val testDispatcher = StandardTestDispatcher()
  private lateinit var alertRepository: FakeAlertRepository
  private lateinit var sightingRepository: FakeSightingRepository
  private lateinit var authRepository: FakeAuthRepository
  private lateinit var blockRepository: FakeBlockRepository
  private lateinit var reportRepository: FakeReportRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    alertRepository = FakeAlertRepository(now = { NOW })
    sightingRepository = FakeSightingRepository()
    authRepository = FakeAuthRepository()
    blockRepository = FakeBlockRepository()
    reportRepository = FakeReportRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun viewModel() =
      MyAlertViewModel(
          alertId = ALERT.id,
          alertRepository = alertRepository,
          sightingRepository = sightingRepository,
          trustRepository = FakeTrustRepository(sightings = sightingRepository),
          authRepository = authRepository,
          now = { NOW },
          blockRepository = blockRepository,
          reportRepository = reportRepository,
      )

  /** The owner signed in, on their alert with a sighting by [MARC] and one by [SOFIA]. */
  private suspend fun ownerWithSightings(): MyAlertViewModel {
    authRepository.signInWithGoogle("token")
    alertRepository.publishAlert(ALERT)
    sightingRepository.reportSighting(BY_MARC)
    sightingRepository.reportSighting(BY_SOFIA)
    return viewModel()
  }

  @Test
  fun blockReporter_hidesTheirSightings_andTheLikelyAreaWithoutThem() =
      runTest(testDispatcher) {
        val viewModel = ownerWithSightings()
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.likelyArea)

        viewModel.blockReporter(BY_MARC.id)
        advanceUntilIdle()

        assertEquals(setOf(MARC), blockRepository.blockedBy(OWNER))
        // The block list will say they helped on Luna's alert
        assertEquals(
            BlockContext(BlockedRole.HELPER, "Luna"),
            blockRepository.contextOf(OWNER, MARC),
        )
        assertEquals(listOf(BY_SOFIA), viewModel.uiState.value.sightings)
        // Marc's was the only confirmed sighting
        assertNull(viewModel.uiState.value.likelyArea)
        assertEquals(MyAlertViewModel.BLOCKED, viewModel.uiState.value.moderationMessage)

        viewModel.clearModerationMessage()
        assertNull(viewModel.uiState.value.moderationMessage)
      }

  @Test
  fun unblockElsewhere_bringsTheSightingsBack() =
      runTest(testDispatcher) {
        blockRepository.block(OWNER, MARC)
        val viewModel = ownerWithSightings()
        advanceUntilIdle()
        assertEquals(listOf(BY_SOFIA), viewModel.uiState.value.sightings)

        blockRepository.unblock(OWNER, MARC)
        advanceUntilIdle()

        assertEquals(setOf(BY_MARC, BY_SOFIA), viewModel.uiState.value.sightings.toSet())
        assertNotNull(viewModel.uiState.value.likelyArea)
      }

  @Test
  fun blockListCantBeRead_sightingsStillShow() =
      runTest(testDispatcher) {
        blockRepository.failure = IOException("offline")
        val viewModel = ownerWithSightings()
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.sightings.size)
        assertNull(viewModel.uiState.value.errorMessage)
      }

  @Test
  fun blockFails_showsAnError_andKeepsTheSightings() =
      runTest(testDispatcher) {
        val viewModel = ownerWithSightings()
        advanceUntilIdle()
        blockRepository.failure = IOException("offline")

        viewModel.blockReporter(BY_MARC.id)
        advanceUntilIdle()

        assertEquals(MyAlertViewModel.BLOCK_FAILED, viewModel.uiState.value.moderationErrorMessage)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(2, viewModel.uiState.value.sightings.size)
        assertNull(viewModel.uiState.value.moderationMessage)
      }

  @Test
  fun reportReporter_sendsTheReport_once() =
      runTest(testDispatcher) {
        val viewModel = ownerWithSightings()
        advanceUntilIdle()

        viewModel.reportReporter(BY_MARC.id, ReportReason.FAKE_SIGHTING)
        advanceUntilIdle()

        assertEquals(
            listOf(UserReport(OWNER, MARC, BY_MARC.id, ReportReason.FAKE_SIGHTING, NOW)),
            reportRepository.reports,
        )
        assertEquals(MyAlertViewModel.REPORTED, viewModel.uiState.value.moderationMessage)
        assertEquals(setOf(BY_MARC.id), viewModel.uiState.value.reportedSightingIds)
        // Reporting does not hide the sighting
        assertEquals(2, viewModel.uiState.value.sightings.size)

        viewModel.reportReporter(BY_MARC.id, ReportReason.SPAM)
        advanceUntilIdle()

        assertEquals(1, reportRepository.reports.size)
        assertEquals(
            MyAlertViewModel.ALREADY_REPORTED,
            viewModel.uiState.value.moderationErrorMessage,
        )
      }

  @Test
  fun reportFails_showsAnError() =
      runTest(testDispatcher) {
        val viewModel = ownerWithSightings()
        advanceUntilIdle()
        reportRepository.failure = IOException("offline")

        viewModel.reportReporter(BY_MARC.id, ReportReason.SPAM)
        advanceUntilIdle()

        assertEquals(MyAlertViewModel.REPORT_FAILED, viewModel.uiState.value.moderationErrorMessage)
        assertTrue(viewModel.uiState.value.reportedSightingIds.isEmpty())
      }

  @Test
  fun unknownSighting_orNotSignedIn_doesNothing() =
      runTest(testDispatcher) {
        val viewModel = ownerWithSightings()
        advanceUntilIdle()

        viewModel.blockReporter("unknown")
        viewModel.reportReporter("unknown", ReportReason.OTHER)
        authRepository.signOut()
        viewModel.blockReporter(BY_MARC.id)
        viewModel.reportReporter(BY_MARC.id, ReportReason.OTHER)
        advanceUntilIdle()

        assertTrue(blockRepository.blockedBy(OWNER).isEmpty())
        assertTrue(reportRepository.reports.isEmpty())
        assertNull(viewModel.uiState.value.moderationMessage)
      }

  @Test
  fun ownSighting_cantBeBlockedNorReported() =
      runTest(testDispatcher) {
        val viewModel = ownerWithSightings()
        val own = BY_SOFIA.copy(id = "own", reporterId = OWNER)
        sightingRepository.reportSighting(own)
        advanceUntilIdle()

        viewModel.blockReporter(own.id)
        viewModel.reportReporter(own.id, ReportReason.OTHER)
        advanceUntilIdle()

        assertTrue(blockRepository.blockedBy(OWNER).isEmpty())
        assertTrue(reportRepository.reports.isEmpty())
      }

  private companion object {
    const val OWNER = "fake_uid_from_token"
    const val MARC = "marc"
    const val SOFIA = "sofia"
    const val NOW = 1_700_000_000_000L
    val ALERT =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            ownerId = OWNER,
            lastKnownLocation = Location(46.2, 6.1),
            lostAtMillis = NOW,
            petName = "Luna",
            petSpecies = Species.CAT,
        )
    val BY_MARC =
        Sighting(
            id = "s-marc",
            reporterId = MARC,
            location = Location(46.21, 6.11),
            seenAtMillis = NOW,
            species = Species.CAT,
            alertId = ALERT.id,
            status = SightingStatus.CONFIRMED,
        )
    val BY_SOFIA = BY_MARC.copy(id = "s-sofia", reporterId = SOFIA, status = SightingStatus.PENDING)
  }
}
