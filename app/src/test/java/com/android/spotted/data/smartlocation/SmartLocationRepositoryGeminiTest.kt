// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.places.PlacesRepository
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.smartlocation.Confidence
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Runs with Robolectric for a real `org.json` (the answer check); Gemini is a scripted fake. */
@RunWith(RobolectricTestRunner::class)
class SmartLocationRepositoryGeminiTest {

  private val area = LikelyArea(center = Location(46.5191, 6.5668), radiusMeters = 400.0)
  private val alert =
      Alert(
          id = "a1",
          petId = "p1",
          ownerId = "o1",
          lastKnownLocation = Location(46.52, 6.56),
          lostAtMillis = 0L,
          petName = "Luna",
          petSpecies = Species.CAT,
      )

  private val field = Place(PlaceKind.FIELD, null, Location(46.5193, 6.5645), 177, "W")
  private val road =
      Place(PlaceKind.BUSY_ROAD, "Route Cantonale", Location(46.5190, 6.5670), 19, "SE")
  private val wood = Place(PlaceKind.WOOD, "Bois", Location(46.5205, 6.5672), 40, "N")

  /** The map: the area gives [field] and [road]; any other point gives [wood]. */
  private val searches = mutableListOf<Pair<Location, Double>>()
  private var mapAroundArea: Result<List<Place>> = Result.success(listOf(field, road))
  private var mapElsewhere: Result<List<Place>> = Result.success(listOf(wood))
  private val map =
      object : PlacesRepository {
        override suspend fun placesNear(center: Location, radiusMeters: Double) =
            (if (center == area.center) mapAroundArea else mapElsewhere).also {
              searches += center to radiusMeters
            }
      }

  /** Gemini, answering with [replies] in order, and remembering what it was sent. */
  private inner class ScriptedModel(vararg replies: suspend () -> ModelReply) : SmartLocationModel {
    private val replies = ArrayDeque(replies.toList())
    val prompts = mutableListOf<String>()
    val toolResults = mutableListOf<List<Pair<PlacesNearCall, String>>>()

    override fun startChat() =
        object : SmartLocationChat {
          override suspend fun sendPrompt(prompt: String): ModelReply {
            prompts += prompt
            return replies.removeFirst()()
          }

          override suspend fun sendPlaces(results: List<Pair<PlacesNearCall, String>>): ModelReply {
            toolResults += results
            return replies.removeFirst()()
          }
        }
  }

  private fun answer(index: Int) = suspend {
    ModelReply.Answer(
        """{"placeIndex": $index, "confidence": "MEDIUM", "reason": "Cats hide in woods."}"""
    )
  }

  private fun lookAt(vararg calls: PlacesNearCall) = suspend {
    ModelReply.PlacesNearCalls(calls.toList())
  }

  private fun call(
      latitude: Double? = 46.5205,
      longitude: Double? = 6.5672,
      radius: Double? = 200.0,
  ) = PlacesNearCall(PLACES_NEAR_TOOL, "call-1", latitude, longitude, radius)

  private fun repository(model: SmartLocationModel, timeoutMillis: Long = 60_000L) =
      SmartLocationRepositoryGemini(model, map, now = { 0L }, timeoutMillis = timeoutMillis)

  // ===================== Answers =====================

  @Test
  fun noToolCall_theAnswerIsCheckedAgainstTheAreaPlaces() = runTest {
    val model = ScriptedModel(answer(0))

    val suggestion = repository(model).suggest(alert, emptyList(), area).getOrThrow()

    assertEquals(field, suggestion.place)
    assertEquals(Confidence.MEDIUM, suggestion.confidence)
    assertEquals(listOf(area.center to area.radiusMeters), searches)
    assertTrue(model.prompts.single().contains("0. field (no name), 177 m W"))
  }

  @Test
  fun oneToolCall_itsPlacesAreSentNumberedAfterTheOthers_andCanBePicked() = runTest {
    val model = ScriptedModel(lookAt(call()), answer(2))

    val suggestion = repository(model).suggest(alert, emptyList(), area).getOrThrow()

    assertEquals(wood, suggestion.place)
    assertEquals(Location(46.5205, 6.5672) to 200.0, searches.last())
    val (sentCall, text) = model.toolResults.single().single()
    assertEquals(call(), sentCall)
    assertTrue(text, text.contains("2. wood \"Bois\", 40 m N"))
  }

  @Test
  fun severalToolCalls_upToTheLimit_areAllAnswered() = runTest {
    val model = ScriptedModel(lookAt(call(), call()), lookAt(call()), answer(0))

    val result = repository(model).suggest(alert, emptyList(), area)

    assertEquals(field, result.getOrThrow().place)
    assertEquals(listOf(2, 1), model.toolResults.map { it.size })
    assertEquals(1 + SmartLocationRepositoryGemini.MAX_TOOL_CALLS, searches.size)
  }

