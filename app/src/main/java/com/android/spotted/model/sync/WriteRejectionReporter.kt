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

/**
 * Collects the writes the server refuses after the repository returned. Saves don't wait for the
 * server (offline, it would never answer), so a refusal arrives later and is reported here, once
 * per write.
 *
 * Known limit: a write still waiting when the app is killed is sent on the next start, but nobody
 * listens for its answer any more, so a refusal of it is not reported.
 */
interface WriteRejectionReporter {
  /** Each refusal once, as it arrives. Not replayed: a refusal nobody collects is dropped. */
  val rejections: Flow<WriteRejectionReason>

  fun report(reason: WriteRejectionReason)
}
