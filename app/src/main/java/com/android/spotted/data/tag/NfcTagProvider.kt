// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.tag

import android.app.Activity
import com.android.spotted.model.tag.TagReader
import com.android.spotted.model.tag.TagWriter

/**
 * Gives the screens their [TagReader] and [TagWriter]: the phone's NFC by default. End-to-end tests
 * replace [createReader] and [createWriter] with a fake, since emulators have no NFC, then put the
 * defaults back.
 */
object NfcTagProvider {
  @Volatile var createReader: (Activity) -> TagReader = { NfcTagReader(it) }

  @Volatile var createWriter: (Activity) -> TagWriter = { NfcTagWriter(it) }
}
