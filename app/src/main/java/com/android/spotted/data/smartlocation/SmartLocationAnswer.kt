// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.android.spotted.model.distanceKm
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.smartlocation.Confidence
import com.android.spotted.model.smartlocation.SmartLocationSuggestion
import org.json.JSONException
import org.json.JSONObject

/** Gemini's answer can't be used: not the JSON asked for, or a place it shouldn't pick. */
class InvalidSmartLocationAnswerException(message: String) : IllegalArgumentException(message)

/**
 * Reads Gemini's answer to [smartLocationPrompt] and checks it, so a bad answer never puts a wrong
 * pin on the map.
 *
 * The answer must be the JSON object the prompt asks for, alone or in one Markdown code fence
 * (Gemini often adds one when it isn't in JSON mode). It is refused if:
 * - it isn't JSON, or a field is missing;
 * - `placeIndex` isn't a whole number pointing into [places];
 * - `confidence` isn't LOW, MEDIUM or HIGH (any case);
 * - `reason` isn't text or is blank (a long one is cut to [MAX_REASON_LENGTH] characters);
 * - the place is water: no pet can be in it;
 * - the place is outside [likelyArea]: Smart location adjusts our estimate, it doesn't replace it.
 *
 * @param places the places offered in the prompt, in the same order.
 * @return the suggestion, or a failure with an [InvalidSmartLocationAnswerException].
 */
fun parseSmartLocationAnswer(
    answer: String,
    places: List<Place>,
    likelyArea: LikelyArea,
): Result<SmartLocationSuggestion> {
  val json =
      try {
        JSONObject(withoutCodeFence(answer))
      } catch (exception: JSONException) {
        return invalid("The answer isn't JSON")
      }

  // Android's org.json gives an Int for any whole number that fits one
  val index =
      json.opt("placeIndex") as? Int
          ?: return invalid("placeIndex is missing or not a whole number")
  val place = places.getOrNull(index) ?: return invalid("placeIndex $index isn't on the list")

  val confidenceName = json.optString("confidence").uppercase()
  val confidence =
      Confidence.entries.firstOrNull { it.name == confidenceName }
          ?: return invalid("Unknown confidence \"$confidenceName\"")

  // Not optString: it turns a JSON null (or a number) into text the owner would read
  val reason = (json.opt("reason") as? String)?.trim().orEmpty()
  if (reason.isEmpty()) return invalid("The reason is missing")

  if (place.kind == PlaceKind.WATER) return invalid("A pet can't be in water")

  val metersFromCenter = likelyArea.center.distanceKm(place.location) * METERS_PER_KILOMETER
  if (metersFromCenter > likelyArea.radiusMeters) {
    return invalid("The place is outside the likely area")
  }

  return Result.success(
      SmartLocationSuggestion(
          place = place,
          confidence = confidence,
          reason = reason.take(MAX_REASON_LENGTH),
      )
  )
}

/** The answer without one Markdown code fence around it (```json ... ``` or ``` ... ```). */
private fun withoutCodeFence(answer: String): String =
    answer.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

private fun invalid(message: String): Result<SmartLocationSuggestion> =
    Result.failure(InvalidSmartLocationAnswerException(message))

/** Longest reason kept: one sentence fits easily, a runaway answer doesn't fill the screen. */
const val MAX_REASON_LENGTH = 200

private const val METERS_PER_KILOMETER = 1000.0
