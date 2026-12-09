// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.location.AddressSuggestion
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.sighting.estimateLikelyArea
import kotlinx.coroutines.CompletableDeferred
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

/** Alert detail's likely area and the place name of each sighting (#591). */
@OptIn(ExperimentalCoroutinesApi::class)
class AlertDetailLikelyAreaTest {
  private val testDispatcher = StandardTestDispatcher()
  private val alertRepository = FakeAlertRepository()
  private val sightingRepository = FakeSightingRepository()
  private val addresses = PlacesByLocation()
  private lateinit var viewModel: AlertDetailViewModel

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    viewModel =
        AlertDetailViewModel(
            alertRepository,
            addressRepository = addresses,
            now = { NOW },
            sightingRepository = sightingRepository,
        )
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private suspend fun publish(vararg sightings: Sighting) {
    alertRepository.publishAlert(ALERT)
    sightings.forEach { sightingRepository.reportSighting(it) }
  }

  @Test
  fun theLikelyArea_comesFromTheConfirmedSightingsOnly() =
      runTest(testDispatcher) {
        val confirmed = sighting("c", VEYRIER, status = SightingStatus.CONFIRMED)
        publish(
            confirmed,
            sighting("pending", PESCHIER),
            sighting("hidden", FAR_AWAY, status = SightingStatus.VOTED_FALSE),
        )

        viewModel.loadAlert(ALERT.id)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(estimateLikelyArea(listOf(confirmed), Species.CAT, NOW), state.likelyArea)
        assertNotNull(state.likelyArea)
        assertEquals(1, state.confirmedSightingCount)
      }

  @Test
  fun withoutAConfirmedSighting_thereIsNoLikelyArea() =
      runTest(testDispatcher) {
        publish(sighting("pending", PESCHIER))

        viewModel.loadAlert(ALERT.id)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.likelyArea)
        assertEquals(1, viewModel.uiState.value.sightings.size)
      }

  @Test
  fun eachSighting_isNamedAfterItsOwnPlace_newestFirst() =
      runTest(testDispatcher) {
        publish(
            sighting("old", PESCHIER, seenAtMillis = NOW - HOUR),
            sighting("new", VEYRIER, seenAtMillis = NOW - MINUTE),
        )

        viewModel.loadAlert(ALERT.id)
        advanceUntilIdle()

        assertEquals(
            mapOf("new" to "Veyrier", "old" to "Peschier"),
            viewModel.uiState.value.sightingPlaces,
        )
        // The rows at the top are named first; the alert's own place is named apart
        assertEquals(listOf(VEYRIER, PESCHIER), addresses.asked - ALERT.lastKnownLocation)
      }

  @Test
  fun aPlaceThatCantBeNamed_isLeftOut_andTheOthersAreStillNamed() =
      runTest(testDispatcher) {
        addresses.failing += VEYRIER
        publish(sighting("unnamed", VEYRIER), sighting("named", PESCHIER, NOW - HOUR))

        viewModel.loadAlert(ALERT.id)
        advanceUntilIdle()

        assertEquals(mapOf("named" to "Peschier"), viewModel.uiState.value.sightingPlaces)
        assertNull(viewModel.uiState.value.sightingsErrorMessage)
      }

  @Test
  fun aSlowPlaceLookup_doesNotHoldBackTheSightingsNorTheArea() =
      runTest(testDispatcher) {
        val stalled = CompletableDeferred<Unit>()
        addresses.waitBefore[VEYRIER] = stalled
        publish(sighting("c", VEYRIER, status = SightingStatus.CONFIRMED))

        viewModel.loadAlert(ALERT.id)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.sightings.size)
        assertNotNull(viewModel.uiState.value.likelyArea)
        assertTrue(viewModel.uiState.value.sightingPlaces.isEmpty())

        stalled.complete(Unit)
        advanceUntilIdle()
        assertEquals(mapOf("c" to "Veyrier"), viewModel.uiState.value.sightingPlaces)
      }

  @Test
  fun openingAnotherAlert_dropsTheFirstOnesPlacesAndArea_evenIfALookupEndsLater() =
      runTest(testDispatcher) {
        val stalled = CompletableDeferred<Unit>()
        addresses.waitBefore[VEYRIER] = stalled
        publish(sighting("c", VEYRIER, status = SightingStatus.CONFIRMED))
        alertRepository.publishAlert(ALERT.copy(id = "alert-2", petId = "pet-2"))
        viewModel.loadAlert(ALERT.id)
        advanceUntilIdle()

        viewModel.loadAlert("alert-2")
        stalled.complete(Unit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("alert-2", state.alert?.id)
        assertNull(state.likelyArea)
        assertTrue(state.sightingPlaces.isEmpty())
      }

  /**
   * Names each position after [NAMES]; fails for [failing], and waits for [waitBefore] before
   * answering. [asked] records every position, in order.
   */
  private class PlacesByLocation : AddressRepository {
    val failing = mutableSetOf<Location>()
    val waitBefore = mutableMapOf<Location, CompletableDeferred<Unit>>()
    val asked = mutableListOf<Location>()

    override suspend fun areaName(location: Location): Result<String> {
      asked += location
      waitBefore[location]?.await()
      if (location in failing) return Result.failure(IllegalStateException("no address"))
      return Result.success(NAMES[location] ?: "Ouchy, Lausanne")
    }

    override suspend fun streetName(location: Location): Result<String> =
        Result.failure(UnsupportedOperationException())

    override suspend fun locate(area: String): Result<Location> =
        Result.failure(UnsupportedOperationException())

    override suspend fun suggest(query: String, near: Location?) =
        Result.success(emptyList<AddressSuggestion>())
  }

  private fun sighting(
      id: String,
      location: Location,
      seenAtMillis: Long = NOW - MINUTE,
      status: SightingStatus = SightingStatus.PENDING,
  ) =
      Sighting(
          id,
          "reporter-$id",
          location,
          seenAtMillis,
          Species.CAT,
          alertId = ALERT.id,
          status = status,
      )

  private companion object {
    const val MINUTE = 60_000L
    const val HOUR = 60 * MINUTE
    const val NOW = 1_800_000_000_000L
    val VEYRIER = Location(46.1820, 6.1650)
    val PESCHIER = Location(46.1890, 6.1580)
    val FAR_AWAY = Location(47.3769, 8.5417)
    val NAMES = mapOf(VEYRIER to "Veyrier", PESCHIER to "Peschier")
    val ALERT =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            ownerId = "owner-1",
            lastKnownLocation = Location(46.1850, 6.1600),
            lostAtMillis = NOW - 2 * HOUR,
            petName = "Milo",
            petSpecies = Species.CAT,
        )
  }
}
