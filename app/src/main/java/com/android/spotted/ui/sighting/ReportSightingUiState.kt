// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.sighting

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.ui.components.UiText

data class NearbyAlertOption(
    val alertId: String,
    val petName: String,
    val species: Species,
    val photoUrl: String? = null,
)

/** A message shown under the form, from strings.xml. */
sealed interface ReportSightingMessage {
  data class Resource(@StringRes val id: Int) : ReportSightingMessage

  /** One message per line, e.g. each reason a sighting is refused. */
  data class Lines(val lines: List<UiText>) : ReportSightingMessage {
    constructor(line: UiText) : this(listOf(line))
  }
}

/** Where the check that the sighting photo shows an animal is at. */
enum class PhotoCheck {
  NONE,
  CHECKING,
  ANIMAL,
  NO_ANIMAL,
}

data class ReportSightingUiState(
    val selectedSpecies: Species? = null,
    val selectedAlertId: String? = null,
    val isAlertPreselected: Boolean = false,
    val isNoMatchingAlertSelected: Boolean = false,
    val location: Location? = null,
    val direction: Int? = null,
    val locationAddress: UiText = UiText(R.string.report_sighting_location_tap_to_set),
    val photoUri: String? = null,
    val detectedSpecies: Species? = null,
    val nearbyAlerts: List<NearbyAlertOption> = emptyList(),
    val isNearbyAlertsLoaded: Boolean = false,
    val isOffline: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: ReportSightingMessage? = null,
    val submitted: Boolean = false,
    /** Sent while offline: kept on the phone, and sent automatically once the network is back. */
    val savedOffline: Boolean = false,
    val photoCheck: PhotoCheck = PhotoCheck.NONE,
    /** The camera app could not open: the user is told to pick from the gallery instead. */
    val cameraUnavailable: Boolean = false,
    val activities: Set<AnimalActivity> = emptySet(),
    val conditions: Set<AnimalCondition> = emptySet(),
    val reactions: Set<AnimalReaction> = emptySet(),
    val placeType: PlaceType = PlaceType.UNKNOWN,
    val collar: CollarStatus = CollarStatus.UNKNOWN,
) {
  val canSubmit: Boolean
    get() =
        selectedSpecies != null &&
            location != null &&
            (selectedAlertId != null || isNoMatchingAlertSelected) &&
            photoCheck != PhotoCheck.CHECKING &&
            photoCheck != PhotoCheck.NO_ANIMAL &&
            !isSubmitting &&
            !submitted &&
            !savedOffline &&
            (!isNoMatchingAlertSelected || photoCheck == PhotoCheck.ANIMAL)

  /**
   * Without an alert to match, the photo is the only way an owner can recognise their pet, so it is
   * required; with an alert it stays optional.
   */
  val isPhotoMissing: Boolean
    get() = isNoMatchingAlertSelected && photoUri == null

  /**
   * How many optional details are chosen, shown on the folded "More details" row (#677): the
   * direction, each chip, and the place and collar unless unknown.
   */
  val detailsCount: Int
    get() =
        (if (direction != null) 1 else 0) +
            activities.size +
            conditions.size +
            reactions.size +
            (if (placeType != PlaceType.UNKNOWN) 1 else 0) +
            (if (collar != CollarStatus.UNKNOWN) 1 else 0)
}
