// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.android.spotted.model.Location
import com.android.spotted.model.distanceKm
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.smartlocation.Confidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Runs with Robolectric for a real `org.json` (the JVM unit tests only get empty stubs). */
@RunWith(RobolectricTestRunner::class)
class SmartLocationAnswerTest {

  private val area = LikelyArea(center = Location(46.5191, 6.5668), radiusMeters = 400.0)

  private val road =
      Place(PlaceKind.BUSY_ROAD, "Route Cantonale", Location(46.5190, 6.5670), 19, "SE")
  private val field = Place(PlaceKind.FIELD, null, Location(46.5193, 6.5645), 177, "W")
  private val lake = Place(PlaceKind.WATER, "Lac Léman", Location(46.5150, 6.5660), 460, "S")

  private val places = listOf(road, field, lake)

  private fun parse(answer: String) = parseSmartLocationAnswer(answer, places, area)

  private fun assertRefused(answer: String) {
    val error = parse(answer).exceptionOrNull()
    assertTrue("$answer -> $error", error is InvalidSmartLocationAnswerException)
  }

  @Test
  fun validAnswer_isTheSuggestion() {
    val result =
        parse(
            """{"placeIndex": 1, "confidence": "HIGH", "reason": "Shy cats hide in quiet fields."}"""
        )

    val suggestion = result.getOrThrow()
    assertEquals(field, suggestion.place)
    assertEquals(Confidence.HIGH, suggestion.confidence)
    assertEquals("Shy cats hide in quiet fields.", suggestion.reason)
  }

  @Test
  fun answer_withSpacesAround_andLowercaseConfidence_isAccepted() {
    val suggestion =
        parse("\n  {\"placeIndex\": 0, \"confidence\": \"medium\", \"reason\": \" Near it. \"} \n")
            .getOrThrow()

    assertEquals(road, suggestion.place)
    assertEquals(Confidence.MEDIUM, suggestion.confidence)
    assertEquals("Near it.", suggestion.reason)
  }

  @Test
  fun answer_inOneCodeFence_isAccepted() {
    val json = """{"placeIndex": 1, "confidence": "HIGH", "reason": "Quiet field."}"""

    assertEquals(field, parse("```json\n$json\n```").getOrThrow().place)
    assertEquals(field, parse("```\n$json\n```").getOrThrow().place)
  }

  @Test
  fun answer_inACodeFence_isStillChecked() {
    assertRefused("```json\n{\"placeIndex\": 1}\n```")
  }

  @Test
  fun notJson_isRefused() {
    assertRefused("The cat is probably in the field.")
    assertRefused("")
    assertRefused("[1, \"HIGH\", \"reason\"]")
  }

  @Test
  fun placeIndex_missing_notAWholeNumber_orOffTheList_isRefused() {
    assertRefused("""{"confidence": "HIGH", "reason": "r"}""")
    assertRefused("""{"placeIndex": "1", "confidence": "HIGH", "reason": "r"}""")
    assertRefused("""{"placeIndex": 1.5, "confidence": "HIGH", "reason": "r"}""")
    assertRefused("""{"placeIndex": 3, "confidence": "HIGH", "reason": "r"}""")
    assertRefused("""{"placeIndex": -1, "confidence": "HIGH", "reason": "r"}""")
    assertRefused("""{"placeIndex": 4294967297, "confidence": "HIGH", "reason": "r"}""")
  }

  @Test
  fun confidence_missingOrUnknown_isRefused() {
    assertRefused("""{"placeIndex": 1, "reason": "r"}""")
    assertRefused("""{"placeIndex": 1, "confidence": "VERY_HIGH", "reason": "r"}""")
  }

  @Test
  fun reason_missingOrBlank_isRefused() {
    assertRefused("""{"placeIndex": 1, "confidence": "HIGH"}""")
    assertRefused("""{"placeIndex": 1, "confidence": "HIGH", "reason": null}""")
    assertRefused("""{"placeIndex": 1, "confidence": "HIGH", "reason": 42}""")
    assertRefused("""{"placeIndex": 1, "confidence": "HIGH", "reason": "   "}""")
  }

  @Test
  fun placeOutsideTheLikelyArea_isRefused() {
    assertRefused("""{"placeIndex": 2, "confidence": "LOW", "reason": "By the lake."}""")
  }

  @Test
  fun placeExactlyOnTheEdgeOfTheLikelyArea_isAccepted() {
    val edge = area.copy(radiusMeters = area.center.distanceKm(field.location) * 1000)

    val result =
        parseSmartLocationAnswer(
            """{"placeIndex": 1, "confidence": "LOW", "reason": "On the edge."}""",
            places,
            edge,
        )

    assertEquals(field, result.getOrThrow().place)
  }

  @Test
  fun waterInsideTheLikelyArea_isRefused() {
    val pond = Place(PlaceKind.WATER, "Étang", Location(46.5192, 6.5667), 10, "N")

    val result =
        parseSmartLocationAnswer(
            """{"placeIndex": 0, "confidence": "HIGH", "reason": "In the pond."}""",
            listOf(pond),
            area,
        )

    assertTrue(result.exceptionOrNull() is InvalidSmartLocationAnswerException)
  }

  @Test
  fun longReason_isCut() {
    val long = "a".repeat(MAX_REASON_LENGTH + 50)

    val suggestion =
        parse("""{"placeIndex": 1, "confidence": "LOW", "reason": "$long"}""").getOrThrow()

    assertEquals(MAX_REASON_LENGTH, suggestion.reason.length)
  }
}
