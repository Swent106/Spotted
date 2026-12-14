// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.personalinfo

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.android.spotted.R
import com.android.spotted.data.location.AddressRepositoryGeocoder
import com.android.spotted.data.location.LocationRepositoryProvider
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.Location
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.auth.User
import com.android.spotted.model.location.AddressRepository
import com.android.spotted.model.location.AddressSuggestion
import com.android.spotted.model.location.LocationRepository
import com.android.spotted.model.photo.InvalidPhotoException
import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoRepository
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
import com.android.spotted.model.user.UserProfile
import com.android.spotted.model.user.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PersonalInfoViewModel(
    private val user: User?,
    private val userRepository: UserRepository,
    private val locationRepository: LocationRepository? = null,
    private val addressRepository: AddressRepository? = null,
    private val photoRepository: PhotoRepository? = null,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(
          PersonalInfoUiState(email = user?.email.orEmpty(), isSignedOut = user == null)
      )
  val uiState: StateFlow<PersonalInfoUiState> = _uiState.asStateFlow()

  private var profileLoad: Job? = null
  private var suggestionSearch: Job? = null

  init {
    loadExistingProfile()
  }

  /**
   * Fills the form with the saved profile, if there is one, so editing it doesn't start from empty
   * fields. A new user has no profile yet: the form then stays empty. If the profile can't be read,
   * the form must not look like a new user's, or saving it would overwrite the real profile.
   */
  private fun loadExistingProfile() {
    val signedInUser = user ?: return
    profileLoad = viewModelScope.launch {
      val profile =
          userRepository.getUser(signedInUser.uid).getOrElse { failure ->
            // The repository reports a missing profile as NoSuchElementException
            if (failure !is NoSuchElementException) {
              _uiState.update {
                it.copy(
                    isProfileLoadFailed = true,
                    errorMessage = PersonalInfoMessage.Text(PROFILE_LOAD_FAILED),
                )
              }
            }
            return@launch
          }
      // The name is saved as one string: the first word is the first name, the rest the last
      // name
      val firstName = profile.name.substringBefore(' ')
      val lastName = profile.name.substringAfter(' ', missingDelimiterValue = "")
      _uiState.update {
        it.copy(
            username = profile.username,
            firstName = firstName,
            lastName = lastName,
            name = profile.name,
            phone = profile.phone,
            homeArea = profile.homeArea,
            homeLocation = profile.homeLocation,
            alertRadiusKm = profile.alertRadiusKm,
            // Shows the current photo; it is only uploaded again if the user picks another one
            photoUri = photoRepository?.profilePhotoUrl(signedInUser.uid),
            isEditing = true,
        )
      }
    }
  }

  /** Longer input is cut, so the saved username always fits the Firestore rules. */
  fun onUsernameChanged(username: String) {
    _uiState.update {
      it.copy(
          username = username.take(UserProfile.MAX_USERNAME_LENGTH),
          isSaved = false,
          errorMessage = null,
      )
    }
  }

  /** First and last name are edited separately but saved together as [PersonalInfoUiState.name]. */
  fun onFirstNameChanged(firstName: String) {
    _uiState.update {
      it.copy(
          firstName = firstName,
          name = fullName(firstName, it.lastName),
          isSaved = false,
          errorMessage = null,
      )
    }
  }

  fun onLastNameChanged(lastName: String) {
    _uiState.update {
      it.copy(
          lastName = lastName,
          name = fullName(it.firstName, lastName),
          isSaved = false,
          errorMessage = null,
      )
    }
  }

  /**
   * Optional. Not cut when too long, unlike the username: the field says what is wrong instead, and
   * the form can't be saved until it is fixed.
   */
  fun onPhoneChanged(phone: String) {
    _uiState.update { it.copy(phone = phone, isSaved = false, errorMessage = null) }
  }

  fun onAlertRadiusChanged(radiusKm: Int) {
    if (radiusKm !in PersonalInfoUiState.ALERT_RADIUS_OPTIONS_KM) return
    _uiState.update { it.copy(alertRadiusKm = radiusKm, isSaved = false) }
  }

  private fun fullName(firstName: String, lastName: String): String =
      listOf(firstName.trim(), lastName.trim()).filter { it.isNotEmpty() }.joinToString(" ")

  /**
   * Updates the home area as typed and, once the user stops typing for [SUGGESTION_DEBOUNCE_MS],
   * looks for matching places to show under the field. Under [MIN_SUGGESTION_QUERY_LENGTH]
   * characters, nothing is proposed.
   */
  fun onHomeAreaChanged(homeArea: String) {
    _uiState.update { it.copy(homeArea = homeArea, isSaved = false, errorMessage = null) }
    searchSuggestions(homeArea.trim())
  }

  /**
   * Fills the home area with the picked [suggestion], moves the pin there and closes the
   * suggestions.
   */
  fun onSuggestionPicked(suggestion: AddressSuggestion) {
    fillHomeArea(suggestion.label, suggestion.location)
  }

  private fun searchSuggestions(query: String) {
    // Each keystroke restarts the wait, so only the last text typed is searched
    suggestionSearch?.cancel()
    // The previous results belong to the previous text: hide them while the new search runs, so
    // the user can't pick a place that doesn't match what is typed
    closeSuggestions()
    val repository = addressRepository
    if (repository == null || query.length < MIN_SUGGESTION_QUERY_LENGTH) return
    suggestionSearch = viewModelScope.launch {
      delay(SUGGESTION_DEBOUNCE_MS)
      repository
          .suggest(query, near = _uiState.value.homeLocation)
          .fold(
              onSuccess = { places ->
                _uiState.update {
                  it.copy(addressSuggestions = places, isNoPlaceFound = places.isEmpty())
                }
              },
              // Offline or geocoder error: the user can still type the area and tap the map
              onFailure = { closeSuggestions() },
          )
    }
  }

  private fun closeSuggestions() {
    _uiState.update { it.copy(addressSuggestions = emptyList(), isNoPlaceFound = false) }
  }

  /**
   * Writes [homeArea] in the field without proposing places for it, and moves the pin to [location]
   * when given.
   */
  private fun fillHomeArea(homeArea: String, location: Location? = null) {
    suggestionSearch?.cancel()
    _uiState.update {
      it.copy(
          homeArea = homeArea,
          homeLocation = location ?: it.homeLocation,
          addressSuggestions = emptyList(),
          isNoPlaceFound = false,
          isSaved = false,
          errorMessage = null,
      )
    }
  }

  /**
   * Places the home pin at [location], as tapped on the map picker. Saved with the profile: lost
   * pets are searched around it. Placing the pin by hand also closes the address suggestions and
   * cancels a pending search, so the map does not move under the user's finger.
   */
  fun onHomeLocationChanged(location: Location) {
    suggestionSearch?.cancel()
    _uiState.update {
      it.copy(
          homeLocation = location,
          addressSuggestions = emptyList(),
          isNoPlaceFound = false,
          isSaved = false,
      )
    }
  }

  /** Shows the photo the user picked or took ([uri]), or removes it when null. */
  fun onPhotoSelected(uri: String?) {
    _uiState.update { it.copy(photoUri = uri, isSaved = false) }
  }

  /**
   * Places the home pin at the device's current position and writes its neighbourhood and city in
   * the home area field. The View calls it once the location permission is granted; if no position
   * is found, the user can still tap the map. If no place name is found, the pin is still placed
   * and the field is left as it was.
   */
  fun useCurrentLocation() {
    val repository = locationRepository ?: return
    _uiState.update { it.copy(errorMessage = null) }
    viewModelScope.launch {
      val location =
          repository.getCurrentLocation().getOrElse {
            _uiState.update {
              it.copy(errorMessage = PersonalInfoMessage.Text(LOCATION_UNAVAILABLE))
            }
            return@launch
          }
      onHomeLocationChanged(location)
      addressRepository?.areaName(location)?.onSuccess { name -> fillHomeArea(name) }
    }
  }

  /** Called by the View when the user refuses the location permission. */
  fun onLocationPermissionDenied() {
    _uiState.update { it.copy(errorMessage = PersonalInfoMessage.Text(LOCATION_PERMISSION_DENIED)) }
  }

  /**
   * Saves the form as the user's profile. If the saved profile couldn't be read, this reads it
   * again instead, so the form never replaces a profile it didn't load. If a required field is
   * empty or a field too long, nothing is saved and the fields say why.
   */
  fun saveProfile() {
    if (!_uiState.value.canSave) return
    if (_uiState.value.isProfileLoadFailed) {
      _uiState.update { it.copy(isProfileLoadFailed = false, errorMessage = null) }
      loadExistingProfile()
      return
    }
    if (!_uiState.value.isFormComplete) {
      _uiState.update { it.copy(isMissingFieldsShown = true) }
      return
    }
    val signedInUser = user ?: return

    _uiState.update { it.copy(isSaving = true, errorMessage = null) }
    viewModelScope.launch {
      // Saving before the profile has loaded would overwrite it with what the form held then
      profileLoad?.join()
      val currentState = _uiState.value
      if (currentState.isProfileLoadFailed) {
        _uiState.update { it.copy(isSaving = false) }
        return@launch
      }
      val profile =
          UserProfile(
              uid = signedInUser.uid,
              name = currentState.name.trim(),
              phone = currentState.cleanPhone,
              email = signedInUser.email,
              homeArea = currentState.homeArea.trim(),
              homeLocation = currentState.homeLocation,
              alertRadiusKm = currentState.alertRadiusKm,
              username = currentState.cleanUsername,
          )

      // A photo just picked or taken is a local URI: upload it before saving the profile
      val photoUri = currentState.photoUri
      val repository = photoRepository
      if (
          repository != null &&
              photoUri != null &&
              photoUri != repository.profilePhotoUrl(signedInUser.uid)
      ) {
        repository.uploadProfilePhoto(signedInUser.uid, photoUri).onFailure { failure ->
          // A refused photo says why, so the user can pick another one
          val message =
              (failure as? InvalidPhotoException)?.let {
                PersonalInfoMessage.Resource(it.messageRes())
              } ?: PersonalInfoMessage.Text(PHOTO_UPLOAD_FAILED)
          _uiState.update { it.copy(isSaving = false, errorMessage = message) }
          return@launch
        }
      }
      // A removed photo is deleted too, or it would come back the next time the profile opens
      if (repository != null && photoUri == null && currentState.isEditing) {
        repository.deleteProfilePhoto(signedInUser.uid).onFailure {
          _uiState.update {
            it.copy(isSaving = false, errorMessage = PersonalInfoMessage.Text(PHOTO_DELETE_FAILED))
          }
          return@launch
        }
      }
      userRepository
          .saveUser(profile)
          .fold(
              onSuccess = { _uiState.update { it.copy(isSaving = false, isSaved = true) } },
              onFailure = {
                _uiState.update {
                  it.copy(
                      isSaving = false,
                      isSaved = false,
                      errorMessage = PersonalInfoMessage.Text(SAVE_FAILED),
                  )
                }
              },
          )
    }
  }

  /** Called by the View once it has navigated away, so coming back does not navigate again. */
  fun onSavedHandled() {
    _uiState.update { it.copy(isSaved = false) }
  }

  /** What the user is told when the photo they picked is refused. */
  @StringRes
  private fun InvalidPhotoException.messageRes(): Int =
      when (this) {
        is NotAnImageException -> R.string.photo_not_an_image
        is PhotoTooSmallException -> R.string.photo_too_small
        is PhotoTooNarrowException -> R.string.photo_too_narrow
      }

  companion object {
    const val MIN_SUGGESTION_QUERY_LENGTH = 3
    const val SUGGESTION_DEBOUNCE_MS = 300L
    const val PROFILE_LOAD_FAILED =
        "Couldn't load your profile. Check your connection, then tap the button to try again."
    const val SAVE_FAILED = "Couldn't save your profile. Please try again."
    const val PHOTO_UPLOAD_FAILED =
        "Couldn't upload your photo. Try again, or remove it to save without one."
    const val PHOTO_DELETE_FAILED = "Couldn't remove your photo. Please try again."
    const val LOCATION_UNAVAILABLE =
        "Couldn't find your position. Tap the map to place your home instead."
    const val LOCATION_PERMISSION_DENIED =
        "Location permission denied. Tap the map to place your home instead."

    val Factory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
          override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            require(modelClass.isAssignableFrom(PersonalInfoViewModel::class.java))
            val application = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]

            return requireNotNull(
                modelClass.cast(
                    PersonalInfoViewModel(
                        user = AuthRepositoryProvider.authRepository.currentUser.value,
                        userRepository = UserRepositoryFirestore(),
                        locationRepository =
                            application?.let { LocationRepositoryProvider.create(it) },
                        addressRepository = application?.let { AddressRepositoryGeocoder(it) },
                        photoRepository = application?.let { PhotoRepositoryFirestore(it) },
                    )
                )
            )
          }
        }
  }
}
