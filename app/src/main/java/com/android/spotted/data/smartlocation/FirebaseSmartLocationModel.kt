// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * [SmartLocationModel] calling Gemini through Firebase AI Logic (Gemini Developer API).
 *
 * No API key in the app: Firebase holds it. AI Logic must be turned on in the Firebase console.
 *
 * The tool is a plain [FunctionDeclaration], not an automatic one, so the [Chat] hands each call
 * back to us and [SmartLocationRepositoryGemini] counts and runs them. The [Chat] keeps the
 * history, thought signatures included, which Gemini needs to go on after a tool call.
 *
 * @param modelName the Gemini model; "flash-latest" follows the current Flash model.
 */
class FirebaseSmartLocationModel(private val modelName: String = MODEL_NAME) : SmartLocationModel {

  // Created on first use, so building the repository doesn't need Firebase (e.g. in previews)
  private val model: GenerativeModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = modelName,
            tools = listOf(Tool.functionDeclarations(listOf(PLACES_NEAR_DECLARATION))),
            requestOptions = RequestOptions(timeoutInMillis = REQUEST_TIMEOUT_MILLIS),
        )
  }

  override fun startChat(): SmartLocationChat = FirebaseChat(model.startChat())

  private class FirebaseChat(private val chat: Chat) : SmartLocationChat {

    override suspend fun sendPrompt(prompt: String): ModelReply = replyOf(chat.sendMessage(prompt))

    override suspend fun sendPlaces(results: List<Pair<PlacesNearCall, String>>): ModelReply =
        replyOf(
            chat.sendMessage(
                content {
                  for ((call, text) in results) {
                    part(
                        FunctionResponsePart(
                            name = call.name,
                            response = JsonObject(mapOf("result" to JsonPrimitive(text))),
                            id = call.id,
                        )
                    )
                  }
                }
            )
        )

    private fun replyOf(response: GenerateContentResponse) =
        modelReplyOf(response.text, response.functionCalls)
  }

  private companion object {
    const val MODEL_NAME = "gemini-flash-latest"
    const val REQUEST_TIMEOUT_MILLIS = 30_000L

    val PLACES_NEAR_DECLARATION =
        FunctionDeclaration(
            name = PLACES_NEAR_TOOL,
            description =
                "Lists the real places (parks, gardens, fields, woods, water, busy roads, homes) " +
                    "around a point, from OpenStreetMap. Their numbers continue the list.",
            parameters =
                mapOf(
                    "latitude" to Schema.double("Latitude of the point, in degrees"),
                    "longitude" to Schema.double("Longitude of the point, in degrees"),
                    "radiusMeters" to
                        Schema.double(
                            "How far around the point to look, in metres",
                            minimum = SmartLocationRepositoryGemini.MIN_TOOL_RADIUS,
                            maximum = SmartLocationRepositoryGemini.MAX_TOOL_RADIUS,
                        ),
                ),
            optionalParameters = listOf("radiusMeters"),
        )
  }
}

/**
 * Our [ModelReply] for Gemini's [text] and [functionCalls]: the calls if there are any (only they
 * let it go on), else its text.
 */
internal fun modelReplyOf(text: String?, functionCalls: List<FunctionCallPart>): ModelReply =
    if (functionCalls.isNotEmpty()) {
      ModelReply.PlacesNearCalls(functionCalls.map { placesNearCallOf(it) })
    } else {
      ModelReply.Answer(text.orEmpty())
    }

/** A [PlacesNearCall] from Gemini's [call]: an argument that isn't a number becomes null. */
internal fun placesNearCallOf(call: FunctionCallPart): PlacesNearCall {
  fun number(name: String): Double? =
      call.args[name]?.let { runCatching { it.jsonPrimitive.doubleOrNull }.getOrNull() }
  return PlacesNearCall(
      name = call.name,
      id = call.id,
      latitude = number("latitude"),
      longitude = number("longitude"),
      radiusMeters = number("radiusMeters"),
  )
}
