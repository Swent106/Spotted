// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.sync

import kotlinx.coroutines.flow.Flow

/** Why the server refused a write the repository had already returned from. */
enum class WriteRejectionReason {
  /** The Firestore rules refused it (e.g. editing someone else's pet). */
  PERMISSION_DENIED,
  /**
   * The document it changes doesn't exist. Rare: rules that read the stored document (e.g. its
   * owner) refuse such a write first, as [PERMISSION_DENIED].
   */
  NOT_FOUND,
  OTHER,
}

/** What a write changes, set by the repository that makes it, so a message can name it. */
enum class WriteKind {
  PET,
  ALERT,
  PROFILE,
  BLOCK,
  SIGHTING,
  PHOTO,
  REPORT,
  PREFERENCES,
}

/**
 * A write the server refused: [reason], [documentPath], the path of the document it wrote (e.g.
 * `pets/abc123`), and [kind], what it changes.
 */
data class WriteRejection(
    val reason: WriteRejectionReason,
    val documentPath: String,
    val kind: WriteKind,
)

/**
 * Collects the writes the server refuses after the repository returned. Saves don't wait for the
 * server (offline, it would never answer), so a refusal arrives later and is reported here, once
 * per write.
 *
 * Known limit: a write still waiting when the app is killed is sent on the next start, but nobody
 * listens for its answer any more, so a refusal of it is not reported.
 */
interface WriteRejectionReporter {
  /**
   * Each refusal once, to one collector. Refusals made while nobody collects are kept (a few) until
   * someone does.
   */
  val rejections: Flow<WriteRejection>

  fun report(rejection: WriteRejection)
}
