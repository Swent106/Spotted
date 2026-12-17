// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.thanks

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Unit tests for the text of a helper's chip on the "Thank your helpers" screen. */
@RunWith(AndroidJUnit4::class)
class ThanksScreenFormatTest {
  private val resources = ApplicationProvider.getApplicationContext<Context>().resources

  private val utc = TimeZone.getTimeZone("UTC")

  /** 3 Dec 2025, 14:00 UTC. */
  private val dec3 = 1_764_770_400_000L

  private fun helper(seenAtMillis: Long = dec3, confirmedSightings: Int = 1) =
      ThankableHelper("helper", "sighting", null, seenAtMillis, confirmedSightings)

  @Test
  fun helperLabel_oneSighting_isSingular() {
    assertEquals("Seen 3 Dec · 1 sighting", helperLabel(helper(), resources, utc, Locale.UK))
  }

  @Test
  fun helperLabel_severalSightings_isPlural() {
    assertEquals(
        "Seen 3 Dec · 2 sightings",
        helperLabel(helper(confirmedSightings = 2), resources, utc, Locale.UK),
    )
  }

  @Test
  fun helperLabel_usesTheGivenTimeZoneForTheDay() {
    // 23:30 UTC on 3 Dec is already 4 Dec in Zurich
    val lateEvening = dec3 + (9 * 60 + 30) * 60_000L

    assertEquals(
        "Seen 4 Dec · 1 sighting",
        helperLabel(
            helper(lateEvening),
            resources,
            TimeZone.getTimeZone("Europe/Zurich"),
            Locale.UK,
        ),
    )
  }
}
