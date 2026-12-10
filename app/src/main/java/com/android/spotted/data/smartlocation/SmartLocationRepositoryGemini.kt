// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.android.spotted.data.places.PlacesRepositoryOverpass
import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlacesRepository
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.smartlocation.SmartLocationRepository
import com.android.spotted.model.smartlocation.SmartLocationSuggestion
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** There are no places around the likely area to pick from: there is nothing to ask Gemini. */
class NoPlacesNearbyException : IOException("No places around the likely area")

/** Gemini asked to look at the map more than [maxCalls] times without answering. */
class TooManyToolCallsException(maxCalls: Int) :
    IOException("Gemini looked at the map more than $maxCalls times without answering")

/** Gemini took more than [timeoutMillis] to answer. */
class SmartLocationTimeoutException(timeoutMillis: Long) :
    IOException("Gemini didn't answer within $timeoutMillis ms")

/**
 * [SmartLocationRepository] backed by Gemini (through [model]) and the map ([placesRepository]).
 *
 * The steps:
 * 1. Get the places around the likely area. None (or no map) is a failure: Gemini isn't asked.
 * 2. Send the [smartLocationPrompt] with them, numbered.
 * 3. While Gemini calls [PLACES_NEAR_TOOL], look at the map there and send the places back,
 *    numbered after the others. At most [maxToolCalls] calls, so a confused model can't loop.
 * 4. Check its answer with [parseSmartLocationAnswer]: the place must be one we sent and inside the
 *    likely area.
 *
 * Never throws, except [CancellationException]: every problem is a failure.
 *
 * @param now the current time (epoch millis), for the prompt.
 * @param timeoutMillis the most the whole conversation may take.
 */
class SmartLocationRepositoryGemini(
    private val model: SmartLocationModel = FirebaseSmartLocationModel(),
    private val placesRepository: PlacesRepository = PlacesRepositoryOverpass(),
    private val now: () -> Long = { System.currentTimeMillis() },
    private val maxToolCalls: Int = MAX_TOOL_CALLS,
    private val timeoutMillis: Long = TIMEOUT_MILLIS,
) : SmartLocationRepository {

  override suspend fun suggest(
      alert: Alert,
      sightings: List<Sighting>,
      likelyArea: LikelyArea,
  ): Result<SmartLocationSuggestion> =
      try {
        // withTimeoutOrNull, not withTimeout: its timeout is a CancellationException, which we
        // must not mistake for the caller cancelling
        withTimeoutOrNull(timeoutMillis) { ask(alert, sightings, likelyArea) }
            ?: Result.failure(SmartLocationTimeoutException(timeoutMillis))
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  private suspend fun ask(
      alert: Alert,
      sightings: List<Sighting>,
      likelyArea: LikelyArea,
  ): Result<SmartLocationSuggestion> {
    val places =
        placesRepository
            .placesNear(likelyArea.center, likelyArea.radiusMeters)
            .getOrElse {
              return Result.failure(it)
            }
            .toMutableList()
    if (places.isEmpty()) return Result.failure(NoPlacesNearbyException())

    val chat = model.startChat()
    var reply = chat.sendPrompt(smartLocationPrompt(alert, sightings, likelyArea, places, now()))
    var toolCalls = 0
    while (reply is ModelReply.PlacesNearCalls) {
      toolCalls += reply.calls.size
      if (toolCalls > maxToolCalls) return Result.failure(TooManyToolCallsException(maxToolCalls))
      reply = chat.sendPlaces(reply.calls.map { call -> call to lookAt(call, places) })
    }
    return parseSmartLocationAnswer((reply as ModelReply.Answer).text, places, likelyArea)
  }

  /**
   * What the map shows around [call]'s point, as text for Gemini. The new places are added to
   * [places], numbered after the others. A bad call or a map error is told to Gemini, so it can
   * still answer with the places it has.
   */
  private suspend fun lookAt(call: PlacesNearCall, places: MutableList<Place>): String {
    val latitude = call.latitude
    val longitude = call.longitude
    if (
        latitude == null ||
            longitude == null ||
            latitude !in -90.0..90.0 ||
            longitude !in -180.0..180.0
    ) {
      return "Error: give the latitude and longitude of a point, in degrees."
    }
    val radius =
        (call.radiusMeters ?: DEFAULT_TOOL_RADIUS).coerceIn(MIN_TOOL_RADIUS, MAX_TOOL_RADIUS)
    val found =
        placesRepository.placesNear(Location(latitude, longitude), radius).getOrElse {
          return "The map can't be read right now: answer with the places you have."
        }
    if (found.isEmpty()) return "No places there."
    val firstIndex = places.size
    places += found
    return buildString {
      appendLine(
          String.format(
              Locale.US,
              "Places within %.0f m of %.5f, %.5f: index. kind, name, distance and direction " +
                  "from that point",
              radius,
              latitude,
              longitude,
          )
      )
      found.forEachIndexed { offset, place ->
        appendLine("${firstIndex + offset}. ${placeLine(place)}")
      }
    }
  }

  companion object {
    /** Most map look-ups Gemini may ask for in one suggestion. */
    const val MAX_TOOL_CALLS = 3

    /** The most the whole conversation may take. */
    const val TIMEOUT_MILLIS = 60_000L

    /** Radius used when Gemini gives none, and the smallest and largest it may ask for. */
    const val DEFAULT_TOOL_RADIUS = 300.0
    const val MIN_TOOL_RADIUS = 50.0
    const val MAX_TOOL_RADIUS = 1000.0
  }
}
