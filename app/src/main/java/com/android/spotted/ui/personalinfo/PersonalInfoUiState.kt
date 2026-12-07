// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.personalinfo

import com.android.spotted.model.Location
import com.android.spotted.model.location.AddressSuggestion
import com.android.spotted.model.user.UserProfile
import com.android.spotted.model.wallet.isValidWalletAddress

data class PersonalInfoUiState(
    val username: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val name: String = "",
    val email: String = "",
    /** Not edited on this screen, but kept so that saving doesn't erase the stored phone. */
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
    /** Optional crypto wallet address, so owners can tip the user; empty when there is none. */
    val walletAddress: String = "",
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val isSignedOut: Boolean = false,
    val errorMessage: String? = null,
) {
  /** [username] as it is saved: without spaces around it or the "@" typed in front of it. */
  val cleanUsername: String
    get() = username.trim().removePrefix("@").trim()

  /** [walletAddress] as it is saved: without spaces around it. */
  val cleanWalletAddress: String
    get() = walletAddress.trim()

  /** False when a wallet address is typed but doesn't have the right shape: it can't be saved. */
  val isWalletAddressValid: Boolean
    get() = cleanWalletAddress.isEmpty() || isValidWalletAddress(cleanWalletAddress)

  /** Whether the button can be tapped: to save the form, or to read the profile again. */
  val canSave: Boolean
    get() =
        (isProfileLoadFailed ||
            (cleanUsername.isNotEmpty() &&
                name.isNotBlank() &&
                homeArea.isNotBlank() &&
                isWalletAddressValid)) && !isSaving && !isSignedOut

  companion object {
    val ALERT_RADIUS_OPTIONS_KM = listOf(1, 3, 5, 10)
    const val DEFAULT_ALERT_RADIUS_KM = UserProfile.DEFAULT_ALERT_RADIUS_KM
  }
}
