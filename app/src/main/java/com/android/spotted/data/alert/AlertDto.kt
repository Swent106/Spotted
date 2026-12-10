// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.alert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.model.alert.LossCause
import com.android.spotted.model.alert.LossEnvironment

internal data class LocationDto(val latitude: Double = 0.0, val longitude: Double = 0.0) {
  fun toDomain() = Location(latitude = latitude, longitude = longitude)
}

/** [FoundDetails] as stored in the `found` map of a closed alert. */
internal data class FoundDto(
    val location: LocationDto? = null,
    val how: String? = null,
    val condition: String? = null,
    val distanceKm: Double? = null,
    val durationMillis: Long? = null,
) {
  /** A missing or unknown (newer app) how or condition reads as UNKNOWN. */
  fun toDomain() =
      FoundDetails(
          location = location?.toDomain(),
          how = how.toEnumOr(FoundHow.entries, FoundHow.UNKNOWN),
          condition = condition.toEnumOr(FoundCondition.entries, FoundCondition.UNKNOWN),
          distanceKm = distanceKm,
          durationMillis = durationMillis,
      )
}

/** Farthest a pet can be found, half the Earth's circumference: same as `maxFoundDistanceKm()`. */
internal const val MAX_FOUND_DISTANCE_KM = 20_040.0

/**
 * The rules refuse an impossible distance, which would make the whole close fail: such a distance
 * is dropped instead, so the owner can always close the alert.
 */
internal fun FoundDetails.toDto() =
    FoundDto(
        location = location?.toDto(),
        how = how.name,
        condition = condition.name,
        distanceKm = distanceKm?.takeIf { it in 0.0..MAX_FOUND_DISTANCE_KM },
        durationMillis = durationMillis?.takeIf { it >= 0L },
    )

internal data class AlertDto(
    val id: String = "",
    val petId: String = "",
    val ownerId: String = "",
    val lastKnownLocation: LocationDto = LocationDto(),
    val lostAtMillis: Long = 0L,
    val closedAtMillis: Long? = null,
    val status: String = AlertStatus.OPEN.name,
    val petName: String = "",
    val petSpecies: String = Species.DOG.name,
    val petPhotoUrls: List<String> = emptyList(),
    /**
     * The one photo of alerts saved before several photos (#563); read when [petPhotoUrls] is
     * empty.
     */
    val petPhotoUrl: String? = null,
    val petAllergies: List<String> = emptyList(),
    val petBehaviors: List<String> = emptyList(),
    val lastSeenAtMillis: Long? = null,
    val lossCause: String? = null,
    val lossEnvironment: String? = null,
    val petBirthYear: Int? = null,
    val petSex: String? = null,
    val petSize: String? = null,
    val lostLocation: LocationDto? = null,
    /** Only on a closed alert: the Firestore rules refuse it on an open one. */
    val found: FoundDto? = null,
) {
  /**
   * Returns null when a required value (status, species) is invalid. The loss cause and
   * environment, the pet's sex and size and how it was found are optional: missing (alerts from
   * before they existed) or unknown (a value added by a newer version of the app) reads as UNKNOWN.
   * A missing lostLocation falls back to the last known place if no sighting moved it, else null.
   * Losing a detail is better than hiding the alert.
   */
  fun toDomain(): Alert? {
    val alertStatus = runCatching { AlertStatus.valueOf(status) }.getOrNull() ?: return null
    val species = runCatching { Species.valueOf(petSpecies) }.getOrNull() ?: return null
    return Alert(
        id = id,
        petId = petId,
        ownerId = ownerId,
        lastKnownLocation = lastKnownLocation.toDomain(),
        lostAtMillis = lostAtMillis,
        closedAtMillis = closedAtMillis,
        status = alertStatus,
        petName = petName,
        petSpecies = species,
        petPhotoUrls = petPhotoUrls.ifEmpty { listOfNotNull(petPhotoUrl) },
        petAllergies = petAllergies,
        petBehaviors =
            petBehaviors
                .mapNotNull { b -> runCatching { Behavior.valueOf(b) }.getOrNull() }
                .toSet(),
        lastSeenAtMillis = lastSeenAtMillis,
        lossCause = lossCause.toEnumOr(LossCause.entries, LossCause.UNKNOWN),
        lossEnvironment =
            lossEnvironment.toEnumOr(LossEnvironment.entries, LossEnvironment.UNKNOWN),
        petBirthYear = petBirthYear,
        petSex = petSex.toEnumOr(Sex.entries, Sex.UNKNOWN),
        petSize = petSize.toEnumOr(PetSize.entries, PetSize.UNKNOWN),
        // Older alerts don't have it: the last known place is still where the pet got lost until
        // a sighting moves it
        lostLocation =
            lostLocation?.toDomain()
                ?: lastKnownLocation.toDomain().takeIf { lastSeenAtMillis == null },
        found = found?.toDomain() ?: FoundDetails(),
    )
  }
}

/** The value with this name, or [default] if the name is missing or unknown. */
private fun <E : Enum<E>> String?.toEnumOr(entries: List<E>, default: E): E =
    entries.firstOrNull { it.name == this } ?: default

internal fun Location.toDto() = LocationDto(latitude, longitude)

internal fun Alert.toDto() =
    AlertDto(
        id = id,
        petId = petId,
        ownerId = ownerId,
        lastKnownLocation = lastKnownLocation.toDto(),
        lostAtMillis = lostAtMillis,
        closedAtMillis = closedAtMillis,
        status = status.name,
        petName = petName,
        petSpecies = petSpecies.name,
        petPhotoUrls = petPhotoUrls,
        petAllergies = petAllergies,
        petBehaviors = petBehaviors.map { it.name },
        lastSeenAtMillis = lastSeenAtMillis,
        lossCause = lossCause.name,
        lossEnvironment = lossEnvironment.name,
        petBirthYear = petBirthYear,
        petSex = petSex.name,
        petSize = petSize.name,
        lostLocation = lostLocation?.toDto(),
        found = found.toDto().takeIf { status == AlertStatus.CLOSED },
    )
