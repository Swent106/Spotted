// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.personalinfo

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.location.AddressSuggestion
import com.android.spotted.model.user.UserProfile

data class PersonalInfoUiState(
    val username: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val name: String = "",
    val email: String = "",
    /** Optional: shown to people who scan the user's pet tags, if turned on for that tag. */
    val phone: String = "",
    val homeArea: String = "",
    /** Home pin placed on the map picker; lost pets are searched around it. */
    val homeLocation: Location? = null,
    /** Places matching the home area being typed, shown under the field; empty hides them. */
    val addressSuggestions: List<AddressSuggestion> = emptyList(),
    /** True when the home area being typed matches no place: the View says so under the field. */
    val isNoPlaceFound: Boolean = false,
    /** Profile photo: the saved one, or one just picked or taken, uploaded when saving. */
    val photoUri: String? = null,
    /** True when the user already has a profile: the form then edits it instead of creating it. */
    val isEditing: Boolean = false,
    /** True when the saved profile couldn't be read: the button then reads it again. */
    val isProfileLoadFailed: Boolean = false,
    val alertRadiusKm: Int = DEFAULT_ALERT_RADIUS_KM,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val isSignedOut: Boolean = false,
    val errorMessage: String? = null,
) {
  /** [username] as it is saved: without spaces around it or the "@" typed in front of it. */
  val cleanUsername: String
    get() = username.trim().removePrefix("@").trim()

  /** [phone] as it is saved: without spaces around it; empty when the user has no number. */
  val cleanPhone: String
    get() = phone.trim()

  /**
   * Why the phone number is refused, shown under it as soon as it is typed; `null` when it is empty
   * or valid. Only digits, spaces and a leading "+", within the Firestore rules' limit.
   */
  @get:StringRes
  val phoneError: Int?
    get() =
        when {
          !PHONE_FORMAT.matches(cleanPhone) -> R.string.personal_info_phone_invalid
          cleanPhone.length > MAX_PHONE_LENGTH -> R.string.personal_info_phone_too_long
          else -> null
        }

  /** Whether the button can be tapped: to save the form, or to read the profile again. */
  val canSave: Boolean
    get() =
        (isProfileLoadFailed ||
            (cleanUsername.isNotEmpty() &&
                name.isNotBlank() &&
                homeArea.isNotBlank() &&
                phoneError == null)) && !isSaving && !isSignedOut

  companion object {
    val ALERT_RADIUS_OPTIONS_KM = listOf(1, 3, 5, 10)
    const val DEFAULT_ALERT_RADIUS_KM = UserProfile.DEFAULT_ALERT_RADIUS_KM
    const val MAX_PHONE_LENGTH = UserProfile.MAX_PHONE_LENGTH
    /** Empty, or digits and spaces with an optional leading "+". */
    private val PHONE_FORMAT = Regex("""^(\+?[0-9 ]*[0-9][0-9 ]*)?$""")
  }
}
