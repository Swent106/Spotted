// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import com.android.spotted.R
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.text.cleanText
import com.android.spotted.ui.components.PetDetailsInput

/** The two pages of the form (Figma 03 then 03c): the pet first, then its optional details. */
enum class AddPetsStep {
  BASICS,
  DETAILS,
}

sealed interface AddPetsMessage {
  data class Resource(val id: Int, val arguments: List<Any> = emptyList()) : AddPetsMessage
}

data class AddPetsUiState(
    val name: String = "",
    val species: Species? = null,
    val breed: String = "",
    /** The photos, cover first: URIs on this device, uploaded when the pet is saved. */
    val photoUris: List<String> = emptyList(),
    val description: String = "",
    val allergies: List<String> = emptyList(),
    val behaviors: Set<Behavior> = emptySet(),
    /** Year of birth, or null when not given. */
    val birthYear: Int? = null,
    /** Why [birthYear] is refused (in the future, or before the allowed range); null when valid. */
    val birthYearError: AddPetsMessage? = null,
    /** Breed picked from the list of [species], or null; [breed] stays the free-text fallback. */
    val breedId: String? = null,
    val details: PetDetailsInput = PetDetailsInput(),
    /** The page shown; a new form always starts on [AddPetsStep.BASICS]. */
    val step: AddPetsStep = AddPetsStep.BASICS,
    val addedPets: List<Pet> = emptyList(),
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
    val needsSignIn: Boolean = false,
    val errorMessage: AddPetsMessage? = null,
) {
  /** [name] as it is checked and saved: see [cleanText]. Empty when nothing visible is typed. */
  val cleanName: String
    get() = cleanText(name, singleLine = true)

  /**
   * A name and a species are required to save a pet, and the birth year, if given, must be valid.
   */
  val canSave: Boolean
    get() = cleanName.isNotEmpty() && species != null && birthYearError == null && !isSaving

  /** False once the pet has [Pet.MAX_PHOTOS] photos. */
  val canAddPhoto: Boolean
    get() = photoUris.size < Pet.MAX_PHOTOS

  /** The step can end with an empty form, or with a complete one that is saved first. */
  val canFinish: Boolean
    get() = !isSaving && !isDone && (!hasFormInput || canSave)

  /**
   * "Save & continue" on the first page: like [canFinish], but only the name and the animal count,
   * so a refused birth year is fixed on the details page instead of locking the first one.
   */
  val canContinue: Boolean
    get() = !isSaving && !isDone && (!hasFormInput || (cleanName.isNotEmpty() && species != null))

  /**
   * Why the started pet can't be saved yet, shown above the buttons so they are never disabled
   * without a reason; null when there is nothing missing.
   */
  val missingField: AddPetsMessage?
    get() =
        when {
          !hasFormInput || isSaving -> null
          cleanName.isEmpty() -> AddPetsMessage.Resource(R.string.add_pets_missing_name)
          species == null ->
              AddPetsMessage.Resource(R.string.add_pets_missing_species, listOf(cleanName))
          else -> null
        }

  /** True when the user has started filling in the current pet. */
  val hasFormInput: Boolean
    get() =
        name.isNotBlank() ||
            species != null ||
            breed.isNotBlank() ||
            photoUris.isNotEmpty() ||
            description.isNotBlank() ||
            allergies.isNotEmpty() ||
            behaviors.isNotEmpty() ||
            birthYear != null ||
            breedId != null ||
            details.isSet
}
