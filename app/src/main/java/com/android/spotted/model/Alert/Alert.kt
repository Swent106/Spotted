// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.model.alert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.distanceKm

enum class AlertStatus {
  OPEN,
  CLOSED,
}

/** How the pet got lost, as told by the owner. [UNKNOWN] when the owner did not say. */
enum class LossCause {
  /** Got out of the home, garden or yard on its own. */
  ESCAPED_FROM_HOME,
  /** Ran off or got separated from the owner during a walk. */
  DURING_A_WALK,
  /** Ran off because a noise frightened it (fireworks, storm, traffic...). */
  SCARED_BY_NOISE,
  /** Got lost while moving house or travelling. */
  DURING_MOVE_OR_TRIP,
  /** Taken by someone. */
  STOLEN,
  UNKNOWN,
}

/** The kind of place where the pet got lost. [UNKNOWN] when the owner did not say. */
enum class LossEnvironment {
  CITY_CENTRE,
  SUBURB,
  VILLAGE_OR_RURAL,
  FOREST_OR_MOUNTAIN,
  UNKNOWN,
}

/** How the pet was found, as told by the owner. [UNKNOWN] when the owner did not say. */
enum class FoundHow {
  /** Came back home on its own. */
  CAME_HOME_ALONE,
  /** Through a sighting reported in Spotted. */
  APP_SIGHTING,
  /** Someone scanned its tag. */
  TAG_SCAN,
  /** Through a neighbour or a poster. */
  NEIGHBOUR_OR_POSTER,
  /** Brought to or found at a shelter or a vet. */
  SHELTER_OR_VET,
  OTHER,
  UNKNOWN,
}

/** The pet's condition when it was found. [UNKNOWN] when the owner did not say. */
enum class FoundCondition {
  FINE,
  INJURED,
  UNKNOWN,
}

/** Where, how and in what condition the pet was found, saved when its owner closes the alert. */
data class FoundDetails(
    /** Where the pet was found, or null when the owner did not say. */
    val location: Location? = null,
    val how: FoundHow = FoundHow.UNKNOWN,
    val condition: FoundCondition = FoundCondition.UNKNOWN,
    /** From [Alert.lostLocation] to [location], computed by the app, never typed by the owner. */
    val distanceKm: Double? = null,
    /** Time between [Alert.lostAtMillis] and the alert closing, computed by the app. */
    val durationMillis: Long? = null,
)

data class Alert(
    val id: String,
    val petId: String,
    val ownerId: String,
    val lastKnownLocation: Location,
    val lostAtMillis: Long,
    val closedAtMillis: Long? = null,
    val status: AlertStatus = AlertStatus.OPEN,
    val petName: String,
    val petSpecies: Species,
    /** The pet's photos when the alert was published, cover first. */
    val petPhotoUrls: List<String> = emptyList(),
    val petAllergies: List<String> = emptyList(),
    val petBehaviors: Set<Behavior> = emptySet(),
    /**
     * When the pet was seen at [lastKnownLocation] by a confirmed sighting, or null while it is
     * still the place where it was lost.
     */
    val lastSeenAtMillis: Long? = null,
    /** Optional, set when the alert is published. */
    val lossCause: LossCause = LossCause.UNKNOWN,
    /** Optional, set when the alert is published. */
    val lossEnvironment: LossEnvironment = LossEnvironment.UNKNOWN,
    // Copied from the pet when the alert is published: only the owner can read the pet
    val petBirthYear: Int? = null,
    val petSex: Sex = Sex.UNKNOWN,
    val petSize: PetSize = PetSize.UNKNOWN,
    /**
     * Where the pet got lost. Unlike [lastKnownLocation], sightings never move it. Null only when
     * the alert was stored without it and a sighting has since moved [lastKnownLocation] (older app
     * versions do not send it).
     */
    val lostLocation: Location? = lastKnownLocation,
    /** Set when the owner closes the alert; all unknown while it is open. */
    val found: FoundDetails = FoundDetails(),
) {
  /** The cover photo, shown where there is room for only one; null without photos. */
  val petPhotoUrl: String?
    get() = petPhotoUrls.firstOrNull()

  /** When the pet was last seen at [lastKnownLocation]: confirmed sighting, else when lost. */
  val lastSeenAt: Long
    get() = lastSeenAtMillis ?: lostAtMillis
}

/** Distance between the original lost place and the place entered for the found form. */
fun foundDistanceKm(lostLocation: Location?, foundLocation: Location?): Double? =
    if (lostLocation == null || foundLocation == null) null
    else lostLocation.distanceKm(foundLocation)

/** Elapsed time from loss to close. Missing or invalid timestamps return null. */
fun lostDurationMillis(lostAtMillis: Long?, nowMillis: Long?): Long? {
  if (lostAtMillis == null || nowMillis == null || lostAtMillis <= 0L || nowMillis <= 0L)
      return null
  return (nowMillis - lostAtMillis).coerceAtLeast(0L)
}
