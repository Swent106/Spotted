// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.google.firebase.ai.type.FunctionCallPart
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How Gemini's replies become [ModelReply]s (the network part needs a device and is run by hand).
 */
class FirebaseSmartLocationModelTest {

  @Test
  fun textOnly_isTheAnswer() {
    assertEquals(ModelReply.Answer("{}"), modelReplyOf("{}", emptyList()))
  }

  @Test
  fun noText_isAnEmptyAnswer_thatTheCheckRefuses() {
    assertEquals(ModelReply.Answer(""), modelReplyOf(null, emptyList()))
  }

  @Test
  fun functionCalls_winOverText_withTheirNumbers() {
    val calls =
        listOf(
            FunctionCallPart(
                PLACES_NEAR_TOOL,
                mapOf(
                    "latitude" to JsonPrimitive(46.52),
                    "longitude" to JsonPrimitive("6.57"),
                    "radiusMeters" to JsonPrimitive(250),
                ),
                id = "c1",
            ),
            FunctionCallPart(PLACES_NEAR_TOOL, mapOf("latitude" to JsonPrimitive(46.52))),
        )

    assertEquals(
        ModelReply.PlacesNearCalls(
            listOf(
                PlacesNearCall(PLACES_NEAR_TOOL, "c1", 46.52, 6.57, 250.0),
                PlacesNearCall(PLACES_NEAR_TOOL, null, 46.52, null, null),
            )
        ),
        modelReplyOf("Let me look.", calls),
    )
  }

  @Test
  fun argumentThatIsNotANumber_isNull() {
    val call =
        FunctionCallPart(
            "otherTool",
            mapOf(
                "latitude" to JsonPrimitive("north"),
                "longitude" to JsonArray(listOf(JsonPrimitive(6.57))),
            ),
        )

    assertEquals(PlacesNearCall("otherTool", null, null, null, null), placesNearCallOf(call))
  }
}
