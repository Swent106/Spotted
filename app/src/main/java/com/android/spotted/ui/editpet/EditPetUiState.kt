// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.editpet

import androidx.annotation.StringRes
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.ui.components.PetDetailsInput

data class EditPetUiState(
    val name: String = "",
    val species: Species? = null,
    val breed: String = "",
    val breedId: String? = null,
    /** The photos, cover first: stored URLs, and URIs on this device for the ones not saved yet. */
    val photoUris: List<String> = emptyList(),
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
            !tooManyAllergies

  /** False once the pet has [Pet.MAX_PHOTOS] photos. */
  val canAddPhoto: Boolean
    get() = photoUris.size < Pet.MAX_PHOTOS

  /**
   * More allergies than [Pet.MAX_ALLERGIES], which the Firestore rules refuse. The name and
   * description are cut while typing, but the allergies are not, so the owner must remove some.
   */
  val tooManyAllergies: Boolean
    get() = allergies.size > Pet.MAX_ALLERGIES
}
