// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.sighting

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.fakes.FakeSightingRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks that the fake follows the [SightingRepository] contract the ViewModel tests rely on. */
class FakeSightingRepositoryTest {
  private val repository = FakeSightingRepository()

  @Test
  fun getNewId_returnsDeterministicUniqueIds() {
    assertEquals("sighting-1", repository.getNewId())
    assertEquals("sighting-2", repository.getNewId())
  }

  @Test
  fun reportSighting_storesSightingAndReturnsSuccess() = runTest {
    val sighting = sighting(id = "s1", alertId = "alert-1").copy(headingDegrees = 225)

    assertTrue(repository.reportSighting(sighting).isSuccess)
    assertEquals(listOf(sighting), repository.reportedSightings)
    assertEquals(225, repository.reportedSightings.single().headingDegrees)
  }

  @Test
  fun reportSighting_withSameId_replacesPreviousSighting() = runTest {
    repository.reportSighting(sighting(id = "s1", seenAtMillis = 1L))
    val updated = sighting(id = "s1", seenAtMillis = 2L)

    repository.reportSighting(updated)

    assertEquals(listOf(updated), repository.reportedSightings)
  }

  @Test
  fun getSightingsForAlert_returnsOnlyThatAlert_newestFirst() = runTest {
    val older = sighting(id = "s-old", alertId = "alert-1", seenAtMillis = 1L)
    val newer = sighting(id = "s-new", alertId = "alert-1", seenAtMillis = 2L)
    val otherAlert = sighting(id = "s-other", alertId = "alert-2", seenAtMillis = 3L)
    val unlinked = sighting(id = "s-none", alertId = null, seenAtMillis = 4L)
    listOf(older, newer, otherAlert, unlinked).forEach { repository.reportSighting(it) }

    assertEquals(listOf(newer, older), repository.getSightingsForAlert("alert-1").getOrThrow())
  }

  @Test
  fun getSightingsForAlert_withNoSightings_returnsEmptyList() = runTest {
    assertEquals(emptyList<Sighting>(), repository.getSightingsForAlert("alert-1").getOrThrow())
  }

  @Test
  fun reportFailure_failsReportWithoutStoring() = runTest {
    val error = IllegalStateException("report failed")
    repository.reportFailure = error

    val result = repository.reportSighting(sighting(id = "s1"))

    assertSame(error, result.exceptionOrNull())
    assertTrue(repository.reportedSightings.isEmpty())
  }

  @Test
  fun queryFailure_failsQueryButNotReport() = runTest {
    val error = IllegalStateException("query failed")
    repository.queryFailure = error

    assertTrue(repository.reportSighting(sighting(id = "s1", alertId = "alert-1")).isSuccess)
    assertSame(error, repository.getSightingsForAlert("alert-1").exceptionOrNull())
  }

  @Test
  fun observeSightingsForAlert_emitsCurrentListThenEveryChange() = runTest {
    val emissions = collectSightingsOf("alert-1")
    val older = sighting(id = "s-b", alertId = "alert-1", seenAtMillis = 1L)
    val sameTimeAsOlder = sighting(id = "s-a", alertId = "alert-1", seenAtMillis = 1L)
    val newer = sighting(id = "s-new", alertId = "alert-1", seenAtMillis = 2L)

    repository.reportSighting(older)
    repository.reportSighting(sameTimeAsOlder)
    repository.reportSighting(newer)
    repository.setSightingStatus("s-a", SightingStatus.CONFIRMED)

    assertEquals(
        listOf(
            emptyList(),
            listOf(older),
            listOf(sameTimeAsOlder, older),
            listOf(newer, sameTimeAsOlder, older),
            listOf(newer, sameTimeAsOlder.copy(status = SightingStatus.CONFIRMED), older),
        ),
        emissions.map { it.getOrThrow() },
    )
  }

  @Test
  fun observeSightingsForAlert_ignoresChangesToOtherAlertsAndUnlinkedSightings() = runTest {
    val emissions = collectSightingsOf("alert-1")

    repository.reportSighting(sighting(id = "s-other", alertId = "alert-2"))
    repository.reportSighting(sighting(id = "s-none", alertId = null))
    repository.setSightingStatus("s-other", SightingStatus.DISMISSED)

    assertEquals(listOf(Result.success(emptyList<Sighting>())), emissions)
  }

