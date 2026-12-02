// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverpassQueryTest {

  private val query = overpassQuery(Location(46.5191, 6.5668), 500.0)

  @Test
  fun query_asksForJson_andTheOutlines_cutToTheSquareAroundTheCircle() {
    assertTrue(query.startsWith("[out:json][timeout:15];("))
    // 500 m around EPFL: 0.0045° of latitude, 0.0065° of longitude (computed separately)
    assertTrue(query.endsWith(");out geom(46.514603,6.560265,46.523597,6.573335);"))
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
      val query = overpassQuery(Location(46.5, 6.5), 250.4)
      assertTrue(query.contains("(around:250,46.500000,6.500000)"))
      assertTrue(query.contains("out geom(46.497748,"))
    } finally {
      java.util.Locale.setDefault(previous)
    }
  }
}
