// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import androidx.lifecycle.ViewModel
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.buildAlertLink
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.distanceKm
import com.android.spotted.model.fakes.FakeAddressRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeLocationRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.formatDistance
import com.android.spotted.model.location.LocationException
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class OtherViewModel : ViewModel()

/** Mid-June 2026, far from New Year in any time zone. */
private val MID_2026 = Instant.parse("2026-06-15T12:00:00Z").toEpochMilli()

@OptIn(ExperimentalCoroutinesApi::class)
class AlertDetailViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private lateinit var alertRepository: FakeAlertRepository

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    alertRepository = FakeAlertRepository()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun prepareShare_validAlert_returnsTextWithLink() {
    val viewModel = AlertDetailViewModel(alertRepository)
    val alert =
        alert("alert-477")
            .copy(
                petName = "Milo",
                lastKnownLocation = Location(latitude = 46.5070, longitude = 6.6270),
            )

    val text = viewModel.prepareShare(alert).getOrThrow()

    assertEquals(
        "Milo is missing near 46.5070, 6.6270. Have you seen them? " +
            buildAlertLink(alert.id).getOrThrow(),
        text,
    )
    assertNull(viewModel.uiState.value.shareErrorMessage)
  }

  @Test
  fun prepareShare_withNamedPlace_usesThePlaceInsteadOfCoordinates() =
      runTest(testDispatcher) {
        val alert = alert("alert-477").copy(petName = "Milo")
        alertRepository.publishAlert(alert)
        val viewModel =
            AlertDetailViewModel(
                alertRepository,
                addressRepository = FakeAddressRepository(name = "Ouchy, Lausanne"),
            )

        viewModel.loadAlert(alert.id)
        advanceUntilIdle()
        val text = viewModel.prepareShare(alert).getOrThrow()

        assertTrue(text.startsWith("Milo is missing near Ouchy, Lausanne."))
        assertTrue(text.endsWith(buildAlertLink(alert.id).getOrThrow()))
      }

  @Test
  fun prepareShare_afterFailure_successClearsTheShareError() {
    val viewModel = AlertDetailViewModel(alertRepository)

    assertTrue(viewModel.prepareShare(alert("invalid/alert")).isFailure)
    assertEquals(AlertDetailViewModel.SHARE_FAILED, viewModel.uiState.value.shareErrorMessage)

    assertTrue(viewModel.prepareShare(alert("alert-477")).isSuccess)
    assertNull(viewModel.uiState.value.shareErrorMessage)
  }

  @Test
  fun prepareShare_invalidAlertId_setsShareErrorWithoutThrowing() {
    val viewModel = AlertDetailViewModel(alertRepository)

    val result = viewModel.prepareShare(alert("invalid/alert"))

    assertTrue(result.isFailure)
    assertEquals(
        AlertDetailViewModel.SHARE_FAILED,
        viewModel.uiState.value.shareErrorMessage,
    )
  }

  @Test
  fun loadAlert_open_exposesAlertDetails() =
      runTest(testDispatcher) {
        val expectedAlert =
            Alert(
                id = "alert-1",
                petId = "pet-1",
                ownerId = "owner-1",
                lastKnownLocation = Location(latitude = 46.2, longitude = 6.1),
                lostAtMillis = 1_700_000_000_000L,
                status = AlertStatus.OPEN,
                petName = "Luna",
                petSpecies = Species.CAT,
                petPhotoUrls = listOf("https://example.com/luna.jpg"),
                petAllergies = listOf("chicken"),
                petBehaviors = setOf(Behavior.FEARFUL_OF_STRANGERS),
            )
        alertRepository.publishAlert(expectedAlert)
        val viewModel = AlertDetailViewModel(alertRepository)

        viewModel.loadAlert(expectedAlert.id)

        assertTrue(viewModel.uiState.value.isLoading)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(expectedAlert, state.alert)
        assertFalse(state.isLoading)
        assertFalse(state.notFound)
        assertNull(state.errorMessage)
      }

  @Test
  fun loadAlert_closed_exposesClosedStatus() =
      runTest(testDispatcher) {
        val closedAlert =
            alert("alert-closed").copy(status = AlertStatus.CLOSED, closedAtMillis = 2L)
        alertRepository.publishAlert(closedAlert)
        val viewModel = AlertDetailViewModel(alertRepository)

        viewModel.loadAlert(closedAlert.id)
        advanceUntilIdle()

        assertEquals(AlertStatus.CLOSED, viewModel.uiState.value.alert?.status)
        assertEquals(2L, viewModel.uiState.value.alert?.closedAtMillis)
      }

  @Test
  fun loadAlert_notFound_setsNotFoundWithoutError() =
      runTest(testDispatcher) {
        val viewModel = AlertDetailViewModel(alertRepository)

        viewModel.loadAlert("missing")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.alert)
        assertFalse(state.isLoading)
        assertTrue(state.notFound)
        assertNull(state.errorMessage)
      }

  @Test
  fun loadAlert_failure_setsErrorAndDoesNotMarkNotFound() =
      runTest(testDispatcher) {
        alertRepository.failure = IllegalStateException("offline")
        val viewModel = AlertDetailViewModel(alertRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.alert)
        assertFalse(state.isLoading)
        assertFalse(state.notFound)
        assertEquals(AlertDetailViewModel.LOAD_FAILED, state.errorMessage)
      }

  @Test
  fun loadAlert_failureWithoutMessage_usesFallbackError() =
      runTest(testDispatcher) {
        alertRepository.failure = IllegalStateException()
        val viewModel = AlertDetailViewModel(alertRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals(AlertDetailViewModel.LOAD_FAILED, viewModel.uiState.value.errorMessage)
      }

  @Test
  fun loadAlert_computesTheAgeFromTheBirthYearCopiedOnTheAlert() =
      runTest(testDispatcher) {
        alertRepository.publishAlert(alert("born-2021").copy(petBirthYear = 2021))
        alertRepository.publishAlert(alert("no-year"))
        val viewModel = AlertDetailViewModel(alertRepository, now = { MID_2026 })

        viewModel.loadAlert("born-2021")
        advanceUntilIdle()
        assertEquals(5, viewModel.uiState.value.ageYears)

        // An older alert, saved before the birth year was copied, shows no age
        viewModel.loadAlert("no-year")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.ageYears)
      }

  @Test
  fun loadAlert_failureAfterASuccess_doesNotKeepThePreviousAge() =
      runTest(testDispatcher) {
        alertRepository.publishAlert(alert("born-2021").copy(petBirthYear = 2021))
        val viewModel = AlertDetailViewModel(alertRepository, now = { MID_2026 })
        viewModel.loadAlert("born-2021")
        advanceUntilIdle()

        alertRepository.failure = IllegalStateException("offline")
        viewModel.loadAlert("born-2021")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.alert)
        assertNull(viewModel.uiState.value.ageYears)
      }

  @Test
  fun loadAlert_secondRequest_cancelsPendingFirstRequest() =
      runTest(testDispatcher) {
        val firstRequestStarted = CompletableDeferred<Unit>()
        val pendingFirstResult = CompletableDeferred<Result<Alert?>>()
        val firstAlert = alert(id = "first")
        val secondAlert = alert(id = "second")
        val repository =
            object : AlertRepository by alertRepository {
              override suspend fun getAlertById(id: String): Result<Alert?> =
                  if (id == firstAlert.id) {
                    firstRequestStarted.complete(Unit)
                    pendingFirstResult.await()
                  } else {
                    Result.success(secondAlert)
                  }
            }
        val viewModel = AlertDetailViewModel(repository)

        viewModel.loadAlert(firstAlert.id)
        runCurrent()
        assertTrue(firstRequestStarted.isCompleted)

        viewModel.loadAlert(secondAlert.id)
        advanceUntilIdle()
        pendingFirstResult.complete(Result.success(firstAlert))
        advanceUntilIdle()

        assertEquals(secondAlert, viewModel.uiState.value.alert)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
      }

  // ===================== Distance to the alert =====================

  private val alertLocation = Location(latitude = 46.2, longitude = 6.1)
  private val device = Location(latitude = 46.2054, longitude = 6.1) // About 600 m away
  private val home = Location(latitude = 46.22, longitude = 6.1)

  private val authRepository = FakeAuthRepository()
  private val userRepository = FakeUserRepository()

  /** Signs a user in and saves their profile, with [homeLocation] as the home pin. */
  private fun signInWithHome(homeLocation: Location?, homeArea: String = "") = runBlocking {
    val user = authRepository.signInWithGoogle("token").getOrThrow()
    userRepository.saveUser(
        UserProfile(
            uid = user.uid,
            name = "Alice",
            email = user.email,
            homeArea = homeArea,
            homeLocation = homeLocation,
        )
    )
  }

  private fun viewModelWithLocation(
      locationRepository: FakeLocationRepository,
      addressRepository: FakeAddressRepository? = null,
  ) =
      AlertDetailViewModel(
          alertRepository = alertRepository,
          locationRepository = locationRepository,
          authRepository = authRepository,
          userRepository = userRepository,
          addressRepository = addressRepository,
      )

  @Test
  fun distance_isMeasuredFromTheDevicePosition() =
      runTest(testDispatcher) {
        signInWithHome(home)
        alertRepository.publishAlert(alert("alert-1"))
        val viewModel = viewModelWithLocation(FakeLocationRepository(location = device))

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals(
            formatDistance(device.distanceKm(alertLocation)),
            viewModel.uiState.value.distanceText,
        )
      }

  @Test
  fun distance_permissionDenied_isMeasuredFromTheHomePin() =
      runTest(testDispatcher) {
        signInWithHome(home)
        alertRepository.publishAlert(alert("alert-1"))
        val locationRepository =
            FakeLocationRepository().apply { failure = LocationException.PermissionDenied() }
        val viewModel = viewModelWithLocation(locationRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals(
            formatDistance(home.distanceKm(alertLocation)),
            viewModel.uiState.value.distanceText,
        )
      }

  @Test
  fun distance_noFix_isMeasuredFromTheHomeArea_whenThereIsNoPin() =
      runTest(testDispatcher) {
        signInWithHome(homeLocation = null, homeArea = "Plainpalais, Geneva")
        alertRepository.publishAlert(alert("alert-1"))
        val locationRepository =
            FakeLocationRepository().apply { failure = LocationException.Unavailable() }
        val viewModel =
            viewModelWithLocation(locationRepository, FakeAddressRepository(location = home))

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals(
            formatDistance(home.distanceKm(alertLocation)),
            viewModel.uiState.value.distanceText,
        )
      }

  @Test
  fun distance_noPositionAndNoHome_showsTheAlertWithoutDistance() =
      runTest(testDispatcher) {
        signInWithHome(homeLocation = null)
        val expectedAlert = alert("alert-1")
        alertRepository.publishAlert(expectedAlert)
        val locationRepository =
            FakeLocationRepository().apply { failure = LocationException.Unavailable() }
        val viewModel = viewModelWithLocation(locationRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(expectedAlert, state.alert)
        assertNull(state.distanceText)
        assertNull(state.errorMessage)
      }

  /** Loads "alert-1" and returns the distance shown. */
  private fun TestScope.distanceShownBy(viewModel: AlertDetailViewModel): String? {
    runBlocking { alertRepository.publishAlert(alert("alert-1")) }
    viewModel.loadAlert("alert-1")
    advanceUntilIdle()
    return viewModel.uiState.value.distanceText
  }

  private fun noFix() = FakeLocationRepository().apply { failure = LocationException.Unavailable() }

  @Test
  fun distance_withoutLocationRepository_isMeasuredFromTheHomePin() =
      runTest(testDispatcher) {
        signInWithHome(home)
        val viewModel =
            AlertDetailViewModel(
                alertRepository = alertRepository,
                authRepository = authRepository,
                userRepository = userRepository,
            )

        assertEquals(formatDistance(home.distanceKm(alertLocation)), distanceShownBy(viewModel))
      }

  @Test
  fun distance_noFixAndNotSignedIn_isNotShown() =
      runTest(testDispatcher) { assertNull(distanceShownBy(viewModelWithLocation(noFix()))) }

  @Test
  fun distance_noFixAndNoUserRepositories_isNotShown() =
      runTest(testDispatcher) {
        signInWithHome(home)
        val viewModel =
            AlertDetailViewModel(alertRepository = alertRepository, locationRepository = noFix())

        assertNull(distanceShownBy(viewModel))
      }

  @Test
  fun distance_noFixAndNoUserRepository_isNotShown() =
      runTest(testDispatcher) {
        signInWithHome(home)
        val viewModel =
            AlertDetailViewModel(
                alertRepository = alertRepository,
                locationRepository = noFix(),
                authRepository = authRepository,
            )

        assertNull(distanceShownBy(viewModel))
      }

  @Test
  fun distance_noFixAndProfileNotFound_isNotShown() =
      runTest(testDispatcher) {
        signInWithHome(home)
        userRepository.failure = Exception("offline")

        assertNull(distanceShownBy(viewModelWithLocation(noFix())))
      }

  @Test
  fun distance_noFixAndNoAddressRepository_isNotShown_whenThereIsNoPin() =
      runTest(testDispatcher) {
        signInWithHome(homeLocation = null, homeArea = "Plainpalais, Geneva")

        assertNull(distanceShownBy(viewModelWithLocation(noFix())))
      }

  @Test
  fun distance_noFixAndHomeAreaNotFound_isNotShown() =
      runTest(testDispatcher) {
        signInWithHome(homeLocation = null, homeArea = "Nowhere")
        val addressRepository =
            FakeAddressRepository().apply { failure = NoSuchElementException("unknown place") }

        assertNull(distanceShownBy(viewModelWithLocation(noFix(), addressRepository)))
      }

  @Test
  fun placeName_isWhereThePetWasLastSeen() =
      runTest(testDispatcher) {
        alertRepository.publishAlert(alert("alert-1"))
        val viewModel =
            AlertDetailViewModel(alertRepository, addressRepository = FakeAddressRepository())

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals("Ouchy, Lausanne", viewModel.uiState.value.placeName)
      }

  @Test
  fun placeName_whenThePlaceCantBeNamed_isNull() =
      runTest(testDispatcher) {
        alertRepository.publishAlert(alert("alert-1"))
        val addressRepository =
            FakeAddressRepository().apply { failure = NoSuchElementException("no name") }
        val viewModel = AlertDetailViewModel(alertRepository, addressRepository = addressRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.placeName)
        assertEquals("alert-1", viewModel.uiState.value.alert?.id)
      }

  @Test
  fun factory_createUnsupportedClass_throwsIllegalArgumentException() {
    assertThrows(IllegalArgumentException::class.java) {
      AlertDetailViewModel.Factory.create(OtherViewModel::class.java)
    }
  }

  // ===================== Own alert =====================

  @Test
  fun ownAlert_cannotGetASightingFromItsOwner() =
      runTest(testDispatcher) {
        val owner = authRepository.signInWithGoogle("token").getOrThrow()
        alertRepository.publishAlert(alert("alert-1").copy(ownerId = owner.uid))
        val viewModel = AlertDetailViewModel(alertRepository, authRepository = authRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isOwnAlert)
        assertFalse(viewModel.uiState.value.canReportSighting)
      }

  @Test
  fun someoneElsesOpenAlert_canGetASighting_butNotOnceClosed() =
      runTest(testDispatcher) {
        authRepository.signInWithGoogle("token")
        alertRepository.publishAlert(alert("alert-1"))
        alertRepository.publishAlert(
            alert("alert-2").copy(status = AlertStatus.CLOSED, closedAtMillis = 2L)
        )
        val viewModel = AlertDetailViewModel(alertRepository, authRepository = authRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isOwnAlert)
        assertTrue(viewModel.uiState.value.canReportSighting)

        viewModel.loadAlert("alert-2")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canReportSighting)
      }

  @Test
  fun loadAlert_showsPublicSightingsNewestFirst() =
      runTest(testDispatcher) {
        val sightingRepository = FakeSightingRepository()
        alertRepository.publishAlert(alert("alert-1"))
        val old = sighting("old", seenAtMillis = 1_000L)
        val recent = sighting("recent", seenAtMillis = 2_000L)
        val confirmed = sighting("confirmed", seenAtMillis = 500L, SightingStatus.CONFIRMED)
        listOf(
                old,
                recent,
                confirmed,
                sighting("dismissed", 3_000L, SightingStatus.DISMISSED),
                sighting("hidden", 4_000L, SightingStatus.VOTED_FALSE),
            )
            .forEach { sightingRepository.reportSighting(it) }
        val viewModel =
            AlertDetailViewModel(alertRepository, sightingRepository = sightingRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        // Dismissed and hidden sightings are only for the owner
        assertEquals(listOf(recent, old, confirmed), viewModel.uiState.value.sightings)
        assertNull(viewModel.uiState.value.sightingsErrorMessage)
      }

  @Test
  fun loadAlert_sightingsReadFails_keepsTheAlertAndShowsTheError() =
      runTest(testDispatcher) {
        val sightingRepository =
            FakeSightingRepository().apply { queryFailure = IllegalStateException("offline") }
        alertRepository.publishAlert(alert("alert-1"))
        val viewModel =
            AlertDetailViewModel(alertRepository, sightingRepository = sightingRepository)

        viewModel.loadAlert("alert-1")
        advanceUntilIdle()

        assertEquals("alert-1", viewModel.uiState.value.alert?.id)
        assertTrue(viewModel.uiState.value.sightings.isEmpty())
        assertEquals(
            AlertDetailViewModel.SIGHTINGS_LOAD_FAILED,
            viewModel.uiState.value.sightingsErrorMessage,
        )
      }

  private fun sighting(
      id: String,
      seenAtMillis: Long,
      status: SightingStatus = SightingStatus.PENDING,
  ) =
      Sighting(
          id = id,
          reporterId = "reporter-$id",
          location = Location(latitude = 46.21, longitude = 6.11),
          seenAtMillis = seenAtMillis,
          species = Species.CAT,
          alertId = "alert-1",
          status = status,
      )

  private fun alert(id: String) =
      Alert(
          id = id,
          petId = "pet-$id",
          ownerId = "owner-1",
          lastKnownLocation = Location(latitude = 46.2, longitude = 6.1),
          lostAtMillis = 1_700_000_000_000L,
          petName = "Luna",
          petSpecies = Species.CAT,
      )
}
