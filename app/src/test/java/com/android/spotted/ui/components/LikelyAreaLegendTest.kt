// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The likely area's legend: metres under 1 km (rounded to 10 m), then kilometres. */
@RunWith(AndroidJUnit4::class)
class LikelyAreaLegendTest {
  private val resources = ApplicationProvider.getApplicationContext<Context>().resources

  @Test
  fun underOneKilometre_isInMetres() {
    assertEquals("Most likely area · 400 m", likelyAreaLegend(400.0, resources))
    assertEquals("Most likely area · 440 m", likelyAreaLegend(437.2, resources))
    assertEquals("Most likely area · 0 m", likelyAreaLegend(-50.0, resources))
  }

  @Test
  fun fromOneKilometre_isInKilometres() {
    // 995 m rounds to 1000 m: shown in km, not as "1000 m"
    assertEquals("Most likely area · 1.0 km", likelyAreaLegend(995.0, resources))
    assertEquals("Most likely area · 2.4 km", likelyAreaLegend(2_400.0, resources))
    assertEquals("Most likely area · 12 km", likelyAreaLegend(12_400.0, resources))
  }
}
