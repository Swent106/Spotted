// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiTextTest {
  private val resources = ApplicationProvider.getApplicationContext<Context>().resources

  @Test
  fun asString_withoutArguments_readsTheString() {
    assertEquals("Cancel", UiText(R.string.cancel).asString(resources))
  }

  @Test
  fun asString_withArguments_fillsThemIn() {
    assertEquals(
        "Milo is already reported missing",
        UiText(R.string.report_missing_already_missing_title, listOf("Milo")).asString(resources),
    )
  }

  @Test
  fun equality_comparesTheIdAndTheArguments() {
    assertEquals(UiText(R.string.cancel), UiText(R.string.cancel))
    assertNotEquals(UiText(R.string.cancel), UiText(R.string.ok))
    assertNotEquals(
        UiText(R.string.report_missing_already_missing_title, listOf("Milo")),
        UiText(R.string.report_missing_already_missing_title, listOf("Luna")),
    )
  }
}
