// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.android.spotted.data.places.OverpassParser
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.LossCause
import com.android.spotted.model.alert.LossEnvironment
import com.android.spotted.model.places.Place
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.sighting.compassLabel
import com.android.spotted.model.smartlocation.Confidence
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The prompt asking Gemini which of [places] the lost pet of [alert] most likely is at.
 *
 * It gives the pet's profile, how it got lost, the confirmed sightings, our [likelyArea] (to
 * adjust, not to replace) and the numbered [places], and asks for a JSON answer that
 * [parseSmartLocationAnswer] reads.
 *
 * Privacy: only what helps the guess is sent. Never the pet's name, its photo, its allergies or any
 * user id. The last known place is often the owner's home, so it is rounded to about 100 m; the
 * sightings, made by strangers, stay precise.
 *
 * @param sightings the alert's sightings; only the confirmed ones are used, oldest first.
 * @param nowMillis the current time (epoch millis), for "lost 26 h ago" and the pet's age.
 */
fun smartLocationPrompt(
    alert: Alert,
    sightings: List<Sighting>,
    likelyArea: LikelyArea,
    places: List<Place>,
    nowMillis: Long,
): String = buildString {
  appendLine(
      "You help an owner find their lost pet. From the numbered list of real places below, pick " +
          "the one where this pet most likely is now."
  )

  appendLine()
  appendLine("Pet")
  appendLine("- Species: ${words(alert.petSpecies.name)}")
  if (alert.petSize != PetSize.UNKNOWN) appendLine("- Size: ${words(alert.petSize.name)}")
  alert.petBirthYear?.let { appendLine("- Age: about ${ageInYears(it, nowMillis)} years") }
  if (alert.petSex != Sex.UNKNOWN) appendLine("- Sex: ${words(alert.petSex.name)}")
  if (alert.petBehaviors.isNotEmpty()) {
    appendLine("- Behaviour: ${alert.petBehaviors.map { words(it.name) }.sorted().joinToString()}")
  }

  appendLine()
  appendLine("Loss")
  appendLine("- Lost ${ago(alert.lostAtMillis, nowMillis)}")
  if (alert.lossCause != LossCause.UNKNOWN) appendLine("- Cause: ${words(alert.lossCause.name)}")
  if (alert.lossEnvironment != LossEnvironment.UNKNOWN) {
    appendLine("- Environment: ${words(alert.lossEnvironment.name)}")
  }
  appendLine(
      "- Last known place (approximate): " +
          coordinates(alert.lastKnownLocation, APPROXIMATE_DECIMALS)
  )

  appendLine()
  appendLine("Confirmed sightings, oldest first")
  val confirmed =
      sightings.filter { it.status == SightingStatus.CONFIRMED }.sortedBy { it.seenAtMillis }
  confirmed.forEachIndexed { index, sighting ->
    appendLine("${index + 1}. ${sightingLine(sighting, nowMillis)}")
  }

  appendLine()
  appendLine("Our estimate")
  appendLine(
      "The pet is most likely within ${likelyArea.radiusMeters.roundToInt()} m of " +
          "${coordinates(likelyArea.center, PRECISE_DECIMALS)}, from the confirmed sightings. It " +
          "ignores the terrain: adjust it with the places below. Only pick a place at most " +
          "${likelyArea.radiusMeters.roundToInt()} m from that point: any other is refused."
  )

  appendLine()
  appendLine(
      "Places near the estimate: index. kind, name, distance and direction from its centre to " +
          "the closest edge of the place"
  )
  places.forEachIndexed { index, place -> appendLine("$index. ${placeLine(place)}") }
  appendLine(
      "If a spot of the area isn't covered, call $PLACES_NEAR_TOOL with a point inside the area to " +
          "see the places around it: their numbers continue this list."
  )

  appendLine()
  appendLine(
      "Think about how this pet behaves: a scared or shy pet hides in quiet, covered places and " +
          "avoids traffic and crowds, and no pet can be in water."
  )
  appendLine("Answer with this JSON only, nothing else:")
  append(
      "{\"placeIndex\": <index from the list>, \"confidence\": " +
          Confidence.entries.joinToString(" | ") { "\"${it.name}\"" } +
          ", \"reason\": \"<one short sentence for the owner>\"}"
  )
}

private fun sightingLine(sighting: Sighting, nowMillis: Long): String {
  val details = buildList {
    add(
        "${ago(sighting.seenAtMillis, nowMillis)} at ${coordinates(sighting.location, PRECISE_DECIMALS)}"
    )
    sighting.headingDegrees?.let { add("heading ${compassLabel(it)}") }
    if (sighting.placeType != PlaceType.UNKNOWN) add("in a ${words(sighting.placeType.name)}")
    if (sighting.activities.isNotEmpty()) add(sighting.activities.namesInWords())
    if (sighting.conditions.isNotEmpty()) add(sighting.conditions.namesInWords())
    if (sighting.reactions.isNotEmpty()) add("then ${sighting.reactions.namesInWords()}")
  }
  return details.joinToString("; ")
}

/** One place as the prompt lists it: "busy road \"Route Cantonale\", 19 m SE". */
internal fun placeLine(place: Place): String {
  val name = place.name?.let { "\"$it\"" } ?: "(no name)"
  val where =
      if (place.direction == OverpassParser.HERE) "the centre is inside it"
      else "${place.distanceMeters} m ${place.direction}"
  return "${words(place.kind.name)} $name, $where"
}

/** The tool Gemini calls to see the places around another point (see [SmartLocationModel]). */
const val PLACES_NEAR_TOOL = "placesNear"

/** "FEARFUL_OF_STRANGERS" -> "fearful of strangers". */
private fun words(enumName: String): String = enumName.lowercase().replace('_', ' ')

private fun Set<Enum<*>>.namesInWords(): String = map { words(it.name) }.sorted().joinToString()

/** "45 min ago", "26 h ago", "3 days ago". A time in the future counts as now. */
private fun ago(millis: Long, nowMillis: Long): String {
  val minutes = (nowMillis - millis).coerceAtLeast(0) / MILLIS_PER_MINUTE
  return when {
    minutes < MINUTES_PER_HOUR -> "$minutes min ago"
    minutes < 2 * MINUTES_PER_DAY -> "${minutes / MINUTES_PER_HOUR} h ago"
    else -> "${minutes / MINUTES_PER_DAY} days ago"
  }
}

private fun ageInYears(birthYear: Int, nowMillis: Long): Int =
    (Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).year - birthYear).coerceAtLeast(0)

/** Dots as decimal separators, whatever the phone's language. */
private fun coordinates(location: Location, decimals: Int): String =
    String.format(
        Locale.US,
        "%.${decimals}f, %.${decimals}f",
        location.latitude,
        location.longitude,
    )

/** 3 decimals: about 100 m, enough to know the neighbourhood, not the house. */
private const val APPROXIMATE_DECIMALS = 3

/** 5 decimals: about 1 m. */
private const val PRECISE_DECIMALS = 5

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
