// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.utils

import com.android.spotted.model.tag.NfcAvailability
import com.android.spotted.model.tag.ScannedTag
import com.android.spotted.model.tag.TagIdSource
import com.android.spotted.model.tag.TagReader
import com.android.spotted.model.tag.TagWriteOutcome
import com.android.spotted.model.tag.TagWriter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf

/**
 * NFC for the end-to-end tests, which run on emulators without NFC. It is always available, a write
 * succeeds as soon as it starts (a blank tag gets the id the app chose), and [tap] plays a tag held
 * against the phone.
 */
object FakeNfc : TagReader, TagWriter {

  private val taps = MutableSharedFlow<ScannedTag>(extraBufferCapacity = 1)

  override val availability: Flow<NfcAvailability> = flowOf(NfcAvailability.AVAILABLE)

  override val scans: Flow<ScannedTag> = taps

  /** Whether a screen is reading tags right now; a [tap] before that would be lost. */
  val isReading: Boolean
    get() = taps.subscriptionCount.value > 0

  /** Plays a tap of the tag holding the Spotted URL of [tagId]. Call it once [isReading]. */
  fun tap(tagId: String) {
    check(isReading) { "No screen is reading tags: the tap would be lost" }
    check(taps.tryEmit(ScannedTag(tagId, TagIdSource.SPOTTED_URL))) { "The tap was not delivered" }
  }

  override suspend fun writeOnNextTap(newTagId: String): Result<TagWriteOutcome> =
      Result.success(TagWriteOutcome.Written(newTagId))
}