  @Test
  fun observeFailure_emitsFailureButOtherCallsStillWork() = runTest {
    val error = IllegalStateException("listener failed")
    repository.observeFailure = error

    val emissions = collectSightingsOf("alert-1")
    val reporterEmissions = collectSightingsBy("passerby-1")

    assertEquals(listOf(Result.failure<List<Sighting>>(error)), emissions)
    assertEquals(listOf(Result.failure<List<Sighting>>(error)), reporterEmissions)
    assertTrue(repository.reportSighting(sighting(id = "s1")).isSuccess)
    assertTrue(repository.getSightingsForAlert("alert-1").isSuccess)
  }

  @Test
  fun observeSightingsByReporter_emitsCurrentListThenEveryChange_withAndWithoutAlert() = runTest {
    val emissions = collectSightingsBy("passerby-1")
    val older = sighting(id = "s-b", alertId = "alert-1", seenAtMillis = 1L)
    val sameTimeNoAlert = sighting(id = "s-a", alertId = null, seenAtMillis = 1L)
    val newerOtherAlert = sighting(id = "s-new", alertId = "alert-2", seenAtMillis = 2L)

    repository.reportSighting(older)
    repository.reportSighting(sameTimeNoAlert)
    repository.reportSighting(newerOtherAlert)
    repository.setSightingStatus("s-b", SightingStatus.DISMISSED)

    assertEquals(
        listOf(
            emptyList(),
            listOf(older),
            listOf(sameTimeNoAlert, older),
            listOf(newerOtherAlert, sameTimeNoAlert, older),
            listOf(newerOtherAlert, sameTimeNoAlert, older.copy(status = SightingStatus.DISMISSED)),
        ),
        emissions.map { it.getOrThrow() },
    )
  }

  @Test
  fun observeSightingsByReporter_ignoresOtherReporters() = runTest {
    val emissions = collectSightingsBy("passerby-1")

    repository.reportSighting(sighting(id = "s-other", reporterId = "passerby-2"))
    repository.setSightingStatus("s-other", SightingStatus.DISMISSED)

    assertEquals(listOf(Result.success(emptyList<Sighting>())), emissions)
  }

  @Test
  fun observeSightingsByReporter_keepsOnlyTheMostRecent() = runTest {
    // One more than the limit, seen at 0..MAX: the oldest one (seen at 0) is left out, like in
    // Firestore
    val max = SightingRepository.MAX_RESULTS.toLong()
    (0L..max).forEach { repository.reportSighting(sighting(id = "s-$it", seenAtMillis = it)) }

    val latest = collectSightingsBy("passerby-1").last().getOrThrow()

    assertEquals(SightingRepository.MAX_RESULTS, latest.size)
    assertEquals("s-$max", latest.first().id)
    assertEquals("s-1", latest.last().id)
  }

  @Test
  fun observeSightingsByReporter_forAnotherUser_emitsEmptyListThenFailure() = runTest {
    repository.signedInUserId = "passerby-1"
    repository.reportSighting(sighting(id = "s-other", reporterId = "passerby-2"))

    val emissions = collectSightingsBy("passerby-2")

    assertEquals(2, emissions.size)
    assertEquals(emptyList<Sighting>(), emissions.first().getOrThrow())
    assertTrue(emissions.last().exceptionOrNull() is SecurityException)
  }

  @Test
  fun observeSightingsByReporter_whenSignedIn_stillListsMine() = runTest {
    repository.signedInUserId = "passerby-1"
    val mine = sighting(id = "s-mine")
    repository.reportSighting(mine)

    assertEquals(listOf(Result.success(listOf(mine))), collectSightingsBy("passerby-1"))
  }

  @Test
  fun setSightingStatus_changesOnlyTheStatus() = runTest {
    val sighting = sighting(id = "s1", alertId = "alert-1")
    repository.reportSighting(sighting)

    assertTrue(repository.setSightingStatus("s1", SightingStatus.CONFIRMED).isSuccess)
    assertEquals(
        listOf(sighting.copy(status = SightingStatus.CONFIRMED)),
        repository.reportedSightings,
    )

    // The owner can change their mind
    assertTrue(repository.setSightingStatus("s1", SightingStatus.DISMISSED).isSuccess)
    assertEquals(SightingStatus.DISMISSED, repository.reportedSightings.single().status)
  }

