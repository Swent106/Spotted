// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.editpet

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.ui.components.PetDetailsInput

data class EditPetUiState(
    val name: String = "",
    val species: Species? = null,
    val breed: String = "",
    val breedId: String? = null,
    val photoUri: String? = null,
    val description: String = "",
    val birthYear: Int? = null,
    /** Why [birthYear] is refused (before 1950 or in the future); null when valid. */
    @StringRes val birthYearError: Int? = null,
    val details: PetDetailsInput = PetDetailsInput(),
    val allergies: List<String> = emptyList(),
    val behaviors: Set<Behavior> = emptySet(),
    val isLoading: Boolean = true,
    /** The pet could not be loaded: there is nothing to edit. */
    val loadFailed: Boolean = false,
    val saving: Boolean = false,
    /** The changes are saved; the View leaves the form. */
    val saved: Boolean = false,
    val deleted: Boolean = false,
    @StringRes val errorMessage: Int? = null,
) {
  val canSave: Boolean
    get() =
        !isLoading &&
            !loadFailed &&
            !saving &&
            !deleted &&
            name.isNotBlank() &&
            species != null &&
            birthYearError == null &&
            limitError == null

  /**
   * Why the pet is over one of the [Pet] limits, which the Firestore rules refuse; null when it
   * fits. Typing is cut at the limit, so it comes from a pet saved before the limits existed, or
   * from the allergies typed as a list.
   */
  val limitError: PetLimitError?
    get() =
        when {
          name.trim().length > Pet.MAX_NAME_LENGTH ->
              PetLimitError(R.string.pet_name_too_long, Pet.MAX_NAME_LENGTH)
          description.trim().length > Pet.MAX_NOTE_LENGTH ->
              PetLimitError(R.string.pet_description_too_long, Pet.MAX_NOTE_LENGTH)
          allergies.size > Pet.MAX_ALLERGIES ->
              PetLimitError(R.string.pet_too_many_allergies, Pet.MAX_ALLERGIES)
          else -> null
        }
}

/** A [Pet] limit that is exceeded: [messageRes] takes the [limit] as its argument. */
data class PetLimitError(@StringRes val messageRes: Int, val limit: Int)
