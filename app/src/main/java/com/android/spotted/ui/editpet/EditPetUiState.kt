// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.editpet

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.text.cleanText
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
    /**
     * The phone has no connection: deleting the pet first checks its open alerts and photos, which
     * the cache may not hold, then deletes them one by one, so it is disabled ([canDelete]) and
     * [deleteOfflineReason] says why. Saving stays possible.
     */
    val isOffline: Boolean = false,
    /**
     * The pet's photos, as loaded, that one of its closed alerts lists. Saving keeps them, since a
     * closed alert can't be changed: [removedPhotoStaysOnPastAlerts] tells the owner.
     */
    val photosOnPastAlerts: Set<String> = emptySet(),
) {
  /** A photo removed from the form stays on a closed alert of the pet: the form says so. */
  val removedPhotoStaysOnPastAlerts: Boolean
    get() = photosOnPastAlerts.any { it !in photoUris }

  /** The pet is loaded and can be deleted now: online, nothing in progress, not deleted yet. */
  val canDelete: Boolean
    get() = !isLoading && !loadFailed && !saving && !deleted && !isOffline

  /** Why deleting is disabled; null online, or when there is no pet to delete. */
  @get:StringRes
  val deleteOfflineReason: Int?
    get() =
        if (isOffline && !isLoading && !loadFailed && !deleted) R.string.edit_pet_delete_offline
        else null

  /** [name] as it is checked and saved: see [cleanText]. Empty when nothing visible is typed. */
  val cleanName: String
    get() = cleanText(name, singleLine = true)

  val canSave: Boolean
    get() =
        !isLoading &&
            !loadFailed &&
            !saving &&
            !deleted &&
            cleanName.isNotEmpty() &&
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