  @Test
  fun setSightingStatus_failsWithoutChangingAnything() = runTest {
    val unlinked = sighting(id = "s-none", alertId = null)
    val linked = sighting(id = "s1", alertId = "alert-1")
    repository.reportSighting(unlinked)
    repository.reportSighting(linked)

    // Unknown sighting, and a sighting that is not linked to any alert
    assertTrue(repository.setSightingStatus("missing", SightingStatus.CONFIRMED).isFailure)
    assertTrue(repository.setSightingStatus("s-none", SightingStatus.CONFIRMED).isFailure)
    // Injected failure
    val error = IllegalStateException("status failed")
    repository.statusFailure = error
    assertSame(
        error,
        repository.setSightingStatus("s1", SightingStatus.CONFIRMED).exceptionOrNull(),
    )

    assertEquals(listOf(unlinked, linked), repository.reportedSightings)
  }

  @Test
  fun reportSighting_isPendingByDefault_andKeepsTheStatusItIsGiven() = runTest {
    repository.reportSighting(sighting(id = "s1"))
    repository.reportSighting(sighting(id = "s2").copy(status = SightingStatus.CONFIRMED))

    assertEquals(
        listOf(SightingStatus.PENDING, SightingStatus.CONFIRMED),
        repository.reportedSightings.map { it.status },
    )
  }

  @Test
  fun reportSighting_sameIdAgain_failsOnceReviewedOrMovedToAnotherAlert() = runTest {
    val reviewed = sighting(id = "s-reviewed", alertId = "alert-1")
    val pending = sighting(id = "s-pending", alertId = "alert-1")
    val unlinked = sighting(id = "s-unlinked", alertId = null)
    listOf(reviewed, pending, unlinked).forEach { repository.reportSighting(it) }
    repository.setSightingStatus(reviewed.id, SightingStatus.CONFIRMED)
    val confirmed = reviewed.copy(status = SightingStatus.CONFIRMED)

    assertTrue(repository.reportSighting(confirmed.copy(seenAtMillis = 5L)).isFailure)
    assertTrue(repository.reportSighting(pending.copy(alertId = "alert-2")).isFailure)
    assertTrue(repository.reportSighting(pending.copy(alertId = null)).isFailure)
    assertEquals(listOf(confirmed, pending, unlinked), repository.reportedSightings)

    // Still allowed: editing a pending sighting, and linking one that had no alert
    val edited = pending.copy(seenAtMillis = 5L)
    val linked = unlinked.copy(alertId = "alert-2")
    assertTrue(repository.reportSighting(edited).isSuccess)
    assertTrue(repository.reportSighting(linked).isSuccess)
    assertEquals(listOf(confirmed, edited, linked), repository.reportedSightings)
  }

  /** Collects [FakeSightingRepository.observeSightingsForAlert] until the test ends. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private fun TestScope.collectSightingsOf(alertId: String): List<Result<List<Sighting>>> {
    val emissions = mutableListOf<Result<List<Sighting>>>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      repository.observeSightingsForAlert(alertId).toList(emissions)
    }
    return emissions
  }

  /** Collects [FakeSightingRepository.observeSightingsByReporter] until the test ends. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private fun TestScope.collectSightingsBy(reporterId: String): List<Result<List<Sighting>>> {
    val emissions = mutableListOf<Result<List<Sighting>>>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      repository.observeSightingsByReporter(reporterId).toList(emissions)
    }
    return emissions
  }

  private fun sighting(
      id: String,
      alertId: String? = "alert-1",
      seenAtMillis: Long = 1L,
      reporterId: String = "passerby-1",
  ) =
      Sighting(
          id = id,
          reporterId = reporterId,
          location = Location(latitude = 46.5197, longitude = 6.6323),
          seenAtMillis = seenAtMillis,
          species = Species.DOG,
          alertId = alertId,
      )
}
