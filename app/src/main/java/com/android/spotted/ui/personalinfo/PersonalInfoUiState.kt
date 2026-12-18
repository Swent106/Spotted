// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.personalinfo

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.location.AddressSuggestion
import com.android.spotted.model.text.cleanText
import com.android.spotted.model.user.UserProfile
import com.android.spotted.ui.components.UiText

/** A message shown under the form: a string from strings.xml, or text written in the code. */
sealed interface PersonalInfoMessage {
  data class Resource(@StringRes val id: Int) : PersonalInfoMessage

  data class Text(val text: UiText) : PersonalInfoMessage
}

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
    val errorMessage: PersonalInfoMessage? = null,

    /**
     * True once Save was tapped with a required field empty: each empty required field then says so
     * under it. Errors for text that is too long show right away.
     */
    val isMissingFieldsShown: Boolean = false,
) {
  /**
   * [username] as it is saved: cleaned ([cleanText]), without the "@" typed in front of it. Cleaned
   * first, so an "@" behind an invisible character is removed too.
   */
  val cleanUsername: String
    get() = cleanText(username, singleLine = true).removePrefix("@").trim()

  /** [name] (first and last name) as it is saved: see [cleanText]. */
  val cleanName: String
    get() = cleanText(name, singleLine = true)

  /** [homeArea] as it is saved: see [cleanText]. */
  val cleanHomeArea: String
    get() = cleanText(homeArea, singleLine = true)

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

  /**
   * Whether the button can be tapped: to save the form, or to read the profile again. It stays
   * enabled when a required field is empty, so that tapping it shows which one.
   */
  val canSave: Boolean
    get() = !isSaving && !isSignedOut

  /**
   * Whether the form can be saved: the required fields are filled, nothing is too long and the
   * optional phone number, if any, is valid.
   */
  val isFormComplete: Boolean
    get() =
        cleanUsername.isNotEmpty() &&
            cleanText(firstName, singleLine = true).isNotEmpty() &&
            cleanHomeArea.isNotEmpty() &&
            nameError == null &&
            homeAreaError == null &&
            phoneError == null

  /** Why the username is refused, shown under it; null when there's nothing to say. */
  @get:StringRes
  val usernameError: Int?
    get() = R.string.personal_info_username_missing.takeIf { isMissing(cleanUsername) }

  /** The first name is required; the last name is optional. */
  @get:StringRes
  val firstNameError: Int?
    get() = R.string.personal_info_first_name_missing.takeIf { isMissing(firstName) }

  /** The first and last name together, as saved in [name], must fit the Firestore rules. */
  @get:StringRes
  val nameError: Int?
    get() = R.string.personal_info_name_too_long.takeIf { cleanName.length > MAX_NAME_LENGTH }

  @get:StringRes
  val homeAreaError: Int?
    get() =
        when {
          isMissing(homeArea) -> R.string.personal_info_home_missing
          cleanHomeArea.length > MAX_HOME_AREA_LENGTH -> R.string.personal_info_home_too_long
          else -> null
        }

  /** Nothing visible in [value]: blank, or only invisible characters ([cleanText]). */
  private fun isMissing(value: String) =
      isMissingFieldsShown && cleanText(value, singleLine = true).isEmpty()

  companion object {
    val ALERT_RADIUS_OPTIONS_KM = listOf(1, 3, 5, 10)
    const val DEFAULT_ALERT_RADIUS_KM = UserProfile.DEFAULT_ALERT_RADIUS_KM
    const val MAX_NAME_LENGTH = UserProfile.MAX_NAME_LENGTH
    const val MAX_HOME_AREA_LENGTH = UserProfile.MAX_HOME_AREA_LENGTH
    const val MAX_PHONE_LENGTH = UserProfile.MAX_PHONE_LENGTH
    /** Empty, or digits and spaces with an optional leading "+". */
    private val PHONE_FORMAT = Regex("""^(\+?[0-9 ]*[0-9][0-9 ]*)?$""")
  }
}
