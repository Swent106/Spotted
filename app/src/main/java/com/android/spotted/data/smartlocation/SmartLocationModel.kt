// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

/**
 * The AI model behind Smart location, seen as a conversation: we send the prompt, it answers or
 * asks to look at the map ([PLACES_NEAR_TOOL]), we send what the map shows, and so on.
 *
 * It keeps the Firebase types inside its implementation ([FirebaseSmartLocationModel]), so the tool
 * loop of [SmartLocationRepositoryGemini] is tested with a fake model.
 */
fun interface SmartLocationModel {
  /** A new conversation, with no history. */
  fun startChat(): SmartLocationChat
}

/** One conversation with the model. Each call adds to its history. */
interface SmartLocationChat {

  /** Sends the first message. */
  suspend fun sendPrompt(prompt: String): ModelReply

  /** Answers the model's [PlacesNearCall]s, each with the text of what the map shows. */
  suspend fun sendPlaces(results: List<Pair<PlacesNearCall, String>>): ModelReply
}

/** What the model sends back. */
sealed interface ModelReply {

  /** Its final answer, the JSON [parseSmartLocationAnswer] reads (empty if it gave no text). */
  data class Answer(val text: String) : ModelReply

  /** It asks to look at the map around one or more points before answering. */
  data class PlacesNearCalls(val calls: List<PlacesNearCall>) : ModelReply
}

/**
 * One call of the [PLACES_NEAR_TOOL] tool. An argument is null when the model left it out or gave
 * something that isn't a number.
 *
 * @property name the tool the model called, sent back with the result.
 * @property id the call's id, if the model gave one, sent back with the result.
 */
data class PlacesNearCall(
    val name: String,
    val id: String?,
    val latitude: Double?,
    val longitude: Double?,
    val radiusMeters: Double?,
)
