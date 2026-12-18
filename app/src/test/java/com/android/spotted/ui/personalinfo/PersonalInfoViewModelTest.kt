// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.personalinfo

import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.auth.User
import com.android.spotted.model.fakes.FakeAddressRepository
import com.android.spotted.model.fakes.FakeLocationRepository
import com.android.spotted.model.location.AddressSuggestion
import com.android.spotted.model.location.LocationException
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
class PersonalInfoViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private lateinit var userRepository: FakeUserRepository
  private lateinit var viewModel: PersonalInfoViewModel

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    userRepository = FakeUserRepository()
    viewModel =
        PersonalInfoViewModel(
            user = User(uid = "user-1", email = "jamie@example.com"),
            userRepository = userRepository,
        )
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun initialState_containsIdentity_isIncomplete_andShowsNoErrorYet() {
    val state = viewModel.uiState.value

    assertEquals("jamie@example.com", state.email)
    assertFalse(state.isFormComplete)
    // The button stays tappable, so that tapping it can say what is missing
    assertTrue(state.canSave)
    assertNull(state.usernameError)
    assertNull(state.firstNameError)
    assertNull(state.nameError)
    assertNull(state.homeAreaError)
  }

  @Test
  fun saveProfile_withEmptyForm_showsAnErrorUnderEachRequiredField_andDoesNotSave() =
      runTest(testDispatcher) {
        viewModel.saveProfile()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(R.string.personal_info_username_missing, state.usernameError)
        assertEquals(R.string.personal_info_first_name_missing, state.firstNameError)
        assertEquals(R.string.personal_info_home_missing, state.homeAreaError)
        assertNull("the last name is optional", state.nameError)
        assertNull("no general message: each field says it", state.errorMessage)
        assertEquals(0, userRepository.saveCalls)
      }

  @Test
  fun fillingAMissingField_clearsItsError_only() =
      runTest(testDispatcher) {
        viewModel.saveProfile()
        advanceUntilIdle()

        viewModel.onUsernameChanged("jamie")
        assertNull(viewModel.uiState.value.usernameError)
        assertEquals(
            R.string.personal_info_first_name_missing,
            viewModel.uiState.value.firstNameError,
        )

        viewModel.onFirstNameChanged("Jamie")
        viewModel.onHomeAreaChanged("Lausanne")
        assertNull(viewModel.uiState.value.firstNameError)
        assertNull(viewModel.uiState.value.homeAreaError)

        // Emptying a field again shows its error again
        viewModel.onHomeAreaChanged(" ")
        assertEquals(R.string.personal_info_home_missing, viewModel.uiState.value.homeAreaError)
      }

  @Test
  fun saveProfile_withOnlyALastName_asksForTheFirstName_andDoesNotSave() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onLastNameChanged("Doe")
        viewModel.onHomeAreaChanged("Lausanne")

        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(
            R.string.personal_info_first_name_missing,
            viewModel.uiState.value.firstNameError,
        )
        assertEquals(0, userRepository.saveCalls)
      }

  @Test
  fun name_ofTheMaximumLength_isSaved_andOneCharacterMoreIsRefusedRightAway() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onHomeAreaChanged("Lausanne")
        // First and last name together, with the space between them
        val maxName = UserProfile.MAX_NAME_LENGTH
        viewModel.onFirstNameChanged("J".repeat(50))
        viewModel.onLastNameChanged("D".repeat(maxName - 50))

        assertEquals(R.string.personal_info_name_too_long, viewModel.uiState.value.nameError)
        viewModel.saveProfile()
        advanceUntilIdle()
        assertEquals(0, userRepository.saveCalls)

        viewModel.onLastNameChanged("D".repeat(maxName - 51))
        assertEquals(maxName, viewModel.uiState.value.name.length)
        assertNull(viewModel.uiState.value.nameError)
        viewModel.saveProfile()
        advanceUntilIdle()
        assertEquals(maxName, userRepository.getUser("user-1").getOrThrow().name.length)
      }

  @Test
  fun homeArea_ofTheMaximumLength_isSaved_andOneCharacterMoreIsRefusedRightAway() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("Jamie")
        val maxArea = UserProfile.MAX_HOME_AREA_LENGTH
        // Spaces around it are not saved, so they don't count
        viewModel.onHomeAreaChanged(" " + "a".repeat(maxArea + 1) + " ")

        assertEquals(R.string.personal_info_home_too_long, viewModel.uiState.value.homeAreaError)
        viewModel.saveProfile()
        advanceUntilIdle()
        assertEquals(0, userRepository.saveCalls)

        viewModel.onHomeAreaChanged(" " + "a".repeat(maxArea) + " ")
        assertNull(viewModel.uiState.value.homeAreaError)
        viewModel.saveProfile()
        advanceUntilIdle()
        assertEquals(maxArea, userRepository.getUser("user-1").getOrThrow().homeArea.length)
      }

  @Test
  fun signedOutUser_startsInSignedOutStateAndCannotSave() =
      runTest(testDispatcher) {
        val signedOutViewModel =
            PersonalInfoViewModel(
                user = null,
                userRepository = userRepository,
            )
        signedOutViewModel.onFirstNameChanged("Jamie")
        signedOutViewModel.onHomeAreaChanged("Lausanne")

        assertTrue(signedOutViewModel.uiState.value.isSignedOut)
        assertFalse(signedOutViewModel.uiState.value.canSave)

        signedOutViewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(0, userRepository.saveCalls)
      }

  @Test
  fun fieldChanges_areImmediatelyReflectedInState() {
    viewModel.onUsernameChanged("jamie")
    viewModel.onFirstNameChanged("Jamie")
    viewModel.onHomeAreaChanged("Lausanne")

    val state = viewModel.uiState.value
    assertEquals("Jamie", state.name)
    assertEquals("Lausanne", state.homeArea)
    assertTrue(state.isFormComplete)
  }

  @Test
  fun firstAndLastNameChanges_combineIntoName() {
    viewModel.onFirstNameChanged(" Rayen ")
    viewModel.onLastNameChanged("Ben Ali")

    val state = viewModel.uiState.value
    assertEquals(" Rayen ", state.firstName)
    assertEquals("Ben Ali", state.lastName)
    assertEquals("Rayen Ben Ali", state.name)
  }

  @Test
  fun firstNameOnly_isEnoughForName() {
    viewModel.onUsernameChanged("jamie")
    viewModel.onFirstNameChanged("Rayen")
    viewModel.onHomeAreaChanged("Plainpalais, Geneva")

    assertEquals("Rayen", viewModel.uiState.value.name)
    assertTrue(viewModel.uiState.value.isFormComplete)
  }

  @Test
  fun usernameChange_isReflectedInState_andCutToTheMaximumLength() {
    viewModel.onUsernameChanged("@rayen.gva")
    assertEquals("@rayen.gva", viewModel.uiState.value.username)

    viewModel.onUsernameChanged("x".repeat(40))

    assertEquals("x".repeat(UserProfile.MAX_USERNAME_LENGTH), viewModel.uiState.value.username)
  }

  @Test
  fun saveProfile_withoutAUsername_doesNotSave_andASavedOneIsLoadedBackForEditing() =
      runTest(testDispatcher) {
        viewModel.onFirstNameChanged("Jamie")
        viewModel.onHomeAreaChanged("Lausanne")
        listOf("", "  ", "@", " @ ").forEach { blank ->
          viewModel.onUsernameChanged(blank)
          assertFalse("'$blank' is not a username", viewModel.uiState.value.isFormComplete)
          viewModel.saveProfile()
          advanceUntilIdle()
          assertEquals(
              "'$blank' is not a username",
              R.string.personal_info_username_missing,
              viewModel.uiState.value.usernameError,
          )
        }
        assertEquals(0, userRepository.saveCalls)

        viewModel.onUsernameChanged(" @jamie ")
        viewModel.saveProfile()
        advanceUntilIdle()
        assertEquals("jamie", userRepository.getUser("user-1").getOrThrow().username)

        val reopened = viewModelFor(userRepository)
        advanceUntilIdle()
        assertEquals("jamie", reopened.uiState.value.username)
      }

  @Test
  fun alertRadius_defaultsToThreeKm_andAcceptsOnlyListedOptions() {
    assertEquals(3, viewModel.uiState.value.alertRadiusKm)

    viewModel.onAlertRadiusChanged(10)
    assertEquals(10, viewModel.uiState.value.alertRadiusKm)

    viewModel.onAlertRadiusChanged(7)
    assertEquals(10, viewModel.uiState.value.alertRadiusKm)
  }

  @Test
  fun saveProfile_withMissingName_doesNotSave() =
      runTest(testDispatcher) {
        viewModel.onHomeAreaChanged("Lausanne")

        viewModel.saveProfile()
        advanceUntilIdle()

        assertTrue(userRepository.getUser("user-1").isFailure)
        assertFalse(viewModel.uiState.value.isSaved)
      }

  @Test
  fun saveProfile_withMissingHomeArea_doesNotSave() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("Jamie")

        viewModel.saveProfile()
        advanceUntilIdle()

        assertTrue(userRepository.getUser("user-1").isFailure)
        assertFalse(viewModel.uiState.value.isSaved)
      }

  // Text cleaning (#684): each required field needs something visible
  @Test
  fun saveProfile_withInvisibleFields_asksForThem_andDoesNotSave() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("\u200B@\u200B")
        viewModel.onFirstNameChanged("\u3164")
        viewModel.onHomeAreaChanged("\uFEFF\n")

        viewModel.saveProfile()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(R.string.personal_info_username_missing, state.usernameError)
        assertEquals(R.string.personal_info_first_name_missing, state.firstNameError)
        assertEquals(R.string.personal_info_home_missing, state.homeAreaError)
        assertTrue(userRepository.getUser("user-1").isFailure)
      }

  @Test
  fun saveProfile_savesTheTextCleaned() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("\u200B@jamie")
        viewModel.onFirstNameChanged("Ja\u202Emie")
        viewModel.onLastNameChanged("Lee\t")
        viewModel.onHomeAreaChanged("Ouchy,\nLausanne")

        viewModel.saveProfile()
        advanceUntilIdle()

        val saved = userRepository.getUser("user-1").getOrThrow()
        assertEquals("jamie", saved.username)
        assertEquals("Jamie Lee", saved.name)
        assertEquals("Ouchy, Lausanne", saved.homeArea)
      }

  @Test
  fun onUsernameChanged_atTheLimit_neverKeepsHalfAnEmoji() {
    viewModel.onUsernameChanged("j".repeat(UserProfile.MAX_USERNAME_LENGTH - 1) + "\uD83D\uDC15")

    assertEquals(
        "j".repeat(UserProfile.MAX_USERNAME_LENGTH - 1),
        viewModel.uiState.value.username,
    )
  }

  private fun fillRequiredFields() {
    viewModel.onUsernameChanged("jamie")
    viewModel.onFirstNameChanged("Jamie")
    viewModel.onHomeAreaChanged("Lausanne")
  }

  @Test
  fun saveProfile_withAPhone_savesItWithoutSpacesAround() =
      runTest(testDispatcher) {
        fillRequiredFields()
        viewModel.onPhoneChanged(" +41 79 123 45 67 ")

        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals("+41 79 123 45 67", userRepository.getUser("user-1").getOrThrow().phone)
      }

  @Test
  fun saveProfile_withNoPhone_savesAnEmptyOne() =
      runTest(testDispatcher) {
        fillRequiredFields()
        viewModel.onPhoneChanged("   ")

        assertNull(viewModel.uiState.value.phoneError)
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals("", userRepository.getUser("user-1").getOrThrow().phone)
      }

  @Test
  fun savedPhone_canBeChangedAndRemoved() =
      runTest(testDispatcher) {
        userRepository.saveUser(savedProfile())
        val editing = viewModelFor(userRepository)
        advanceUntilIdle()
        assertEquals("+41 79 123 45 67", editing.uiState.value.phone)

        editing.onPhoneChanged("079 000 00 00")
        editing.saveProfile()
        advanceUntilIdle()
        assertEquals("079 000 00 00", userRepository.getUser("user-1").getOrThrow().phone)

        editing.onPhoneChanged("")
        editing.saveProfile()
        advanceUntilIdle()
        assertEquals("", userRepository.getUser("user-1").getOrThrow().phone)
      }

  @Test
  fun phoneChangedOnAnotherPhone_isKept_whenThisFormSavesOnlyANewName() =
      runTest(testDispatcher) {
        userRepository.saveUser(savedProfile())
        val editing = viewModelFor(userRepository)
        advanceUntilIdle()
        // The other phone saves a new phone number while this form is open
        userRepository.saveUser(savedProfile().copy(phone = "+41 78 000 00 00"))

        editing.onFirstNameChanged("Jo")
        editing.saveProfile()
        advanceUntilIdle()

        val saved = userRepository.getUser("user-1").getOrThrow()
        assertEquals("Jo Lee Curtis", saved.name)
        assertEquals("+41 78 000 00 00", saved.phone)
      }

  @Test
  fun invalidPhone_showsAnErrorAndIsNotSaved() =
      runTest(testDispatcher) {
        fillRequiredFields()
        listOf("079 abc", "+", "41+79", "079-123", "++41 79").forEach { invalid ->
          viewModel.onPhoneChanged(invalid)

          assertEquals(
              invalid,
              R.string.personal_info_phone_invalid,
              viewModel.uiState.value.phoneError,
          )
          assertFalse(invalid, viewModel.uiState.value.isFormComplete)
          viewModel.saveProfile()
          advanceUntilIdle()
        }

        assertEquals(0, userRepository.saveCalls)
      }

  @Test
  fun phoneLongerThanTheLimit_showsAnErrorAndIsNotSaved() =
      runTest(testDispatcher) {
        fillRequiredFields()
        val longest = "+" + "1".repeat(UserProfile.MAX_PHONE_LENGTH - 1)

        viewModel.onPhoneChanged(longest)
        assertNull(viewModel.uiState.value.phoneError)
        assertTrue(viewModel.uiState.value.isFormComplete)

        viewModel.onPhoneChanged(longest + "1")
        assertEquals(R.string.personal_info_phone_too_long, viewModel.uiState.value.phoneError)
        assertFalse(viewModel.uiState.value.isFormComplete)
        viewModel.saveProfile()
        advanceUntilIdle()
        assertEquals(0, userRepository.saveCalls)
      }

  @Test
  fun saveProfile_withWhitespaceRequiredFields_doesNotSave() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("   ")
        viewModel.onHomeAreaChanged("\t")

        assertFalse(viewModel.uiState.value.isFormComplete)
        viewModel.saveProfile()
        advanceUntilIdle()

        assertTrue(userRepository.getUser("user-1").isFailure)
        assertEquals(
            R.string.personal_info_first_name_missing,
            viewModel.uiState.value.firstNameError,
        )
        assertEquals(R.string.personal_info_home_missing, viewModel.uiState.value.homeAreaError)
      }

  @Test
  fun saveProfile_withValidFieldsPersistsTrimmedProfile() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged(" @jamie ")
        viewModel.onFirstNameChanged(" Jamie ")
        viewModel.onHomeAreaChanged(" Lausanne ")

        viewModel.saveProfile()
        advanceUntilIdle()

        val savedUser = userRepository.getUser("user-1").getOrThrow()
        assertEquals("jamie", savedUser.username)
        assertEquals("Jamie", savedUser.name)
        assertEquals("Lausanne", savedUser.homeArea)
        assertEquals("jamie@example.com", savedUser.email)
        assertTrue(viewModel.uiState.value.isSaved)
        assertFalse(viewModel.uiState.value.isSaving)
      }

  @Test
  fun saveProfile_doubleTapSavesOnlyOnce() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("Jamie")
        viewModel.onHomeAreaChanged("Lausanne")

        viewModel.saveProfile()
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(1, userRepository.saveCalls)
        assertTrue(viewModel.uiState.value.isSaved)
      }

  @Test
  fun saveProfile_whenRepositoryFails_showsAFixedMessage_whateverTheException() =
      runTest(testDispatcher) {
        // Lets the profile load finish first, so only the save fails
        advanceUntilIdle()
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("Jamie")
        viewModel.onHomeAreaChanged("Lausanne")

        listOf(IllegalStateException("PERMISSION_DENIED: internal detail"), IllegalStateException())
            .forEach { failure ->
              userRepository.failure = failure

              viewModel.saveProfile()
              advanceUntilIdle()

              val state = viewModel.uiState.value
              assertEquals(
                  PersonalInfoMessage.Text(PersonalInfoViewModel.SAVE_FAILED),
                  state.errorMessage,
              )
              assertFalse(state.isSaved)
              assertFalse(state.isSaving)
            }
      }

  @Test
  fun existingProfile_whenItCannotBeRead_isNotOverwritten_andTheButtonReadsItAgain() =
      runTest(testDispatcher) {
        val saved = savedProfile()
        userRepository.saveUser(saved)
        userRepository.failure = IllegalStateException("offline")
        val editViewModel = viewModelFor(userRepository)
        advanceUntilIdle()

        val failed = editViewModel.uiState.value
        assertEquals(
            PersonalInfoMessage.Text(PersonalInfoViewModel.PROFILE_LOAD_FAILED),
            failed.errorMessage,
        )
        assertFalse(failed.isEditing)
        assertTrue(failed.canSave)

        // Back online, the user fills the empty form and taps the button
        userRepository.failure = null
        editViewModel.onUsernameChanged("jamie")
        editViewModel.onFirstNameChanged("Someone")
        editViewModel.onHomeAreaChanged("Elsewhere")
        editViewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(saved, userRepository.getUser("user-1").getOrThrow())
        val reloaded = editViewModel.uiState.value
        assertTrue(reloaded.isEditing)
        assertEquals("Ouchy, Lausanne", reloaded.homeArea)
        assertNull(reloaded.errorMessage)
      }

  @Test
  fun saveProfile_beforeTheProfileHasLoaded_doesNotOverwriteIt() =
      runTest(testDispatcher) {
        val saved = savedProfile()
        userRepository.saveUser(saved)
        val editViewModel = viewModelFor(userRepository)

        // Tapped before the load has run: the form is still empty apart from what was typed
        editViewModel.onUsernameChanged("jamie")
        editViewModel.onFirstNameChanged("Someone")
        editViewModel.onHomeAreaChanged("Elsewhere")
        editViewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(saved, userRepository.getUser("user-1").getOrThrow())
      }

  @Test
  fun homeLocation_isEmptyAtFirst_andFollowsThePlacedPin() {
    assertNull(viewModel.uiState.value.homeLocation)

    viewModel.onHomeLocationChanged(Location(46.52, 6.63))

    assertEquals(Location(46.52, 6.63), viewModel.uiState.value.homeLocation)
  }

  @Test
  fun onSavedHandled_resetsSavedFlag() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("Jamie")
        viewModel.onHomeAreaChanged("Lausanne")
        viewModel.saveProfile()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSaved)

        viewModel.onSavedHandled()

        assertFalse(viewModel.uiState.value.isSaved)
      }

  @Test
  fun editingAfterSuccessfulSave_resetsSavedFlag() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("Jamie")
        viewModel.onHomeAreaChanged("Lausanne")
        viewModel.saveProfile()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSaved)

        viewModel.onHomeAreaChanged("Geneva")

        assertEquals("Geneva", viewModel.uiState.value.homeArea)
        assertFalse(viewModel.uiState.value.isSaved)
      }

  @Test
  fun canSave_staysTrueWithErrorMessage_soUserCanRetry() {
    val failed =
        PersonalInfoUiState(
            username = "jamie",
            name = "Jamie",
            homeArea = "Lausanne",
            errorMessage = PersonalInfoMessage.Text(PersonalInfoViewModel.SAVE_FAILED),
        )

    assertTrue(failed.canSave)
  }

  private fun savedProfile() =
      UserProfile(
          uid = "user-1",
          name = "Jamie Lee Curtis",
          phone = "+41 79 123 45 67",
          email = "jamie@example.com",
          homeArea = "Ouchy, Lausanne",
          homeLocation = Location(46.507, 6.627),
          alertRadiusKm = 10,
          username = "jamie",
      )

  private fun viewModelFor(userRepository: FakeUserRepository) =
      PersonalInfoViewModel(
          user = User(uid = "user-1", email = "jamie@example.com"),
          userRepository = userRepository,
      )

  private fun viewModelWithLocation(
      locationRepository: FakeLocationRepository,
      addressRepository: FakeAddressRepository? = null,
  ) =
      PersonalInfoViewModel(
          user = User(uid = "user-1", email = "jamie@example.com"),
          userRepository = userRepository,
          locationRepository = locationRepository,
          addressRepository = addressRepository,
      )

  @Test
  fun useCurrentLocation_placesTheHomePinAtTheDevicePosition() =
      runTest(testDispatcher) {
        val gpsViewModel = viewModelWithLocation(FakeLocationRepository(Location(46.52, 6.63)))

        gpsViewModel.useCurrentLocation()
        advanceUntilIdle()

        assertEquals(Location(46.52, 6.63), gpsViewModel.uiState.value.homeLocation)
        assertNull(gpsViewModel.uiState.value.errorMessage)
      }

  @Test
  fun useCurrentLocation_writesTheAreaNameInTheHomeAreaField() =
      runTest(testDispatcher) {
        val gpsViewModel =
            viewModelWithLocation(
                FakeLocationRepository(),
                FakeAddressRepository("Ouchy, Lausanne"),
            )

        gpsViewModel.useCurrentLocation()
        advanceUntilIdle()

        assertEquals("Ouchy, Lausanne", gpsViewModel.uiState.value.homeArea)
      }

  @Test
  fun useCurrentLocation_whenNoPlaceNameIsFound_placesThePinAndKeepsTheTypedArea() =
      runTest(testDispatcher) {
        val addressRepository =
            FakeAddressRepository().apply { failure = NoSuchElementException("No place name") }
        val gpsViewModel = viewModelWithLocation(FakeLocationRepository(), addressRepository)
        gpsViewModel.onHomeAreaChanged("Flon")

        gpsViewModel.useCurrentLocation()
        advanceUntilIdle()

        assertEquals("Flon", gpsViewModel.uiState.value.homeArea)
        assertEquals(
            FakeLocationRepository.DEFAULT_LOCATION,
            gpsViewModel.uiState.value.homeLocation,
        )
      }

  @Test
  fun useCurrentLocation_whenNoPositionIsFound_keepsThePinAndShowsAnError() =
      runTest(testDispatcher) {
        val locationRepository =
            FakeLocationRepository().apply { failure = LocationException.Unavailable() }
        val gpsViewModel = viewModelWithLocation(locationRepository)

        gpsViewModel.useCurrentLocation()
        advanceUntilIdle()

        assertNull(gpsViewModel.uiState.value.homeLocation)
        assertEquals(
            PersonalInfoMessage.Text(PersonalInfoViewModel.LOCATION_UNAVAILABLE),
            gpsViewModel.uiState.value.errorMessage,
        )
      }

  @Test
  fun useCurrentLocation_withoutLocationRepository_doesNothing() =
      runTest(testDispatcher) {
        val before = viewModel.uiState.value

        viewModel.useCurrentLocation()
        advanceUntilIdle()

        assertEquals(before, viewModel.uiState.value)
      }

  @Test
  fun onLocationPermissionDenied_showsAnError() {
    viewModel.onLocationPermissionDenied()

    assertEquals(
        PersonalInfoMessage.Text(PersonalInfoViewModel.LOCATION_PERMISSION_DENIED),
        viewModel.uiState.value.errorMessage,
    )
  }

  @Test
  fun existingProfile_fillsTheFormForEditing() =
      runTest(testDispatcher) {
        userRepository.saveUser(
            UserProfile(
                uid = "user-1",
                name = "Jamie Lee Curtis",
                email = "jamie@example.com",
                homeArea = "Ouchy, Lausanne",
                homeLocation = Location(46.507, 6.627),
                alertRadiusKm = 10,
                username = "jamie",
            )
        )
        val editViewModel =
            PersonalInfoViewModel(
                user = User(uid = "user-1", email = "jamie@example.com"),
                userRepository = userRepository,
            )
        advanceUntilIdle()

        val state = editViewModel.uiState.value
        assertTrue(state.isEditing)
        assertEquals("jamie", state.username)
        assertEquals("Jamie", state.firstName)
        assertEquals("Lee Curtis", state.lastName)
        assertEquals("Ouchy, Lausanne", state.homeArea)
        assertEquals(Location(46.507, 6.627), state.homeLocation)
        assertEquals(10, state.alertRadiusKm)
        assertTrue(state.canSave)
      }

  @Test
  fun newUser_startsWithAnEmptyFormForCreating() =
      runTest(testDispatcher) {
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isEditing)
        assertEquals("", viewModel.uiState.value.firstName)
      }

  @Test
  fun saveProfile_savesTheHomePinAndTheRadius() =
      runTest(testDispatcher) {
        viewModel.onUsernameChanged("jamie")
        viewModel.onFirstNameChanged("Jamie")
        viewModel.onHomeAreaChanged("Lausanne")
        viewModel.onHomeLocationChanged(Location(46.52, 6.63))
        viewModel.onAlertRadiusChanged(5)

        viewModel.saveProfile()
        advanceUntilIdle()

        val saved = userRepository.getUser("user-1").getOrThrow()
        assertEquals(Location(46.52, 6.63), saved.homeLocation)
        assertEquals(5, saved.alertRadiusKm)
      }

  @Test
  fun onPhotoSelected_showsThenRemovesThePhoto() {
    viewModel.onPhotoSelected("content://photos/1")
    assertEquals("content://photos/1", viewModel.uiState.value.photoUri)

    viewModel.onPhotoSelected(null)

    assertNull(viewModel.uiState.value.photoUri)
  }

  @Test
  fun saveProfile_uploadsANewPhotoBeforeSaving() =
      runTest(testDispatcher) {
        val photoRepository = FakePhotoRepository()
        val photoViewModel =
            PersonalInfoViewModel(
                user = User(uid = "user-1", email = "jamie@example.com"),
                userRepository = userRepository,
                photoRepository = photoRepository,
            )
        photoViewModel.onUsernameChanged("jamie")
        photoViewModel.onFirstNameChanged("Jamie")
        photoViewModel.onHomeAreaChanged("Lausanne")
        photoViewModel.onPhotoSelected("content://photos/me")

        photoViewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(
            "content://photos/me",
            photoRepository.uploadedPhotos[photoRepository.profilePhotoUrl("user-1")],
        )
        assertTrue(photoViewModel.uiState.value.isSaved)
      }

  @Test
  fun saveProfile_whenThePhotoCannotBeUploaded_keepsTheFormAndSaysSo() =
      runTest(testDispatcher) {
        val photoRepository = FakePhotoRepository().apply { failure = Exception("offline") }
        val photoViewModel =
            PersonalInfoViewModel(
                user = User(uid = "user-1", email = "jamie@example.com"),
                userRepository = userRepository,
                photoRepository = photoRepository,
            )
        photoViewModel.onUsernameChanged("jamie")
        photoViewModel.onFirstNameChanged("Jamie")
        photoViewModel.onHomeAreaChanged("Lausanne")
        photoViewModel.onPhotoSelected("content://photos/me")

        photoViewModel.saveProfile()
        advanceUntilIdle()

        val state = photoViewModel.uiState.value
        assertEquals(
            PersonalInfoMessage.Text(PersonalInfoViewModel.PHOTO_UPLOAD_FAILED),
            state.errorMessage,
        )
        assertFalse(state.isSaved)
        assertTrue(userRepository.getUser("user-1").isFailure)
      }

  // #687: a refused photo says why, so the user can pick another one

  @Test
  fun saveProfile_withARefusedPhoto_keepsTheFormAndShowsTheReason() =
      runTest(testDispatcher) {
        val refusals =
            mapOf(
                PhotoTooSmallException("content://photos/me", 40, 40) to R.string.photo_too_small,
                PhotoTooNarrowException("content://photos/me", 4000, 200) to
                    R.string.photo_too_narrow,
                NotAnImageException("content://photos/me") to R.string.photo_not_an_image,
            )
        refusals.forEach { (refusal, message) ->
          val photoRepository = FakePhotoRepository().apply { failure = refusal }
          val photoViewModel =
              PersonalInfoViewModel(
                  user = User(uid = "user-1", email = "jamie@example.com"),
                  userRepository = userRepository,
                  photoRepository = photoRepository,
              )
          photoViewModel.onUsernameChanged("jamie")
          photoViewModel.onFirstNameChanged("Jamie")
          photoViewModel.onHomeAreaChanged("Lausanne")
          photoViewModel.onPhotoSelected("content://photos/me")

          photoViewModel.saveProfile()
          advanceUntilIdle()

          val state = photoViewModel.uiState.value
          assertEquals(PersonalInfoMessage.Resource(message), state.errorMessage)
          assertFalse(state.isSaved)
        }
        assertTrue(userRepository.getUser("user-1").isFailure)
      }

  @Test
  fun saveProfile_deletesTheSavedPhotoOnlyOnceItIsRemoved() =
      runTest(testDispatcher) {
        val (photoRepository, editing) = editingWithASavedPhoto()
        val photoUrl = photoRepository.profilePhotoUrl("user-1")

        // Saving with the photo kept leaves it in place
        editing.onHomeAreaChanged("Pully")
        editing.saveProfile()
        advanceUntilIdle()
        assertTrue(photoRepository.uploadedPhotos.containsKey(photoUrl))

        editing.onPhotoSelected(null)
        editing.saveProfile()
        advanceUntilIdle()

        assertFalse(photoRepository.uploadedPhotos.containsKey(photoUrl))
        assertTrue(editing.uiState.value.isSaved)
      }

  @Test
  fun saveProfile_whenTheRemovedPhotoCannotBeDeleted_keepsTheFormAndSaysSo() =
      runTest(testDispatcher) {
        val (photoRepository, editing) = editingWithASavedPhoto()
        val savesBefore = userRepository.saveCalls
        photoRepository.failure = Exception("offline")

        editing.onPhotoSelected(null)
        editing.saveProfile()
        advanceUntilIdle()

        val state = editing.uiState.value
        assertEquals(
            PersonalInfoMessage.Text(PersonalInfoViewModel.PHOTO_DELETE_FAILED),
            state.errorMessage,
        )
        assertFalse(state.isSaved)
        assertFalse(state.isSaving)
        assertEquals("the profile is not saved", savesBefore, userRepository.saveCalls)
      }

  private val ouchy = AddressSuggestion("Ouchy, Lausanne", Location(46.507, 6.627))
  private val flon = AddressSuggestion("Flon, Lausanne", Location(46.521, 6.629))

  private fun viewModelWithAddresses(addressRepository: FakeAddressRepository) =
      PersonalInfoViewModel(
          user = User(uid = "user-1", email = "jamie@example.com"),
          userRepository = userRepository,
          addressRepository = addressRepository,
      )

  @Test
  fun typingTheHomeArea_proposesMatchingPlacesAfterTheDebounce() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = listOf(ouchy, flon))
        val typing = viewModelWithAddresses(addresses)
        advanceUntilIdle()

        typing.onHomeAreaChanged("Lau")
        advanceTimeBy(PersonalInfoViewModel.SUGGESTION_DEBOUNCE_MS - 1)
        runCurrent()
        assertTrue("no search before the debounce", addresses.suggestQueries.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("Lau"), addresses.suggestQueries)
        assertEquals(listOf(ouchy, flon), typing.uiState.value.addressSuggestions)
        assertFalse(typing.uiState.value.isNoPlaceFound)
      }

  @Test
  fun typingFast_searchesOnlyTheLastText() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = listOf(ouchy))
        val typing = viewModelWithAddresses(addresses)
        advanceUntilIdle()

        typing.onHomeAreaChanged("Lau")
        advanceTimeBy(100)
        typing.onHomeAreaChanged("Laus")
        advanceTimeBy(100)
        typing.onHomeAreaChanged("Lausa")
        advanceUntilIdle()

        assertEquals(listOf("Lausa"), addresses.suggestQueries)
      }

  @Test
  fun typingUnderThreeCharacters_proposesNothingAndClosesTheSuggestions() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = listOf(ouchy))
        val typing = viewModelWithAddresses(addresses)
        typing.onHomeAreaChanged("Lau")
        advanceUntilIdle()
        assertEquals(listOf(ouchy), typing.uiState.value.addressSuggestions)

        typing.onHomeAreaChanged("La ")
        advanceUntilIdle()

        assertEquals(listOf("Lau"), addresses.suggestQueries)
        assertTrue(typing.uiState.value.addressSuggestions.isEmpty())
        assertFalse(typing.uiState.value.isNoPlaceFound)
      }

  @Test
  fun typingAgain_hidesThePreviousSuggestionsUntilTheNewSearchAnswers() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = listOf(ouchy))
        val typing = viewModelWithAddresses(addresses)
        typing.onHomeAreaChanged("Lau")
        advanceUntilIdle()
        assertEquals(listOf(ouchy), typing.uiState.value.addressSuggestions)

        addresses.suggestions = listOf(flon)
        typing.onHomeAreaChanged("Flo")
        runCurrent()
        assertTrue("old results hidden", typing.uiState.value.addressSuggestions.isEmpty())

        advanceUntilIdle()
        assertEquals(listOf(flon), typing.uiState.value.addressSuggestions)
      }

  @Test
  fun typingAgain_hidesThePreviousNoPlaceFound() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = emptyList())
        val typing = viewModelWithAddresses(addresses)
        typing.onHomeAreaChanged("Xyzzy")
        advanceUntilIdle()
        assertTrue(typing.uiState.value.isNoPlaceFound)

        typing.onHomeAreaChanged("Lausanne")
        runCurrent()

        assertFalse(typing.uiState.value.isNoPlaceFound)
      }

  @Test
  fun typingAPlaceThatDoesNotExist_saysNoPlaceIsFound() =
      runTest(testDispatcher) {
        val typing = viewModelWithAddresses(FakeAddressRepository(suggestions = emptyList()))

        typing.onHomeAreaChanged("Xyzzy")
        advanceUntilIdle()

        assertTrue(typing.uiState.value.addressSuggestions.isEmpty())
        assertTrue(typing.uiState.value.isNoPlaceFound)
      }

  @Test
  fun typingOffline_closesTheSuggestionsWithoutAnError() =
      runTest(testDispatcher) {
        val addresses =
            FakeAddressRepository(suggestions = listOf(ouchy)).apply {
              failure = java.io.IOException("offline")
            }
        val typing = viewModelWithAddresses(addresses)

        typing.onHomeAreaChanged("Lausanne")
        advanceUntilIdle()

        val state = typing.uiState.value
        assertTrue(state.addressSuggestions.isEmpty())
        assertFalse(state.isNoPlaceFound)
        assertNull(state.errorMessage)
        assertEquals("Lausanne", state.homeArea)
      }

  @Test
  fun suggestions_areSearchedAroundTheHomePin() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = listOf(ouchy))
        val typing = viewModelWithAddresses(addresses)
        typing.onHomeLocationChanged(Location(46.52, 6.63))

        typing.onHomeAreaChanged("Flon")
        advanceUntilIdle()

        assertEquals(Location(46.52, 6.63), addresses.lastSuggestNear)
      }

  @Test
  fun pickingASuggestion_fillsTheFieldMovesThePinAndClosesTheSuggestions() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = listOf(ouchy, flon))
        val typing = viewModelWithAddresses(addresses)
        typing.onHomeAreaChanged("Lau")
        advanceUntilIdle()

        typing.onSuggestionPicked(flon)
        advanceUntilIdle()

        val state = typing.uiState.value
        assertEquals("Flon, Lausanne", state.homeArea)
        assertEquals(flon.location, state.homeLocation)
        assertTrue(state.addressSuggestions.isEmpty())
        assertEquals("picking does not search again", listOf("Lau"), addresses.suggestQueries)
      }

  @Test
  fun pickingASuggestion_beforeThePendingSearchEnds_keepsTheSuggestionsClosed() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = listOf(ouchy, flon))
        val typing = viewModelWithAddresses(addresses)
        typing.onHomeAreaChanged("Lau")
        advanceUntilIdle()

        typing.onHomeAreaChanged("Laus")
        typing.onSuggestionPicked(ouchy)
        advanceUntilIdle()

        assertTrue(typing.uiState.value.addressSuggestions.isEmpty())
        assertEquals(listOf("Lau"), addresses.suggestQueries)
      }

  @Test
  fun placingThePinDuringAPendingSearch_keepsTheSuggestionsClosed() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository(suggestions = emptyList())
        val typing = viewModelWithAddresses(addresses)
        advanceUntilIdle()

        typing.onHomeAreaChanged("Lausanne")
        typing.onHomeLocationChanged(Location(46.52, 6.63))
        advanceUntilIdle()

        val state = typing.uiState.value
        assertTrue("the pending search is cancelled", addresses.suggestQueries.isEmpty())
        assertFalse(state.isNoPlaceFound)
        assertTrue(state.addressSuggestions.isEmpty())
        assertEquals("Lausanne", state.homeArea)
      }

  @Test
  fun placingThePin_closesOpenSuggestions() =
      runTest(testDispatcher) {
        val typing = viewModelWithAddresses(FakeAddressRepository(suggestions = listOf(ouchy)))
        typing.onHomeAreaChanged("Lau")
        advanceUntilIdle()
        assertEquals(listOf(ouchy), typing.uiState.value.addressSuggestions)

        typing.onHomeLocationChanged(Location(46.52, 6.63))

        assertTrue(typing.uiState.value.addressSuggestions.isEmpty())
        assertEquals(Location(46.52, 6.63), typing.uiState.value.homeLocation)
      }

  @Test
  fun useCurrentLocation_writesTheAreaWithoutProposingPlaces() =
      runTest(testDispatcher) {
        val addresses = FakeAddressRepository("Ouchy, Lausanne", suggestions = listOf(flon))
        val gpsViewModel = viewModelWithLocation(FakeLocationRepository(), addresses)

        gpsViewModel.useCurrentLocation()
        advanceUntilIdle()

        assertEquals("Ouchy, Lausanne", gpsViewModel.uiState.value.homeArea)
        assertTrue(gpsViewModel.uiState.value.addressSuggestions.isEmpty())
        assertTrue(addresses.suggestQueries.isEmpty())
      }

  /** A saved profile with a profile photo, loaded in a ViewModel for editing. */
  private suspend fun TestScope.editingWithASavedPhoto():
      Pair<FakePhotoRepository, PersonalInfoViewModel> {
    val photoRepository = FakePhotoRepository()
    photoRepository.uploadProfilePhoto("user-1", "content://photos/old").getOrThrow()
    userRepository.saveUser(savedProfile()).getOrThrow()
    val editing =
        PersonalInfoViewModel(
            user = User(uid = "user-1", email = "jamie@example.com"),
            userRepository = userRepository,
            photoRepository = photoRepository,
        )
    advanceUntilIdle()
    assertTrue("the profile is loaded for editing", editing.uiState.value.isEditing)
    return photoRepository to editing
  }
}