  @Test
  fun tooManyToolCalls_isAFailure_withoutLookingAgain() = runTest {
    val model = ScriptedModel(lookAt(call(), call()), lookAt(call(), call()), answer(0))

    val result = repository(model).suggest(alert, emptyList(), area)

    assertTrue(result.exceptionOrNull() is TooManyToolCallsException)
    assertEquals(1 + 2, searches.size)
  }

  @Test
  fun badAnswer_isAFailure() = runTest {
    for (reply in
        listOf(
            "I think the park.",
            """{"placeIndex": 9, "confidence": "LOW", "reason": "x"}""",
            "",
        )) {
      val result =
          repository(ScriptedModel({ ModelReply.Answer(reply) })).suggest(alert, emptyList(), area)

      assertTrue(reply, result.exceptionOrNull() is InvalidSmartLocationAnswerException)
    }
  }

  // ===================== Tool calls that go wrong =====================

  @Test
  fun toolCallWithoutAPoint_tellsGemini_withoutLookingAtTheMap() = runTest {
    val model = ScriptedModel(lookAt(call(latitude = null), call(longitude = 200.0)), answer(0))

    repository(model).suggest(alert, emptyList(), area).getOrThrow()

    assertEquals(1, searches.size)
    assertTrue(model.toolResults.single().all { (_, text) -> text.startsWith("Error") })
  }

  @Test
  fun toolRadius_isKeptReasonable() = runTest {
    val model =
        ScriptedModel(
            lookAt(call(radius = 50_000.0), call(radius = 1.0), call(radius = null)),
            answer(0),
        )

    repository(model).suggest(alert, emptyList(), area).getOrThrow()

    assertEquals(
        listOf(
            SmartLocationRepositoryGemini.MAX_TOOL_RADIUS,
            SmartLocationRepositoryGemini.MIN_TOOL_RADIUS,
            SmartLocationRepositoryGemini.DEFAULT_TOOL_RADIUS,
        ),
        searches.drop(1).map { it.second },
    )
  }

  @Test
  fun mapErrorOrNothingDuringAToolCall_isToldToGemini_whichCanStillAnswer() = runTest {
    mapElsewhere = Result.failure(IOException("Overpass answered 504"))
    val failing = ScriptedModel(lookAt(call()), answer(1))
    assertEquals(road, repository(failing).suggest(alert, emptyList(), area).getOrThrow().place)
    assertTrue(failing.toolResults.single().single().second.contains("can't be read"))

    mapElsewhere = Result.success(emptyList())
    val empty = ScriptedModel(lookAt(call()), answer(1))
    assertEquals(road, repository(empty).suggest(alert, emptyList(), area).getOrThrow().place)
    assertEquals("No places there.", empty.toolResults.single().single().second)
  }

  @Test
  fun aPlaceFoundOutsideTheArea_isRefused() = runTest {
    mapElsewhere = Result.success(listOf(wood.copy(location = Location(46.60, 6.70))))
    val model = ScriptedModel(lookAt(call()), answer(2))

    val result = repository(model).suggest(alert, emptyList(), area)

    assertTrue(result.exceptionOrNull() is InvalidSmartLocationAnswerException)
  }

  // ===================== No places, errors, time =====================

  @Test
  fun noMapAroundTheArea_isAFailure_withoutAskingGemini() = runTest {
    val model = ScriptedModel()

    mapAroundArea = Result.failure(IOException("Overpass answered 502"))
    assertTrue(repository(model).suggest(alert, emptyList(), area).exceptionOrNull() is IOException)

    mapAroundArea = Result.success(emptyList())
    assertTrue(
        repository(model).suggest(alert, emptyList(), area).exceptionOrNull()
            is NoPlacesNearbyException
    )
    assertTrue(model.prompts.isEmpty())
  }

  @Test
  fun geminiError_isAFailure() = runTest {
    val model = ScriptedModel({ throw IllegalStateException("Quota exceeded") })

    val result = repository(model).suggest(alert, emptyList(), area)

    assertEquals("Quota exceeded", result.exceptionOrNull()?.message)
  }

  @Test
  fun geminiTooSlow_isATimeoutFailure() = runTest {
    val model = ScriptedModel({ awaitCancellation() })

    val result = repository(model, timeoutMillis = 1_000L).suggest(alert, emptyList(), area)

    assertTrue(result.exceptionOrNull() is SmartLocationTimeoutException)
  }

  @Test
  fun cancelled_isThrownAgain_notTurnedIntoAFailure() = runTest {
    val model = ScriptedModel({ throw CancellationException("the screen was closed") })

    val thrown = runCatching { repository(model).suggest(alert, emptyList(), area) }

    // It may be a copy: coroutines recreate an exception to add a stack trace
    val error = thrown.exceptionOrNull()
    assertTrue("$thrown", error is CancellationException)
    assertEquals("the screen was closed", error?.message)
  }
}
