// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.sighting

import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeAnimalDetector
import com.android.spotted.model.fakes.FakeLocationRepository
import com.android.spotted.model.fakes.FakeNetworkMonitor
import com.android.spotted.model.fakes.FakePendingSightingRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.photo.AnimalDetection
import com.android.spotted.model.photo.AnimalDetector
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.SightingRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReportSightingViewModelTest {

  private val testDispatcher = UnconfinedTestDispatcher()
  private lateinit var sightingRepository: FakeSightingRepository
  private lateinit var photoRepository: FakePhotoRepository
  private lateinit var authRepository: FakeAuthRepository
  private lateinit var viewModel: ReportSightingViewModel

  private val fixedTimestamp = 123456789L

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(testDispatcher)
    sightingRepository = FakeSightingRepository()
    photoRepository = FakePhotoRepository()
    authRepository = FakeAuthRepository()

    // Sign in user by default for tests
    authRepository.signInWithGoogle("valid_token")

    viewModel =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            now = { fixedTimestamp },
        )
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun nearbyAlertOption_propertiesAndEquals() {
    val option1 = NearbyAlertOption("1", "Milo", Species.CAT, "http://photo.jpg")
    val option2 = NearbyAlertOption("1", "Milo", Species.CAT, "http://photo.jpg")

    assertEquals("1", option1.alertId)
    assertEquals("Milo", option1.petName)
    assertEquals("http://photo.jpg", option1.photoUrl)
    assertEquals(Species.CAT, option1.species)
    assertEquals(option1, option2)
  }

  @Test
  fun defaultConstructorParameters_workCorrectly() {
    val vm =
        ReportSightingViewModel(
            sightingRepository,
            photoRepository,
            authRepository = authRepository,
        )
    assertNotNull(vm)
  }

  @Test
  fun factory_executesFactory() = runTest {
    runCatching {
      val factoryVm = ReportSightingViewModel.Factory.create(ReportSightingViewModel::class.java)
      factoryVm.setSpecies(Species.CAT)
      factoryVm.setLocation(Location(46.5, 6.6))
      factoryVm.selectNoMatchingAlert()
      factoryVm.submitSighting()
    }
  }

  @Test
  fun loadCurrentLocation_success_updatesState() = runTest {
    val fakeLocationRepo = FakeLocationRepository(location = Location(46.52, 6.63))

    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            locationRepository = fakeLocationRepo,
            authRepository = authRepository,
        )

    vm.loadCurrentLocation()

    assertEquals(Location(46.52, 6.63), vm.uiState.value.location)
    assertEquals(ReportSightingViewModel.FROM_GPS, vm.uiState.value.locationAddress)
  }

  @Test
  fun loadCurrentLocation_failure_setsErrorMessage() = runTest {
    val fakeLocationRepo = FakeLocationRepository()
    fakeLocationRepo.failure = Exception("GPS disabled")

    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            locationRepository = fakeLocationRepo,
            authRepository = authRepository,
        )

    vm.loadCurrentLocation()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.LOCATION_UNAVAILABLE),
        vm.uiState.value.errorMessage,
    )
  }

  @Test
  fun loadCurrentLocation_failureWithoutMessage_setsDefaultErrorMessage() = runTest {
    val fakeLocationRepo = FakeLocationRepository()
    fakeLocationRepo.failure = Exception()

    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            locationRepository = fakeLocationRepo,
            authRepository = authRepository,
        )

    vm.loadCurrentLocation()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.LOCATION_UNAVAILABLE),
        vm.uiState.value.errorMessage,
    )
  }

  @Test
  fun loadCurrentLocation_withoutLocationRepository_leavesStateUnchanged() {
    viewModel.loadCurrentLocation()

    assertEquals(ReportSightingUiState(), viewModel.uiState.value)
  }

  @Test
  fun selectAlert_and_selectNoMatchingAlert_autoPrefillSpecies() {
    viewModel.selectNoMatchingAlert()
    assertEquals(Species.DOG, viewModel.uiState.value.selectedSpecies)

    viewModel.setSpecies(Species.CAT)
    viewModel.selectAlert("alert_1")
    assertEquals("alert_1", viewModel.uiState.value.selectedAlertId)
  }

  @Test
  fun submitSighting_unauthenticated_blocksSubmission() = runTest {
    authRepository.signOut()

    viewModel.setSpecies(Species.DOG)
    viewModel.setLocation(Location(46.5197, 6.6323))
    viewModel.selectNoMatchingAlert()

    viewModel.submitSighting()

    val state = viewModel.uiState.value
    assertFalse(state.submitted)
    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.NOT_SIGNED_IN),
        state.errorMessage,
    )
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun stateUpdates_workCorrectly() {
    viewModel.setSpecies(Species.CAT)
    assertEquals(Species.CAT, viewModel.uiState.value.selectedSpecies)

    val location = Location(46.5, 6.6)
    viewModel.setLocation(location, ReportSightingViewModel.FROM_GPS)
    assertEquals(location, viewModel.uiState.value.location)
    assertEquals(ReportSightingViewModel.FROM_GPS, viewModel.uiState.value.locationAddress)

    viewModel.setPhotoUri("content://media/photo.jpg")
    assertEquals("content://media/photo.jpg", viewModel.uiState.value.photoUri)

    viewModel.selectAlert("alert_1")
    assertEquals("alert_1", viewModel.uiState.value.selectedAlertId)
    assertFalse(viewModel.uiState.value.isNoMatchingAlertSelected)

    viewModel.selectNoMatchingAlert()
    assertNull(viewModel.uiState.value.selectedAlertId)
    assertTrue(viewModel.uiState.value.isNoMatchingAlertSelected)

    viewModel.clearErrorMessage()
    assertNull(viewModel.uiState.value.errorMessage)
  }

  @Test
  fun setDirection_normalizesDegrees() {
    viewModel.setDirection(-10)
    assertEquals(350, viewModel.uiState.value.direction)

    viewModel.setDirection(360)
    assertEquals(0, viewModel.uiState.value.direction)
  }

  @Test
  fun setDirection_nullClearsSelection() {
    viewModel.setDirection(45)

    viewModel.setDirection(null)

    assertNull(viewModel.uiState.value.direction)
  }

  @Test
  fun submitSighting_success_storesSightingAndSetsSubmittedFlag() = runTest {
    viewModel.setSpecies(Species.DOG)
    viewModel.setLocation(Location(46.5197, 6.6323))
    viewModel.setPhotoUri("content://media/dog.jpg")
    viewModel.selectNoMatchingAlert()

    assertTrue(viewModel.uiState.value.canSubmit)

    viewModel.submitSighting()

    val state = viewModel.uiState.value
    assertTrue("Submitted flag should be true", state.submitted)
    assertFalse("isSubmitting should be false", state.isSubmitting)
    assertNull("errorMessage should be null", state.errorMessage)

    assertEquals(1, sightingRepository.reportedSightings.size)
    val saved = sightingRepository.reportedSightings.first()
    assertEquals("fake_uid_from_token", saved.reporterId)
    assertEquals(fixedTimestamp, saved.seenAtMillis)
    assertEquals(Species.DOG, saved.species)
    assertNull(saved.alertId)
    assertNotNull("Photo URL should be saved from photo repository", saved.photoUrl)
    assertNull(saved.headingDegrees)
  }

  @Test
  fun submitSighting_savesTheTimestampUsedForPlausibilityCheck() = runTest {
    var nowCalls = 0
    val alertRepository = FakeAlertRepository().apply { publishAlert(alertOwnedBy("someone-else")) }
    val vm =
        ReportSightingViewModel(
                sightingRepository = sightingRepository,
                photoRepository = photoRepository,
                authRepository = authRepository,
                now = { (++nowCalls).toLong() },
                alertRepository = alertRepository,
            )
            .apply {
              setSpecies(Species.DOG)
              setLocation(ALERT_PLACE)
              selectAlert(ALERT_ID)
              setPhotoUri(PHOTO)
            }

    vm.submitSighting()

    assertTrue(vm.uiState.value.submitted)
    assertEquals(1, nowCalls)
    assertEquals(1L, sightingRepository.reportedSightings.single().seenAtMillis)
  }

  @Test
  fun submitSighting_savesSelectedDirection() = runTest {
    viewModel.setSpecies(Species.DOG)
    viewModel.setLocation(Location(46.5197, 6.6323))
    viewModel.selectNoMatchingAlert()
    viewModel.setPhotoUri(PHOTO)
    viewModel.setDirection(45)

    viewModel.submitSighting()

    assertEquals(45, sightingRepository.reportedSightings.single().headingDegrees)
  }

  @Test
  fun submitSighting_validationError_whenLocationMissing() = runTest {
    // Species set, but location is null
    viewModel.setSpecies(Species.DOG)
    viewModel.selectNoMatchingAlert()

    assertFalse(viewModel.uiState.value.canSubmit)

    viewModel.submitSighting()

    val state = viewModel.uiState.value
    assertFalse(state.submitted)
    assertNotNull(state.errorMessage)
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_photoUploadFailureWithNoMatchingAlert_keepsTheFormAndShowsAnError() = runTest {
    viewModel.setSpecies(Species.CAT)
    viewModel.setLocation(Location(46.5, 6.6))
    viewModel.setPhotoUri("content://media/cat.jpg")
    viewModel.selectNoMatchingAlert()

    photoRepository.failure = Exception("Upload failed")

    viewModel.submitSighting()

    val state = viewModel.uiState.value
    assertFalse(state.submitted)
    assertFalse(state.isSubmitting)
    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.PHOTO_UPLOAD_FAILED),
        state.errorMessage,
    )
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_photoUploadFailureWithAnAlert_sendsTheSightingWithoutPhoto() = runTest {
    val alertRepository = FakeAlertRepository().apply { publishAlert(alertOwnedBy("someone-else")) }
    val vm =
        ReportSightingViewModel(
                sightingRepository = sightingRepository,
                photoRepository = photoRepository,
                authRepository = authRepository,
                now = { 1L },
                alertRepository = alertRepository,
            )
            .apply {
              setSpecies(Species.DOG)
              setLocation(ALERT_PLACE)
              selectAlert(ALERT_ID)
              setPhotoUri(PHOTO)
            }
    photoRepository.failure = Exception("Upload failed")

    vm.submitSighting()

    assertTrue(vm.uiState.value.submitted)
    assertNull(sightingRepository.reportedSightings.single().photoUrl)
  }

  // #687: a refused photo is never sent, and the user is told why

  @Test
  fun submitSighting_withARefusedPhotoAndAnAlert_isNotSent_andSaysWhy() = runTest {
    val alertRepository = FakeAlertRepository().apply { publishAlert(alertOwnedBy("someone-else")) }
    val vm =
        ReportSightingViewModel(
                sightingRepository = sightingRepository,
                photoRepository = photoRepository,
                authRepository = authRepository,
                now = { 1L },
                alertRepository = alertRepository,
            )
            .apply {
              setSpecies(Species.DOG)
              setLocation(ALERT_PLACE)
              selectAlert(ALERT_ID)
              setPhotoUri(PHOTO)
            }
    photoRepository.failure = PhotoTooSmallException(PHOTO, 40, 40)

    vm.submitSighting()

    val state = vm.uiState.value
    assertFalse(state.submitted)
    assertFalse(state.isSubmitting)
    assertEquals(ReportSightingMessage.Resource(R.string.photo_too_small), state.errorMessage)
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_withARefusedPhotoAndNoAlert_showsTheReasonOfEachRefusal() = runTest {
    viewModel.setSpecies(Species.CAT)
    viewModel.setLocation(Location(46.5, 6.6))
    viewModel.setPhotoUri(PHOTO)
    viewModel.selectNoMatchingAlert()
    val refusals =
        mapOf(
            PhotoTooSmallException(PHOTO, 40, 40) to R.string.photo_too_small,
            PhotoTooNarrowException(PHOTO, 4000, 200) to R.string.photo_too_narrow,
            NotAnImageException(PHOTO) to R.string.photo_not_an_image,
        )

    refusals.forEach { (refusal, message) ->
      photoRepository.failure = refusal
      viewModel.submitSighting()

      assertEquals(ReportSightingMessage.Resource(message), viewModel.uiState.value.errorMessage)
    }
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_sightingReportFailure_setsErrorMessageAndPreservesForm() = runTest {
    viewModel.setSpecies(Species.DOG)
    viewModel.setLocation(Location(46.5, 6.6))
    viewModel.selectNoMatchingAlert()
    viewModel.setPhotoUri(PHOTO)

    sightingRepository.reportFailure = Exception("Database write error")

    viewModel.submitSighting()

    val state = viewModel.uiState.value
    assertFalse("submitted should be false", state.submitted)
    assertFalse("isSubmitting should be false", state.isSubmitting)
    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.REPORT_FAILED),
        state.errorMessage,
    )

    assertEquals(Species.DOG, state.selectedSpecies)
  }

  @Test
  fun submitSighting_unexpectedException_setsErrorMessage() = runTest {
    val throwingRepo =
        // Only getNewId differs from the fake
        object : SightingRepository by FakeSightingRepository() {
          override fun getNewId(): String = throw RuntimeException("Unexpected crash")
        }
    val vm =
        ReportSightingViewModel(
            sightingRepository = throwingRepo,
            photoRepository = photoRepository,
            authRepository = authRepository,
        )

    vm.setSpecies(Species.DOG)
    vm.setLocation(Location(46.5, 6.6))
    vm.selectNoMatchingAlert()
    vm.setPhotoUri(PHOTO)

    vm.submitSighting()

    val state = vm.uiState.value
    assertFalse(state.isSubmitting)
    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.UNEXPECTED_ERROR),
        state.errorMessage,
    )
  }

  @Test
  fun preselectAlert_listsTheAlertWithItsSpecies_soTheSightingCanBeSent() = runTest {
    val alertRepository = FakeAlertRepository()
    alertRepository.publishAlert(
        Alert(
            id = "alert-milo",
            petId = "pet-milo",
            ownerId = "owner",
            lastKnownLocation = Location(46.52, 6.63),
            lostAtMillis = 0L,
            petName = "Milo",
            petSpecies = Species.CAT,
        )
    )
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.preselectAlert("alert-milo")
    vm.setLocation(Location(46.52, 6.63))

    val state = vm.uiState.value
    assertEquals("alert-milo", state.selectedAlertId)
    assertTrue(state.isAlertPreselected)
    assertEquals(Species.CAT, state.selectedSpecies)
    assertEquals(listOf("Milo"), state.nearbyAlerts.map { it.petName })
    assertTrue(state.canSubmit)
  }

  @Test
  fun generalReport_doesNotPreselectAnAlert() = runTest {
    val alertRepository = FakeAlertRepository()
    alertRepository.publishAlert(
        Alert(
            id = "alert-milo",
            petId = "pet-milo",
            ownerId = "owner",
            lastKnownLocation = Location(46.52, 6.63),
            lostAtMillis = 0L,
            petName = "Milo",
            petSpecies = Species.CAT,
        )
    )
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(Location(46.52, 6.63))
    advanceUntilIdle()
    vm.selectAlert("alert-milo")

    assertFalse(viewModel.uiState.value.isAlertPreselected)
    assertFalse(vm.uiState.value.isAlertPreselected)
    assertEquals(listOf("Milo"), vm.uiState.value.nearbyAlerts.map { it.petName })
  }

  @Test
  fun preselectAlert_setsFlagBeforeDelayedLookup() = runTest {
    val alertRepository = FakeAlertRepository()
    val alert =
        Alert(
            id = "alert-milo",
            petId = "pet-milo",
            ownerId = "owner",
            lastKnownLocation = Location(46.52, 6.63),
            lostAtMillis = 0L,
            petName = "Milo",
            petSpecies = Species.CAT,
        )
    alertRepository.publishAlert(alert)

    val lookupStarted = CompletableDeferred<Unit>()
    val lookupResult = CompletableDeferred<Result<Alert?>>()
    val delayedRepository =
        object : AlertRepository by alertRepository {
          override suspend fun getAlertById(id: String): Result<Alert?> {
            lookupStarted.complete(Unit)
            return lookupResult.await()
          }
        }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = delayedRepository,
        )

    vm.preselectAlert(alert.id)
    lookupStarted.await()

    assertTrue(vm.uiState.value.isAlertPreselected)

    lookupResult.complete(Result.success(alert))
    advanceUntilIdle()

    assertTrue(vm.uiState.value.isAlertPreselected)
    assertEquals(alert.id, vm.uiState.value.selectedAlertId)
  }

  @Test
  fun preselectAlert_closedOrMissingAlertFallsBackToGeneralReport() = runTest {
    val alertRepository = FakeAlertRepository()
    val closedAlert =
        Alert(
            id = "alert-closed",
            petId = "pet-closed",
            ownerId = "owner",
            lastKnownLocation = Location(46.52, 6.63),
            lostAtMillis = 0L,
            petName = "Milo",
            petSpecies = Species.CAT,
            status = AlertStatus.CLOSED,
        )
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository =
                object : AlertRepository by alertRepository {
                  override suspend fun getAlertById(id: String): Result<Alert?> =
                      if (id == closedAlert.id) Result.success(closedAlert)
                      else Result.success(null)
                },
        )

    vm.preselectAlert(closedAlert.id)
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isAlertPreselected)
    assertNull(vm.uiState.value.selectedAlertId)

    vm.preselectAlert("missing-alert")
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isAlertPreselected)
    assertNull(vm.uiState.value.selectedAlertId)
  }

  @Test
  fun nearbyAlerts_onlyListsOpenAlerts() = runTest {
    val alertRepository = FakeAlertRepository()
    listOf(
            Alert(
                id = "alert-open",
                petId = "pet-open",
                ownerId = "owner",
                lastKnownLocation = Location(46.52, 6.63),
                lostAtMillis = 2L,
                petName = "Milo",
                petSpecies = Species.CAT,
            ),
            Alert(
                id = "alert-closed",
                petId = "pet-closed",
                ownerId = "owner",
                lastKnownLocation = Location(46.52, 6.63),
                lostAtMillis = 1L,
                closedAtMillis = 3L,
                status = AlertStatus.CLOSED,
                petName = "Luna",
                petSpecies = Species.DOG,
            ),
        )
        .forEach { alertRepository.publishAlert(it) }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(Location(46.52, 6.63))

    assertEquals(listOf("alert-open"), vm.uiState.value.nearbyAlerts.map { it.alertId })
  }

  @Test
  fun nearbyAlerts_excludesAlertsBeyondFiveKilometers() = runTest {
    val farAlert =
        alertOwnedBy("owner")
            .copy(lastKnownLocation = Location(ALERT_PLACE.latitude, ALERT_PLACE.longitude + 0.1))
    val alertRepository =
        object : AlertRepository by FakeAlertRepository() {
          override suspend fun getOpenAlertsNear(
              center: Location,
              radiusKm: Double,
          ): Result<List<Alert>> = Result.success(listOf(farAlert))
        }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(ALERT_PLACE)

    assertTrue(vm.uiState.value.nearbyAlerts.isEmpty())
    assertTrue(vm.uiState.value.isNoMatchingAlertSelected)
  }

  @Test
  fun nearbyAlerts_excludesOwnAlerts() = runTest {
    val alertRepository = FakeAlertRepository()
    listOf(
            alertOwnedBy(signedInUid()).copy(petName = "Mine"),
            alertOwnedBy("someone-else").copy(id = "other", petId = "other", petName = "Other"),
        )
        .forEach { alertRepository.publishAlert(it) }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(ALERT_PLACE)

    assertEquals(listOf("other"), vm.uiState.value.nearbyAlerts.map { it.alertId })
  }

  @Test
  fun nearbyAlerts_filtersBySpeciesAndReappliesWhenSpeciesChanges() = runTest {
    val alertRepositoryDelegate = FakeAlertRepository()
    var nearbyAlertLoads = 0
    val alertRepository =
        object : AlertRepository by alertRepositoryDelegate {
          override suspend fun getOpenAlertsNear(
              center: Location,
              radiusKm: Double,
          ): Result<List<Alert>> {
            nearbyAlertLoads++
            return alertRepositoryDelegate.getOpenAlertsNear(center, radiusKm)
          }
        }
    listOf(
            alertOwnedBy("owner").copy(id = "dog", petId = "dog", petSpecies = Species.DOG),
            alertOwnedBy("owner").copy(id = "cat", petId = "cat", petSpecies = Species.CAT),
        )
        .forEach { alertRepository.publishAlert(it) }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(ALERT_PLACE)
    assertEquals(listOf("cat", "dog"), vm.uiState.value.nearbyAlerts.map { it.alertId })

    vm.setSpecies(Species.CAT)

    assertEquals(listOf("cat"), vm.uiState.value.nearbyAlerts.map { it.alertId })
    assertEquals(1, nearbyAlertLoads)
  }

  @Test
  fun nearbyAlerts_selectingNoMatchDoesNotFilterByAutoFilledDogSpecies() = runTest {
    val alertRepository = FakeAlertRepository()
    alertRepository.publishAlert(alertOwnedBy("owner").copy(id = "cat", petSpecies = Species.CAT))
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )
    vm.setLocation(ALERT_PLACE)

    vm.selectNoMatchingAlert()

    assertEquals(Species.DOG, vm.uiState.value.selectedSpecies)
    assertEquals(listOf("cat"), vm.uiState.value.nearbyAlerts.map { it.alertId })
  }

  @Test
  fun nearbyAlerts_selectingAlertDoesNotHideOtherSpecies() = runTest {
    val alertRepository = FakeAlertRepository()
    listOf(
            alertOwnedBy("owner").copy(id = "cat", petId = "cat", petSpecies = Species.CAT),
            alertOwnedBy("owner").copy(id = "dog", petId = "dog", petSpecies = Species.DOG),
        )
        .forEach { alertRepository.publishAlert(it) }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )
    vm.setLocation(ALERT_PLACE)

    vm.selectAlert("cat")

    assertEquals(Species.CAT, vm.uiState.value.selectedSpecies)
    assertEquals(listOf("cat", "dog"), vm.uiState.value.nearbyAlerts.map { it.alertId })
  }

  @Test
  fun nearbyAlerts_filtersByDetectedSpecies() = runTest {
    val alertRepositoryDelegate = FakeAlertRepository()
    var nearbyAlertLoads = 0
    val alertRepository =
        object : AlertRepository by alertRepositoryDelegate {
          override suspend fun getOpenAlertsNear(
              center: Location,
              radiusKm: Double,
          ): Result<List<Alert>> {
            nearbyAlertLoads++
            return alertRepositoryDelegate.getOpenAlertsNear(center, radiusKm)
          }
        }
    listOf(
            alertOwnedBy("owner").copy(id = "dog", petId = "dog", petSpecies = Species.DOG),
            alertOwnedBy("owner").copy(id = "cat", petId = "cat", petSpecies = Species.CAT),
        )
        .forEach { alertRepository.publishAlert(it) }
    val detector = FakeAnimalDetector().apply { result = AnimalDetection(true, Species.CAT) }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
            animalDetector = detector,
        )

    vm.setLocation(ALERT_PLACE)
    vm.setPhotoUri(PHOTO)

    assertEquals(listOf("cat"), vm.uiState.value.nearbyAlerts.map { it.alertId })
    assertEquals(1, nearbyAlertLoads)
  }

  @Test
  fun nearbyAlerts_areSortedByDistanceAndLimitedToFive() = runTest {
    val alertRepository = FakeAlertRepository()
    val location = Location(46.52, 6.63)
    val offsets = listOf(0.01, 0.02, 0.03, 0.04, 0.05, 0.06)
    offsets.forEachIndexed { index, longitudeOffset ->
      alertRepository.publishAlert(
          alertOwnedBy("owner")
              .copy(
                  id = "alert-$index",
                  petId = "pet-$index",
                  lastKnownLocation =
                      Location(location.latitude, location.longitude + longitudeOffset),
              )
      )
    }
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(location)

    assertEquals(
        listOf("alert-0", "alert-1", "alert-2", "alert-3", "alert-4"),
        vm.uiState.value.nearbyAlerts.map { it.alertId },
    )
  }

  @Test
  fun nearbyAlerts_positionChangeReplacesOptionsAndClearsSelection() = runTest {
    val alertRepository = FakeAlertRepository()
    val lausanne = Location(46.52, 6.63)
    val zurich = Location(47.37, 8.54)
    alertRepository.publishAlert(
        alertOwnedBy("owner")
            .copy(id = "lausanne", petId = "lausanne", lastKnownLocation = lausanne)
    )
    alertRepository.publishAlert(
        alertOwnedBy("owner").copy(id = "zurich", petId = "zurich", lastKnownLocation = zurich)
    )
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(lausanne)
    vm.selectAlert("lausanne")
    vm.setLocation(zurich)

    assertEquals(listOf("zurich"), vm.uiState.value.nearbyAlerts.map { it.alertId })
    assertNull(vm.uiState.value.selectedAlertId)
    assertTrue(vm.uiState.value.isNoMatchingAlertSelected)
  }

  @Test
  fun nearbyAlerts_noMatchesSelectsNoMatchingAlert() = runTest {
    val alertRepository = FakeAlertRepository()
    alertRepository.publishAlert(alertOwnedBy("owner").copy(id = "cat", petSpecies = Species.CAT))
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.setLocation(ALERT_PLACE)
    vm.setSpecies(Species.DOG)

    assertTrue(vm.uiState.value.nearbyAlerts.isEmpty())
    assertTrue(vm.uiState.value.isNoMatchingAlertSelected)
  }

  @Test
  fun preselectedAlert_staysFirstAndSelectedOutsideNearbyFilters() = runTest {
    val alertRepository = FakeAlertRepository()
    val distantAlert =
        alertOwnedBy(signedInUid())
            .copy(
                id = "preselected",
                petId = "preselected",
                petSpecies = Species.CAT,
                lastKnownLocation = Location(47.37, 8.54),
            )
    alertRepository.publishAlert(distantAlert)
    alertRepository.publishAlert(
        alertOwnedBy("owner").copy(id = "nearby", petId = "nearby", petSpecies = Species.DOG)
    )
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.preselectAlert("preselected")
    vm.setSpecies(Species.DOG)
    vm.setLocation(ALERT_PLACE)

    assertEquals(
        listOf("preselected", "nearby"),
        vm.uiState.value.nearbyAlerts.map { it.alertId },
    )
    assertEquals("preselected", vm.uiState.value.selectedAlertId)
    assertFalse(vm.uiState.value.isNoMatchingAlertSelected)
  }

  @Test
  fun preselectAlert_closedAlertDoesNotAddOrSelectIt() = runTest {
    val alertRepository = FakeAlertRepository()
    alertRepository.publishAlert(
        Alert(
            id = "alert-closed",
            petId = "pet-closed",
            ownerId = "owner",
            lastKnownLocation = Location(46.52, 6.63),
            lostAtMillis = 1L,
            closedAtMillis = 3L,
            status = AlertStatus.CLOSED,
            petName = "Luna",
            petSpecies = Species.DOG,
        )
    )
    val vm =
        ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            alertRepository = alertRepository,
        )

    vm.preselectAlert("alert-closed")

    assertNull(vm.uiState.value.selectedAlertId)
    assertTrue(vm.uiState.value.nearbyAlerts.isEmpty())
  }

  // ===================== Animal check of the photo =====================

  @Test
  fun setPhotoUri_withAnAnimal_acceptsThePhotoAndDetectsItsSpecies() {
    val detector = FakeAnimalDetector().apply { result = AnimalDetection(true, Species.CAT) }
    val vm = viewModelWith(detector)

    vm.setPhotoUri(PHOTO)

    val state = vm.uiState.value
    assertEquals(PHOTO, state.photoUri)
    assertEquals(PhotoCheck.ANIMAL, state.photoCheck)
    assertEquals(Species.CAT, state.detectedSpecies)
    assertEquals(listOf(PHOTO), detector.checkedPhotos)
  }

  @Test
  fun setPhotoUri_withoutAnAnimal_blocksTheSubmit() {
    val detector = FakeAnimalDetector().apply { result = AnimalDetection(false, null) }
    val vm = viewModelWith(detector).withAValidForm()

    vm.setPhotoUri(PHOTO)

    val state = vm.uiState.value
    assertEquals(PhotoCheck.NO_ANIMAL, state.photoCheck)
    assertNull(state.detectedSpecies)
    assertFalse(state.canSubmit)
  }

  @Test
  fun setPhotoUri_whenTheDetectorFails_acceptsThePhotoWithoutSpecies() {
    val detector = FakeAnimalDetector().apply { failure = Exception("ML Kit unavailable") }
    val vm = viewModelWith(detector).withAValidForm()

    vm.setPhotoUri(PHOTO)

    val state = vm.uiState.value
    assertEquals(PhotoCheck.ANIMAL, state.photoCheck)
    assertNull(state.detectedSpecies)
    assertTrue(state.canSubmit)
  }

  @Test
  fun setPhotoUri_null_resetsTheCheckAndTheDetectedSpecies() {
    val vm = viewModelWith(FakeAnimalDetector())
    vm.setPhotoUri(PHOTO)

    vm.setPhotoUri(null)

    val state = vm.uiState.value
    assertNull(state.photoUri)
    assertEquals(PhotoCheck.NONE, state.photoCheck)
    assertNull(state.detectedSpecies)
  }

  @Test
  fun setPhotoUri_blocksTheSubmitWhileChecking() {
    val detector = PendingAnimalDetector()
    val vm = viewModelWith(detector).withAValidForm()

    vm.setPhotoUri(PHOTO)

    assertEquals(PhotoCheck.CHECKING, vm.uiState.value.photoCheck)
    assertFalse(vm.uiState.value.canSubmit)

    detector.finish(PHOTO, AnimalDetection(true, Species.DOG))

    assertEquals(PhotoCheck.ANIMAL, vm.uiState.value.photoCheck)
    assertTrue(vm.uiState.value.canSubmit)
  }

  @Test
  fun setPhotoUri_anotherPhotoDuringTheCheck_ignoresTheFirstResult() {
    val detector = PendingAnimalDetector()
    val vm = viewModelWith(detector)

    vm.setPhotoUri(PHOTO)
    vm.setPhotoUri(OTHER_PHOTO)
    detector.finish(OTHER_PHOTO, AnimalDetection(true, Species.CAT))
    detector.finish(PHOTO, AnimalDetection(false, null))

    val state = vm.uiState.value
    assertEquals(OTHER_PHOTO, state.photoUri)
    assertEquals(PhotoCheck.ANIMAL, state.photoCheck)
    assertEquals(Species.CAT, state.detectedSpecies)
  }

  @Test
  fun detectedSpecies_doesNotReplaceTheSpeciesChosenByTheUser() {
    val detector = FakeAnimalDetector().apply { result = AnimalDetection(true, Species.DOG) }
    val vm = viewModelWith(detector)
    vm.setSpecies(Species.CAT)

    vm.setPhotoUri(PHOTO)
    vm.selectNoMatchingAlert()

    assertEquals(Species.DOG, vm.uiState.value.detectedSpecies)
    assertEquals(Species.CAT, vm.uiState.value.selectedSpecies)
  }

  @Test
  fun detectedSpecies_isUsedWhenTheUserChoseNone() {
    val detector = FakeAnimalDetector().apply { result = AnimalDetection(true, Species.CAT) }
    val vm = viewModelWith(detector)

    vm.setPhotoUri(PHOTO)
    vm.selectNoMatchingAlert()

    assertEquals(Species.CAT, vm.uiState.value.selectedSpecies)
  }

  // ===================== Plausibility of a sighting on an alert =====================

  @Test
  fun submitSighting_plausibleSightingOnAnAlert_isSent() = runTest {
    val vm = viewModelOnAlert(alertOwnedBy("someone-else"))

    vm.submitSighting()

    assertTrue(vm.uiState.value.submitted)
    assertEquals(ALERT_ID, sightingRepository.reportedSightings.single().alertId)
  }

  @Test
  fun submitSighting_onOwnAlert_isRefusedWithItsMessageAndNothingUploaded() = runTest {
    val vm = viewModelOnAlert(alertOwnedBy(signedInUid()))
    vm.setPhotoUri(PHOTO)
    vm.selectAlert(ALERT_ID)

    vm.submitSighting()

    val state = vm.uiState.value
    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.OWN_ALERT_MESSAGE),
        state.errorMessage,
    )
    assertFalse(state.submitted)
    assertFalse(state.isSubmitting)
    assertTrue(sightingRepository.reportedSightings.isEmpty())
    assertTrue(photoRepository.uploadedPhotos.isEmpty())
  }

  @Test
  fun submitSighting_severalIssues_showsOneLinePerIssue() = runTest {
    // Lost after the sighting time, far away, by the signed-in user
    val alert =
        alertOwnedBy(signedInUid())
            .copy(lostAtMillis = fixedTimestamp + 1, lastKnownLocation = Location(47.37, 8.54))
    val vm = viewModelOnAlert(alert)

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(
            listOf(
                ReportSightingViewModel.SEEN_BEFORE_LOST_MESSAGE,
                ReportSightingViewModel.TOO_FAR_MESSAGE,
                ReportSightingViewModel.OWN_ALERT_MESSAGE,
            )
        ),
        vm.uiState.value.errorMessage,
    )
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_alertThatCantBeLoaded_isRefused() = runTest {
    val alertRepository = FakeAlertRepository().apply { failure = Exception("Offline") }
    val vm = viewModelOnAlert(alert = null, alertRepository = alertRepository)

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.ALERT_NOT_LOADED),
        vm.uiState.value.errorMessage,
    )
    assertFalse(vm.uiState.value.isSubmitting)
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_alertThatDoesNotExist_isRefused() = runTest {
    val vm = viewModelOnAlert(alert = null)

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.ALERT_NOT_LOADED),
        vm.uiState.value.errorMessage,
    )
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_withoutAnAlertRepository_isRefusedWhenAnAlertIsChosen() = runTest {
    viewModel.setSpecies(Species.DOG)
    viewModel.setLocation(ALERT_PLACE)
    viewModel.selectAlert(ALERT_ID)

    viewModel.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.ALERT_NOT_LOADED),
        viewModel.uiState.value.errorMessage,
    )
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  // ===================== Optional animal details =====================

  @Test
  fun submitSighting_withAllDetails_sendsThem() = runTest {
    val vm = viewModelOnAlert(alertOwnedBy("someone-else"))
    vm.toggleActivity(AnimalActivity.EATING)
    vm.toggleActivity(AnimalActivity.HIDING)
    vm.toggleCondition(AnimalCondition.LIMPING)
    vm.toggleCondition(AnimalCondition.THIN)
    vm.toggleReaction(AnimalReaction.KEPT_ITS_DISTANCE)
    vm.selectPlaceType(PlaceType.PARK)
    vm.selectCollar(CollarStatus.NO_COLLAR)

    vm.submitSighting()

    val sent = sightingRepository.reportedSightings.single()
    assertEquals(setOf(AnimalActivity.EATING, AnimalActivity.HIDING), sent.activities)
    assertEquals(setOf(AnimalCondition.LIMPING, AnimalCondition.THIN), sent.conditions)
    assertEquals(setOf(AnimalReaction.KEPT_ITS_DISTANCE), sent.reactions)
    assertEquals(PlaceType.PARK, sent.placeType)
    assertEquals(CollarStatus.NO_COLLAR, sent.collar)
  }

  @Test
  fun submitSighting_withSomeDetails_sendsOnlyThose() = runTest {
    val vm = viewModelOnAlert(alertOwnedBy("someone-else"))
    vm.toggleCondition(AnimalCondition.INJURED)
    vm.selectPlaceType(PlaceType.STREET)

    vm.submitSighting()

    val sent = sightingRepository.reportedSightings.single()
    assertEquals(setOf(AnimalCondition.INJURED), sent.conditions)
    assertEquals(PlaceType.STREET, sent.placeType)
    assertEquals(emptySet<AnimalActivity>(), sent.activities)
    assertEquals(emptySet<AnimalReaction>(), sent.reactions)
    assertEquals(CollarStatus.UNKNOWN, sent.collar)
  }

  @Test
  fun submitSighting_withoutDetails_isSentWithEmptySetsAndUnknown() = runTest {
    val vm = viewModelOnAlert(alertOwnedBy("someone-else"))

    vm.submitSighting()

    assertTrue(vm.uiState.value.submitted)
    val sent = sightingRepository.reportedSightings.single()
    assertEquals(emptySet<AnimalActivity>(), sent.activities)
    assertEquals(emptySet<AnimalCondition>(), sent.conditions)
    assertEquals(emptySet<AnimalReaction>(), sent.reactions)
    assertEquals(PlaceType.UNKNOWN, sent.placeType)
    assertEquals(CollarStatus.UNKNOWN, sent.collar)
  }

  @Test
  fun submitSighting_refused_keepsTheChosenDetails() = runTest {
    val vm = viewModelOnAlert(alertOwnedBy(signedInUid()))
    vm.toggleActivity(AnimalActivity.RUNNING)
    vm.selectCollar(CollarStatus.WORE_COLLAR)

    vm.submitSighting()

    val state = vm.uiState.value
    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.OWN_ALERT_MESSAGE),
        state.errorMessage,
    )
    assertEquals(setOf(AnimalActivity.RUNNING), state.activities)
    assertEquals(CollarStatus.WORE_COLLAR, state.collar)
  }

  @Test
  fun toggleActivity_addsThenRemoves() {
    viewModel.toggleActivity(AnimalActivity.EATING)
    viewModel.toggleActivity(AnimalActivity.HIDING)
    assertEquals(
        setOf(AnimalActivity.EATING, AnimalActivity.HIDING),
        viewModel.uiState.value.activities,
    )

    viewModel.toggleActivity(AnimalActivity.EATING)
    assertEquals(setOf(AnimalActivity.HIDING), viewModel.uiState.value.activities)
  }

  @Test
  fun toggleReaction_addsThenRemoves() {
    viewModel.toggleReaction(AnimalReaction.ACCEPTED_FOOD)
    viewModel.toggleReaction(AnimalReaction.RAN_AWAY)
    assertEquals(
        setOf(AnimalReaction.ACCEPTED_FOOD, AnimalReaction.RAN_AWAY),
        viewModel.uiState.value.reactions,
    )

    viewModel.toggleReaction(AnimalReaction.ACCEPTED_FOOD)
    assertEquals(setOf(AnimalReaction.RAN_AWAY), viewModel.uiState.value.reactions)
  }

  @Test
  fun toggleCondition_addsThenRemoves() {
    viewModel.toggleCondition(AnimalCondition.LIMPING)
    viewModel.toggleCondition(AnimalCondition.WET)
    assertEquals(
        setOf(AnimalCondition.LIMPING, AnimalCondition.WET),
        viewModel.uiState.value.conditions,
    )

    viewModel.toggleCondition(AnimalCondition.LIMPING)
    assertEquals(setOf(AnimalCondition.WET), viewModel.uiState.value.conditions)
  }

  @Test
  fun toggleCondition_looksFine_clearsTheOtherConditions() {
    viewModel.toggleCondition(AnimalCondition.LIMPING)
    viewModel.toggleCondition(AnimalCondition.THIN)

    viewModel.toggleCondition(AnimalCondition.LOOKS_FINE)

    assertEquals(setOf(AnimalCondition.LOOKS_FINE), viewModel.uiState.value.conditions)
  }

  @Test
  fun toggleCondition_anotherCondition_removesLooksFine() {
    viewModel.toggleCondition(AnimalCondition.LOOKS_FINE)

    viewModel.toggleCondition(AnimalCondition.BLEEDING)

    assertEquals(setOf(AnimalCondition.BLEEDING), viewModel.uiState.value.conditions)
  }

  @Test
  fun toggleCondition_looksFineAgain_clearsIt() {
    viewModel.toggleCondition(AnimalCondition.LOOKS_FINE)

    viewModel.toggleCondition(AnimalCondition.LOOKS_FINE)

    assertEquals(emptySet<AnimalCondition>(), viewModel.uiState.value.conditions)
  }

  @Test
  fun selectPlaceType_choosesChangesAndClears() {
    viewModel.selectPlaceType(PlaceType.PARK)
    assertEquals(PlaceType.PARK, viewModel.uiState.value.placeType)

    viewModel.selectPlaceType(PlaceType.FOREST)
    assertEquals(PlaceType.FOREST, viewModel.uiState.value.placeType)

    // Choosing the chosen one again clears it
    viewModel.selectPlaceType(PlaceType.FOREST)
    assertEquals(PlaceType.UNKNOWN, viewModel.uiState.value.placeType)
  }

  @Test
  fun selectCollar_choosesChangesAndClears() {
    viewModel.selectCollar(CollarStatus.WORE_COLLAR)
    assertEquals(CollarStatus.WORE_COLLAR, viewModel.uiState.value.collar)

    viewModel.selectCollar(CollarStatus.NO_COLLAR)
    assertEquals(CollarStatus.NO_COLLAR, viewModel.uiState.value.collar)

    // Choosing the chosen one again clears it
    viewModel.selectCollar(CollarStatus.NO_COLLAR)
    assertEquals(CollarStatus.UNKNOWN, viewModel.uiState.value.collar)
  }

  @Test
  fun details_doNotChangeWhetherTheFormCanBeSubmitted() {
    val incomplete = ReportSightingUiState(selectedSpecies = Species.DOG)
    val complete = validNoMatchState().copy(photoUri = PHOTO, photoCheck = PhotoCheck.ANIMAL)

    fun ReportSightingUiState.withDetails() =
        copy(
            activities = setOf(AnimalActivity.EATING),
            conditions = setOf(AnimalCondition.INJURED),
            reactions = setOf(AnimalReaction.HID),
            placeType = PlaceType.GARDEN,
            collar = CollarStatus.WORE_COLLAR,
        )

    assertFalse(incomplete.withDetails().canSubmit)
    assertTrue(complete.canSubmit)
    assertTrue(complete.withDetails().canSubmit)
  }

  @Test
  fun detailsCount_isZeroWithoutDetails_andUnknownPlaceOrCollarDontCount() {
    val none = ReportSightingUiState()
    assertEquals(0, none.detailsCount)
    assertEquals(
        0,
        none.copy(placeType = PlaceType.UNKNOWN, collar = CollarStatus.UNKNOWN).detailsCount,
    )
  }

  @Test
  fun detailsCount_countsTheDirectionEachChipThePlaceAndTheCollar() {
    val state =
        ReportSightingUiState(
            direction = 90,
            activities = setOf(AnimalActivity.EATING, AnimalActivity.HIDING),
            conditions = setOf(AnimalCondition.INJURED),
            reactions = setOf(AnimalReaction.HID),
            placeType = PlaceType.GARDEN,
            collar = CollarStatus.NO_COLLAR,
        )

    assertEquals(7, state.detailsCount)
    // Each kind counts on its own, so dropping one from the sum would fail one of these
    assertEquals(1, ReportSightingUiState(direction = 0).detailsCount)
    assertEquals(1, ReportSightingUiState(reactions = setOf(AnimalReaction.HID)).detailsCount)
    assertEquals(1, ReportSightingUiState(placeType = PlaceType.PARK).detailsCount)
    assertEquals(1, ReportSightingUiState(collar = CollarStatus.WORE_COLLAR).detailsCount)
  }

  // ===================== Sending while offline =====================

  @Test
  fun submitSighting_offline_queuesTheSightingWithItsLocalPhotoAndSendsNothing() = runTest {
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    vm.setDirection(90)
    vm.toggleCondition(AnimalCondition.LIMPING)

    vm.submitSighting()

    val queued = pendingSightings.pending.single()
    assertEquals(PHOTO, queued.photoUri)
    with(queued.sighting) {
      assertEquals("sighting-1", id)
      assertEquals(signedInUid(), reporterId)
      assertEquals(Location(46.5, 6.6), location)
      assertEquals(fixedTimestamp, seenAtMillis)
      assertEquals(Species.DOG, species)
      assertNull(alertId)
      assertNull("The photo is uploaded when the sighting is sent", photoUrl)
      assertEquals(90, headingDegrees)
      assertEquals(setOf(AnimalCondition.LIMPING), conditions)
    }
    assertTrue(sightingRepository.reportedSightings.isEmpty())
    assertTrue(photoRepository.uploadedPhotos.isEmpty())
  }

  @Test
  fun submitSighting_offline_showsSavedOfflineAndCantBeSentAgain() = runTest {
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)

    vm.submitSighting()

    val state = vm.uiState.value
    assertTrue(state.savedOffline)
    assertFalse("Saved, not sent: the screen stays open", state.submitted)
    assertFalse(state.isSubmitting)
    assertNull(state.errorMessage)
    assertFalse(state.canSubmit)

    vm.submitSighting()

    assertEquals(1, pendingSightings.addCount)
  }

  @Test
  fun submitSighting_offlineOnAPlausibleAlert_queuesItWithTheAlert() = runTest {
    val alerts = FakeAlertRepository().apply { publishAlert(alertOwnedBy("someone-else")) }
    val vm = offlineViewModel(alerts).onAlert()

    vm.submitSighting()

    assertEquals(ALERT_ID, pendingSightings.pending.single().sighting.alertId)
    assertNull(pendingSightings.pending.single().photoUri)
    assertTrue(vm.uiState.value.savedOffline)
  }

  @Test
  fun submitSighting_offlineOnAnAlertWithARefusedPhoto_showsTheReasonAndQueuesNothing() = runTest {
    // Queued, it would be dropped once sent (see isSightingRefusal): the user is told now instead
    val alerts = FakeAlertRepository().apply { publishAlert(alertOwnedBy("someone-else")) }
    val vm = offlineViewModel(alerts).onAlert()
    vm.setPhotoUri(PHOTO)
    val refusals =
        mapOf(
            PhotoTooSmallException(PHOTO, 150, 150) to R.string.photo_too_small,
            PhotoTooNarrowException(PHOTO, 4000, 200) to R.string.photo_too_narrow,
            NotAnImageException(PHOTO) to R.string.photo_not_an_image,
        )

    refusals.forEach { (refusal, message) ->
      photoRepository.checkFailure = refusal
      vm.submitSighting()

      val state = vm.uiState.value
      assertEquals(ReportSightingMessage.Resource(message), state.errorMessage)
      assertFalse(state.isSubmitting)
      assertFalse(state.savedOffline)
    }
    assertTrue(pendingSightings.pending.isEmpty())
    assertTrue(photoRepository.uploadedPhotos.isEmpty())
  }

  @Test
  fun submitSighting_offlineAfterARefusedPhotoIsReplaced_queuesTheNewPhoto() = runTest {
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    photoRepository.checkFailure = PhotoTooSmallException(PHOTO, 150, 150)
    vm.submitSighting()

    photoRepository.checkFailure = null
    vm.setPhotoUri("content://photos/bigger")
    vm.submitSighting()

    assertEquals(listOf(PHOTO, "content://photos/bigger"), photoRepository.checkedUris)
    assertEquals("content://photos/bigger", pendingSightings.pending.single().photoUri)
    assertTrue(vm.uiState.value.savedOffline)
  }

  @Test
  fun submitSighting_offlineWhenThePhotoCheckFailsForAnotherReason_isStillQueued() = runTest {
    // Only a refused photo stops it: any other error is left to the sending, as before
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    photoRepository.checkFailure = IllegalStateException("can't read the photo now")

    vm.submitSighting()

    assertEquals(PHOTO, pendingSightings.pending.single().photoUri)
    assertTrue(vm.uiState.value.savedOffline)
  }

  @Test
  fun submitSighting_offlineWithoutAPhoto_checksNothing() = runTest {
    val alerts = FakeAlertRepository().apply { publishAlert(alertOwnedBy("someone-else")) }
    val vm = offlineViewModel(alerts).onAlert()

    vm.submitSighting()

    assertTrue(photoRepository.checkedUris.isEmpty())
    assertTrue(vm.uiState.value.savedOffline)
  }

  @Test
  fun submitSighting_online_doesNotCheckThePhotoBeforeUploadingIt() = runTest {
    // Online, the upload itself refuses the photo (see the tests above)
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    network.online = true

    vm.submitSighting()

    assertTrue(photoRepository.checkedUris.isEmpty())
    assertTrue(vm.uiState.value.submitted)
  }

  @Test
  fun submitSighting_offlineOnAnAlertThatCantBeLoaded_isStillQueued() = runTest {
    val alerts = FakeAlertRepository().apply { failure = Exception("Offline") }
    val vm = offlineViewModel(alerts).onAlert()

    vm.submitSighting()

    assertEquals(ALERT_ID, pendingSightings.pending.single().sighting.alertId)
    assertTrue(vm.uiState.value.savedOffline)
  }

  @Test
  fun submitSighting_offlineOnOwnAlert_isRefusedAndNotQueued() = runTest {
    val alerts = FakeAlertRepository().apply { publishAlert(alertOwnedBy(signedInUid())) }
    val vm = offlineViewModel(alerts).onAlert()

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.OWN_ALERT_MESSAGE),
        vm.uiState.value.errorMessage,
    )
    assertFalse(vm.uiState.value.savedOffline)
    assertTrue(pendingSightings.pending.isEmpty())
  }

  @Test
  fun submitSighting_offlineWhenTheQueueFails_showsAnErrorAndKeepsTheFormToRetry() = runTest {
    pendingSightings.addFailure = Exception("Disk full")
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)

    vm.submitSighting()

    val state = vm.uiState.value
    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.OFFLINE_SAVE_FAILED),
        state.errorMessage,
    )
    assertFalse(state.savedOffline)
    assertFalse(state.isSubmitting)
    assertTrue(state.canSubmit)
    assertTrue(pendingSightings.pending.isEmpty())

    pendingSightings.addFailure = null
    vm.submitSighting()

    assertTrue(vm.uiState.value.savedOffline)
    assertNull(vm.uiState.value.errorMessage)
    assertEquals(1, pendingSightings.pending.size)
  }

  @Test
  fun submitSighting_offlineWithoutAQueue_showsAnError() = runTest {
    val vm =
        ReportSightingViewModel(
                sightingRepository = sightingRepository,
                photoRepository = photoRepository,
                authRepository = authRepository,
                now = { fixedTimestamp },
                networkMonitor = FakeNetworkMonitor(online = false),
            )
            .withAValidForm()
    vm.setPhotoUri(PHOTO)

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.OFFLINE_SAVE_FAILED),
        vm.uiState.value.errorMessage,
    )
    assertFalse(vm.uiState.value.savedOffline)
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun submitSighting_offlineAndSignedOut_isRefusedAndNotQueued() = runTest {
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    authRepository.signOut()

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.NOT_SIGNED_IN),
        vm.uiState.value.errorMessage,
    )
    assertTrue(pendingSightings.pending.isEmpty())
  }

  @Test
  fun submitSighting_offlineWithoutALocation_isRefusedAndNotQueued() = runTest {
    val vm = offlineViewModel()
    vm.setSpecies(Species.DOG)
    vm.selectNoMatchingAlert()
    vm.setPhotoUri(PHOTO)

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.SPECIES_AND_POSITION_REQUIRED),
        vm.uiState.value.errorMessage,
    )
    assertTrue(pendingSightings.pending.isEmpty())
  }

  @Test
  fun submitSighting_offlineWithNoMatchingAlertAndNoPhoto_isRefusedAndNotQueued() = runTest {
    val vm = offlineViewModel().withAValidForm()

    vm.submitSighting()

    assertNotNull(vm.uiState.value.errorMessage)
    assertFalse(vm.uiState.value.savedOffline)
    assertTrue(pendingSightings.pending.isEmpty())
  }

  @Test
  fun submitSighting_online_isSentAsBeforeAndNothingIsQueued() = runTest {
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    network.online = true

    vm.submitSighting()

    assertTrue(vm.uiState.value.submitted)
    assertFalse(vm.uiState.value.savedOffline)
    assertNotNull(sightingRepository.reportedSightings.single().photoUrl)
    assertEquals(PHOTO, photoRepository.uploadedPhotos.values.single())
    assertTrue(pendingSightings.pending.isEmpty())
  }

  @Test
  fun submitSighting_onlineOnAnAlertThatCantBeLoaded_isStillRefused() = runTest {
    val alerts = FakeAlertRepository().apply { failure = Exception("Server down") }
    val vm = offlineViewModel(alerts).onAlert()
    network.online = true

    vm.submitSighting()

    assertEquals(
        ReportSightingMessage.Lines(ReportSightingViewModel.ALERT_NOT_LOADED),
        vm.uiState.value.errorMessage,
    )
    assertTrue(pendingSightings.pending.isEmpty())
    assertTrue(sightingRepository.reportedSightings.isEmpty())
  }

  @Test
  fun isOffline_isTrueWhenTheFormOpensOffline() {
    assertTrue(offlineViewModel().uiState.value.isOffline)
  }

  @Test
  fun isOffline_isFalseWhenTheFormOpensOnline() {
    network.online = true

    assertFalse(offlineViewModel().uiState.value.isOffline)
  }

  @Test
  fun isOffline_isFalseWithoutANetworkMonitor() {
    assertFalse(viewModel.uiState.value.isOffline)
  }

  @Test
  fun isOffline_followsTheConnection_whileTheFormStaysOpen() {
    network.online = true
    val vm = offlineViewModel()
    assertFalse(vm.uiState.value.isOffline)

    network.online = false
    assertTrue(vm.uiState.value.isOffline)

    network.online = true
    assertFalse(vm.uiState.value.isOffline)
    // Watched only through the ViewModel, which keeps listening while it lives
    assertTrue(network.isWatched)
  }

  @Test
  fun submitSighting_whenTheNetworkWasLostAfterOpening_showsOfflineAndQueues() = runTest {
    network.online = true
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    network.online = false

    vm.submitSighting()

    assertTrue(vm.uiState.value.isOffline)
    assertTrue(vm.uiState.value.savedOffline)
    assertEquals(1, pendingSightings.pending.size)
  }

  @Test
  fun submitSighting_whenTheNetworkCameBackAfterOpening_clearsOfflineAndSends() = runTest {
    val vm = offlineViewModel().withAValidForm()
    vm.setPhotoUri(PHOTO)
    network.online = true

    vm.submitSighting()

    assertFalse(vm.uiState.value.isOffline)
    assertTrue(vm.uiState.value.submitted)
    assertTrue(pendingSightings.pending.isEmpty())
  }

  @Test
  fun canSubmit_isFalseOnceSavedOffline() {
    val state = validNoMatchState().copy(photoUri = PHOTO, photoCheck = PhotoCheck.ANIMAL)

    assertTrue(state.canSubmit)
    assertFalse(state.copy(savedOffline = true).canSubmit)
  }

  private val pendingSightings = FakePendingSightingRepository()
  private val network = FakeNetworkMonitor(online = false)

  /** A view model that is offline (see [network]) and queues in [pendingSightings]. */
  private fun offlineViewModel(alertRepository: FakeAlertRepository? = null) =
      ReportSightingViewModel(
          sightingRepository = sightingRepository,
          photoRepository = photoRepository,
          authRepository = authRepository,
          now = { fixedTimestamp },
          alertRepository = alertRepository,
          pendingSightingRepository = pendingSightings,
          networkMonitor = network,
      )

  /** Fills the form for a sighting at [ALERT_PLACE] on [ALERT_ID], without a photo. */
  private fun ReportSightingViewModel.onAlert() = apply {
    setSpecies(Species.DOG)
    setLocation(ALERT_PLACE)
    selectAlert(ALERT_ID)
  }

  private fun signedInUid() = authRepository.currentUser.value!!.uid

  private fun alertOwnedBy(ownerId: String) =
      Alert(
          id = ALERT_ID,
          petId = "pet",
          ownerId = ownerId,
          lastKnownLocation = ALERT_PLACE,
          lostAtMillis = 0L,
          petName = "Rex",
          petSpecies = Species.DOG,
      )

  /**
   * A view model whose form is filled in for a sighting at [ALERT_PLACE] on [ALERT_ID], with
   * [alert] published (none if null) in [alertRepository].
   */
  private suspend fun viewModelOnAlert(
      alert: Alert?,
      alertRepository: FakeAlertRepository = FakeAlertRepository(),
  ): ReportSightingViewModel {
    alert?.let { alertRepository.publishAlert(it) }
    return ReportSightingViewModel(
            sightingRepository = sightingRepository,
            photoRepository = photoRepository,
            authRepository = authRepository,
            now = { fixedTimestamp },
            alertRepository = alertRepository,
        )
        .apply {
          setSpecies(Species.DOG)
          setLocation(ALERT_PLACE)
          selectAlert(ALERT_ID)
        }
  }

  private fun viewModelWith(detector: AnimalDetector) =
      ReportSightingViewModel(
          sightingRepository = sightingRepository,
          photoRepository = photoRepository,
          authRepository = authRepository,
          animalDetector = detector,
      )

  @Test
  fun canSubmit_withNoMatchingAlertAndNoPhoto_isFalseAndAsksForAPhoto() {
    val state = validNoMatchState()

    assertFalse(state.canSubmit)
    assertTrue(state.isPhotoMissing)
  }

  @Test
  fun canSubmit_withNoMatchingAlertAndAPhotoOfAnAnimal_isTrue() {
    val state = validNoMatchState().copy(photoUri = PHOTO, photoCheck = PhotoCheck.ANIMAL)

    assertTrue(state.canSubmit)
    assertFalse(state.isPhotoMissing)
  }

  @Test
  fun canSubmit_withNoMatchingAlertAndAPhotoWithoutAnAnimal_isFalse() {
    val state = validNoMatchState().copy(photoUri = PHOTO, photoCheck = PhotoCheck.NO_ANIMAL)

    assertFalse(state.canSubmit)
  }

  @Test
  fun canSubmit_withAnExistingAlertAndNoPhoto_isTrue() {
    val state =
        validNoMatchState().copy(isNoMatchingAlertSelected = false, selectedAlertId = ALERT_ID)

    assertTrue(state.canSubmit)
    assertFalse(state.isPhotoMissing)
  }

  @Test
  fun selectNoMatchingAlert_withoutPhoto_blocksTheSubmitUntilAPhotoIsAdded() {
    val vm = viewModelWith(FakeAnimalDetector()).withAValidForm()

    assertFalse(vm.uiState.value.canSubmit)

    vm.setPhotoUri(PHOTO)

    assertTrue(vm.uiState.value.canSubmit)
  }

  @Test
  fun cameraUnavailable_isShown_untilAPhotoIsChosenFromTheGallery() {
    assertFalse(viewModel.uiState.value.cameraUnavailable)

    viewModel.onCameraUnavailable()
    assertTrue(viewModel.uiState.value.cameraUnavailable)

    viewModel.setPhotoUri(PHOTO)
    assertFalse(viewModel.uiState.value.cameraUnavailable)
  }

  /** A form with "No matching alert" that has everything except the photo. */
  private fun validNoMatchState() =
      ReportSightingUiState(
          selectedSpecies = Species.DOG,
          location = Location(46.5, 6.6),
          isNoMatchingAlertSelected = true,
      )

  /** Fills everything [ReportSightingUiState.canSubmit] needs, except the photo. */
  private fun ReportSightingViewModel.withAValidForm() = apply {
    setSpecies(Species.DOG)
    setLocation(Location(46.5, 6.6))
    selectNoMatchingAlert()
  }

  /** [AnimalDetector] whose detections wait until the test [finish]es them. */
  private class PendingAnimalDetector : AnimalDetector {
    private val pending = mutableMapOf<String, CompletableDeferred<AnimalDetection>>()

    override suspend fun detect(photoUri: String): Result<AnimalDetection> =
        Result.success(pending.getOrPut(photoUri) { CompletableDeferred() }.await())

    fun finish(photoUri: String, detection: AnimalDetection) {
      pending.getValue(photoUri).complete(detection)
    }
  }

  private companion object {
    const val PHOTO = "content://media/photo.jpg"
    const val OTHER_PHOTO = "content://media/other.jpg"
    const val ALERT_ID = "alert-rex"
    val ALERT_PLACE = Location(46.52, 6.63)
  }
}
