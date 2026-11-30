// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverpassQueryTest {

  private val query = overpassQuery(Location(46.5191, 6.5668), 500.0)

  @Test
  fun query_asksForJson_withTheCentresAndTags() {
    assertTrue(query.startsWith("[out:json][timeout:15];("))
    assertTrue(query.endsWith(");out center tags;"))
  }

  @Test
  fun query_searchesAroundThePoint_withTheRadius() {
    assertTrue(query.contains("(around:500,46.519100,6.566800)"))
  }

  @Test
  fun query_asksForEachKnownTag_once() {
    for ((key, values) in OverpassParser.KNOWN_TAGS) {
      val filter = "[\"$key\"~\"^(${values.joinToString("|")})$\"]"
      assertEquals(filter, 1, query.split(filter).size - 1)
    }
    assertTrue(query.contains("\"highway\"~\"^(motorway|trunk|primary|secondary)$\""))
  }

  @Test
  fun query_usesADotForDecimals_whateverTheLocale() {
    val previous = java.util.Locale.getDefault()
    try {
      java.util.Locale.setDefault(java.util.Locale.FRANCE)
      assertTrue(
          overpassQuery(Location(46.5, 6.5), 250.4).contains("(around:250,46.500000,6.500000)")
      )
    } finally {
      java.util.Locale.setDefault(previous)
    }
  }
}
