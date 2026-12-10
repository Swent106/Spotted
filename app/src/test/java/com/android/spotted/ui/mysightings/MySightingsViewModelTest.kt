// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.mysightings

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAddressRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MySightingsViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private lateinit var auth: FakeAuthRepository
  private lateinit var sightings: FakeSightingRepository
  private lateinit var alerts: FakeAlertRepository
  private lateinit var addresses: FakeAddressRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    auth = FakeAuthRepository()
    sightings = FakeSightingRepository()
    alerts = FakeAlertRepository()
    addresses = FakeAddressRepository(name = "Plainpalais, Geneva")
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private suspend fun signIn(): String = auth.signInWithGoogle("token").getOrThrow().uid

  private fun viewModel(
      alertRepository: AlertRepository = alerts,
      addressRepository: AddressRepository = addresses,
  ) = MySightingsViewModel(auth, sightings, alertRepository, addressRepository)

  @Test
  fun signedOut_stateIsEmpty() =
      runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.isEmpty)
        assertTrue(vm.uiState.value.sightings.isEmpty())
      }

  @Test
  fun listsMineNewestFirst_withPetPlaceAndStatus() =
      runTest(dispatcher) {
        val uid = signIn()
        sightings.signedInUserId = uid
        alerts.publishAlert(alert("open", "Milo", AlertStatus.OPEN))

        sightings.reportSighting(sighting("older", uid, "open", 10L, SightingStatus.PENDING))
        sightings.reportSighting(sighting("newer", uid, "open", 20L, SightingStatus.CONFIRMED))
        sightings.reportSighting(sighting("other", "someone-else", "open", 30L))
        val vm = viewModel()
        advanceUntilIdle()

        val rows = vm.uiState.value.sightings
        assertEquals(listOf("newer", "older"), rows.map { it.id })
        assertTrue(rows.all { it.petName == "Milo" })
        assertTrue(rows.all { it.place == "Plainpalais, Geneva" })
        assertEquals(SightingStatus.CONFIRMED, rows[0].status)
        assertEquals(SightingStatus.PENDING, rows[1].status)
        assertTrue(vm.uiState.value.sightings[0].isAlertOpen)
      }

  @Test
  fun rowKeepsTheSightingPhoto() =
      runTest(dispatcher) {
        val uid = signIn()
        sightings.signedInUserId = uid
        val url = "https://photos.test/milo.jpg"
        sightings.reportSighting(sighting("s1", uid, null, 10L).copy(photoUrl = url))
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(url, vm.uiState.value.sightings.single().photoUrl)
      }

  @Test
  fun keepsEverySightingStatus() =
      runTest(dispatcher) {
        val uid = signIn()
        SightingStatus.entries.forEachIndexed { index, status ->
          sightings.reportSighting(sighting("s-$index", uid, null, index.toLong(), status))
        }

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(
            SightingStatus.entries.toSet(),
            vm.uiState.value.sightings.map { it.status }.toSet(),
        )
      }

  @Test
  fun emptyAndErrorStates() =
      runTest(dispatcher) {
        val uid = signIn()
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isEmpty)

        sightings.emitObservationFailure(IllegalStateException("offline"))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(MySightingsViewModel.LOAD_FAILED, vm.uiState.value.errorMessage)
      }

  @Test
  fun openAlertCanNavigate_butClosedAlertCannot() =
      runTest(dispatcher) {
        val uid = signIn()
        alerts.publishAlert(alert("open", "Milo", AlertStatus.OPEN))
        alerts.publishAlert(alert("closed", "Luna", AlertStatus.CLOSED))
        sightings.reportSighting(sighting("open-sighting", uid, "open", 2L))
        sightings.reportSighting(sighting("closed-sighting", uid, "closed", 1L))
        val vm = viewModel()
        advanceUntilIdle()

        vm.open("open-sighting")
        advanceUntilIdle()
        assertEquals("open", vm.uiState.value.destinationAlertId)

        vm.onNavigated()
        assertNull(vm.uiState.value.destinationAlertId)

        vm.open("closed-sighting")
        advanceUntilIdle()
        assertNull(vm.uiState.value.destinationAlertId)
      }

  @Test
  fun aSightingWithoutAlertCannotNavigate() =
      runTest(dispatcher) {
        val uid = signIn()
        sightings.reportSighting(sighting("standalone", uid, null, 1L))
        val vm = viewModel()
        advanceUntilIdle()

        vm.open("standalone")
        advanceUntilIdle()
        assertNull(vm.uiState.value.destinationAlertId)
      }

  @Test
  fun addressFailure_fallsBackToCoordinates() =
      runTest(dispatcher) {
        val uid = signIn()
        addresses.failure = IllegalStateException("offline")
        sightings.reportSighting(sighting("coordinate-row", uid, null, 1L))

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(
            "46.2044, 6.1432",
            vm.uiState.value.sightings.single().place,
        )
      }

  @Test
  fun addressFailureIsRetriedOnLaterSnapshot() =
      runTest(dispatcher) {
        val uid = signIn()
        addresses.failure = IllegalStateException("offline")
        sightings.reportSighting(sighting("first", uid, null, 1L))

        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("46.2044, 6.1432", vm.uiState.value.sightings.single().place)

        addresses.failure = null
        sightings.reportSighting(sighting("second", uid, null, 2L))
        advanceUntilIdle()

        assertEquals(
            listOf("Plainpalais, Geneva", "Plainpalais, Geneva"),
            vm.uiState.value.sightings.map { it.place },
        )
      }

  @Test
  fun newerSnapshotCancelsOldRowsLookup() =
      runTest(dispatcher) {
        val uid = signIn()
        val slowPlace = Location(47.0000, 7.0000)
        val fastPlace = Location(46.2044, 6.1432)
        val controllableAddresses =
            ControllableAddressRepository(addresses).apply { slowLocations += slowPlace }

        sightings.reportSighting(
            sighting("old", uid, null, 10L, location = slowPlace),
        )
        val vm = viewModel(addressRepository = controllableAddresses)
        runCurrent()

        sightings.reportSighting(
            sighting("new", uid, null, 20L, location = fastPlace),
        )
        advanceUntilIdle()

        assertEquals(listOf("new", "old"), vm.uiState.value.sightings.map { it.id })
      }

  @Test
  fun snapshotLookupsAreDeduplicated() =
      runTest(dispatcher) {
        val uid = signIn()
        val countingAlerts = CountingAlertRepository(alerts)
        val countingAddresses = ControllableAddressRepository(addresses)
        alerts.publishAlert(alert("open-1", "Milo", AlertStatus.OPEN))
        alerts.publishAlert(alert("open-2", "Luna", AlertStatus.OPEN))
        repeat(10) { index ->
          val alertId = if (index % 2 == 0) "open-1" else "open-2"
          sightings.reportSighting(
              sighting("s-$index", uid, alertId, index.toLong()),
          )
        }

        val vm =
            viewModel(
                alertRepository = countingAlerts,
                addressRepository = countingAddresses,
            )
        advanceUntilIdle()

        assertEquals(2, countingAlerts.lookups)
        assertEquals(1, countingAddresses.lookups)
      }

  @Test
  fun alertLookupFailure_keepsTheSightingWithoutPetName() =
      runTest(dispatcher) {
        val uid = signIn()
        sightings.reportSighting(sighting("alert-row", uid, "missing-alert", 1L))
        alerts.failure = IllegalStateException("offline")

        val vm = viewModel()
        advanceUntilIdle()

        val row = vm.uiState.value.sightings.single()
        assertEquals("alert-row", row.id)
        assertNull(row.petName)
        assertFalse(row.isAlertOpen)
      }

  @Test
  fun sightingsSeenAfterTheAlertClosed_areMarkedSeenAfterFound() =
      runTest(dispatcher) {
        val uid = signIn()
        sightings.signedInUserId = uid
        alerts.publishAlert(alert("closed", "Milo", AlertStatus.CLOSED).copy(closedAtMillis = 100L))
        alerts.publishAlert(alert("open", "Rex", AlertStatus.OPEN))
        sightings.reportSighting(sighting("before", uid, "closed", 50L))
        sightings.reportSighting(sighting("atClose", uid, "closed", 100L))
        sightings.reportSighting(sighting("after", uid, "closed", 150L))
        sightings.reportSighting(sighting("onOpen", uid, "open", 200L))

        val vm = viewModel()
        advanceUntilIdle()

        val afterFound = vm.uiState.value.sightings.associate { it.id to it.seenAfterFound }
        assertEquals(
            mapOf("before" to false, "atClose" to false, "after" to true, "onOpen" to false),
            afterFound,
        )
        val after = vm.uiState.value.sightings.single { it.id == "after" }
        assertEquals(SightingOutcome.AFTER_FOUND, after.outcome)
      }

  @Test
  fun aClosedAlertWithoutClosingTime_marksNothingAfterFound() =
      runTest(dispatcher) {
        // Alerts closed before closedAtMillis existed: no time to compare with, so not marked
        val uid = signIn()
        sightings.signedInUserId = uid
        alerts.publishAlert(alert("legacy", "Milo", AlertStatus.CLOSED))
        sightings.reportSighting(sighting("late", uid, "legacy", 10_000L))

        val vm = viewModel()
        advanceUntilIdle()

        val row = vm.uiState.value.sightings.single()
        assertFalse(row.seenAfterFound)
        assertEquals(SightingOutcome.NOT_CHECKED, row.outcome)
      }

  @Test
  fun anAlertClosedWhileTheListIsShown_marksTheLateSightingOnTheNextLoad() =
      runTest(dispatcher) {
        val uid = signIn()
        sightings.signedInUserId = uid
        // The owner's clock: the pet is found at 100, before this sighting says it was seen
        val ownerAlerts = FakeAlertRepository(now = { 100L })
        ownerAlerts.publishAlert(alert("a", "Milo", AlertStatus.OPEN))
        sightings.reportSighting(sighting("late", uid, "a", 500L))
        val vm = viewModel(alertRepository = ownerAlerts)
        advanceUntilIdle()
        assertEquals(SightingOutcome.WAITING, vm.uiState.value.sightings.single().outcome)

        ownerAlerts.closeAlert("a").getOrThrow()
        // Any change to the list reads the alerts again
        sightings.reportSighting(sighting("other", uid, null, 600L))
        advanceUntilIdle()

        val late = vm.uiState.value.sightings.single { it.id == "late" }
        assertEquals(SightingOutcome.AFTER_FOUND, late.outcome)
      }

  @Test
  fun openUnknownSighting_isIgnored() =
      runTest(dispatcher) {
        val uid = signIn()
        sightings.reportSighting(sighting("known", uid, null, 1L))
        val vm = viewModel()
        advanceUntilIdle()

        vm.open("unknown")
        advanceUntilIdle()

        assertNull(vm.uiState.value.destinationAlertId)
      }

  @Test
  fun openAlertLookupFailure_showsAnAlertError() =
      runTest(dispatcher) {
        val uid = signIn()
        alerts.publishAlert(alert("open", "Milo", AlertStatus.OPEN))
        sightings.reportSighting(sighting("open-sighting", uid, "open", 1L))
        val vm = viewModel()
        advanceUntilIdle()

        alerts.failure = IllegalStateException("offline")
        vm.open("open-sighting")
        advanceUntilIdle()

        assertEquals(MySightingsViewModel.ALERT_LOAD_FAILED, vm.uiState.value.errorMessage)
        assertNull(vm.uiState.value.destinationAlertId)
      }

  private fun alert(id: String, petName: String, status: AlertStatus) =
      Alert(
          id = id,
          petId = "pet-$id",
          ownerId = "owner",
          lastKnownLocation = PLACE,
          lostAtMillis = 1L,
          status = status,
          petName = petName,
          petSpecies = Species.CAT,
      )

  private fun sighting(
      id: String,
      reporterId: String,
      alertId: String?,
      seenAtMillis: Long,
      status: SightingStatus = SightingStatus.PENDING,
      location: Location = PLACE,
  ) =
      Sighting(
          id = id,
          reporterId = reporterId,
          location = location,
          seenAtMillis = seenAtMillis,
          species = Species.CAT,
          alertId = alertId,
          status = status,
      )

  private class CountingAlertRepository(
      private val delegate: FakeAlertRepository,
  ) : AlertRepository by delegate {
    var lookups = 0

    override suspend fun getAlertById(id: String): Result<Alert?> {
      lookups++
      return delegate.getAlertById(id)
    }
  }

  private class ControllableAddressRepository(
      private val delegate: AddressRepository,
  ) : AddressRepository by delegate {
    val slowLocations = mutableSetOf<Location>()
    var lookups = 0

    override suspend fun areaName(location: Location): Result<String> {
      lookups++
      if (location in slowLocations) delay(1_000)
      return delegate.areaName(location)
    }
  }

  private companion object {
    val PLACE = Location(latitude = 46.2044, longitude = 6.1432)
  }
}
