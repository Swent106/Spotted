// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * A text a ViewModel puts in its state, such as an error message: the id of a string in strings.xml
 * and its arguments. A ViewModel has no `Context`, so the screen turns it into text with
 * [asString], in the user's language (#690).
 *
 * Tests compare it as a value: `UiText(R.string.my_alert_load_failed)`.
 */
data class UiText(@StringRes val id: Int, val args: List<Any> = emptyList()) {

  /** The text, for code outside a composable (a snackbar launched from an effect, a test). */
  fun asString(resources: Resources): String = resources.getString(id, *args.toTypedArray())
}

/** The text of this [UiText], in the user's language. */
@Composable fun UiText.asString(): String = stringResource(id, *args.toTypedArray())
