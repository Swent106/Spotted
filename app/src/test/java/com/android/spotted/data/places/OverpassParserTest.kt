// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import com.android.spotted.model.places.PlaceKind
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Runs with Robolectric for a real `org.json` (the JVM unit tests only get empty stubs). */
@RunWith(RobolectricTestRunner::class)
class OverpassParserTest {

  private val epfl = Location(46.5191, 6.5668)

  private fun sample(): String =
      checkNotNull(javaClass.classLoader?.getResource("overpass_epfl.json")).readText()

  @Test
  fun parse_keepsEachKnownKind_closestFirst() {
    val places = OverpassParser.parse(sample(), epfl)

    assertEquals(
        listOf(
            PlaceKind.BUSY_ROAD,
            PlaceKind.GARDEN,
            PlaceKind.FIELD,
            PlaceKind.PARK,
            PlaceKind.WATER,
            PlaceKind.WOOD,
            PlaceKind.RESIDENTIAL,
            PlaceKind.WATER,
        ),
        places.map { it.kind },
    )
    assertEquals(places.sortedBy { it.distanceMeters }, places)
  }

  @Test
  fun parse_givesNameDistanceAndDirection() {
    val places = OverpassParser.parse(sample(), epfl)

    val garden = places.single { it.kind == PlaceKind.GARDEN }
    assertEquals("Jardin des Plantes", garden.name)
    assertEquals(Location(46.5185, 6.5668), garden.location)
    assertEquals(67.0, garden.distanceMeters.toDouble(), 2.0)
    assertEquals("S", garden.direction)

    val lake = places.single { it.name == "Lac Léman" }
    assertEquals(460.0, lake.distanceMeters.toDouble(), 5.0)
    assertEquals("S", lake.direction)

    assertEquals("NE", places.single { it.kind == PlaceKind.PARK }.direction)
    assertEquals("N", places.single { it.kind == PlaceKind.RESIDENTIAL }.direction)
    assertEquals("SE", places.single { it.name == "La Sorge" }.direction)
  }

  @Test
  fun parse_placeWithoutName_isKept_withANullName() {
    val places = OverpassParser.parse(sample(), epfl)

    val field = places.single { it.kind == PlaceKind.FIELD }
    assertNull(field.name)
    assertEquals("W", field.direction)
    assertNull(places.single { it.kind == PlaceKind.WOOD }.name)
  }

  @Test
  fun parse_dropsUnknownTags_noTags_andNoPosition() {
    val names = OverpassParser.parse(sample(), epfl).map { it.name }

    assertTrue("Parking P1" !in names)
    assertTrue("Parc sans position" !in names)
    assertEquals(8, names.size)
  }

  @Test
  fun parse_keepsOnlyTheClosestPieceOfANamedRoad() {
    val roads = OverpassParser.parse(sample(), epfl).filter { it.name == "Route Cantonale" }

    assertEquals(1, roads.size)
    assertEquals(Location(46.5190, 6.5670), roads.single().location)
  }

  @Test
  fun parse_keepsUnnamedPlacesOfTheSameKindApart() {
    val json =
        elements(
            """{ "type": "way", "center": { "lat": 46.5193, "lon": 6.5645 }, "tags": { "landuse": "meadow" } }""",
            """{ "type": "way", "center": { "lat": 46.5170, "lon": 6.5690 }, "tags": { "landuse": "grass" } }""",
        )

    assertEquals(2, OverpassParser.parse(json, epfl).size)
  }

  @Test
  fun parse_mapsEveryKindItKnows() {
    val tags =
        mapOf(
            "\"natural\": \"grassland\"" to PlaceKind.FIELD,
            "\"landuse\": \"farmland\"" to PlaceKind.FIELD,
            "\"landuse\": \"forest\"" to PlaceKind.WOOD,
            "\"waterway\": \"canal\"" to PlaceKind.WATER,
            "\"highway\": \"motorway\"" to PlaceKind.BUSY_ROAD,
            "\"highway\": \"trunk\"" to PlaceKind.BUSY_ROAD,
            "\"highway\": \"secondary\"" to PlaceKind.BUSY_ROAD,
        )
    for ((tag, kind) in tags) {
      val json = elements("""{ "type": "node", "lat": 46.52, "lon": 6.567, "tags": { $tag } }""")
      assertEquals(tag, listOf(kind), OverpassParser.parse(json, epfl).map { it.kind })
    }
  }

  @Test
  fun parse_ignoresSmallRoads() {
    val json =
        elements(
            """{ "type": "way", "center": { "lat": 46.52, "lon": 6.567 }, "tags": { "highway": "residential" } }"""
        )

    assertTrue(OverpassParser.parse(json, epfl).isEmpty())
  }

  @Test
  fun parse_blankName_isNull() {
    val json =
        elements(
            """{ "type": "node", "lat": 46.52, "lon": 6.567, "tags": { "leisure": "park", "name": " " } }"""
        )

    assertNull(OverpassParser.parse(json, epfl).single().name)
  }

  @Test
  fun parse_capsTheList_keepingTheClosest() {
    val nodes =
        (1..40).map { i ->
          """{ "type": "node", "lat": ${46.5191 + i * 0.0001}, "lon": 6.5668, "tags": { "leisure": "garden" } }"""
        }

    val places = OverpassParser.parse(elements(*nodes.toTypedArray()), epfl)

    assertEquals(OverpassParser.MAX_PLACES, places.size)
    assertEquals(11.0, places.first().distanceMeters.toDouble(), 1.0)
    assertEquals(2, OverpassParser.parse(elements(*nodes.toTypedArray()), epfl, limit = 2).size)
  }

  @Test
  fun parse_noElements_isEmpty() {
    assertTrue(OverpassParser.parse(elements(), epfl).isEmpty())
  }

  @Test
  fun parse_malformedAnswer_throws() {
    assertThrows(JSONException::class.java) { OverpassParser.parse("<html>busy</html>", epfl) }
    assertThrows(JSONException::class.java) { OverpassParser.parse("""{ "remark": "x" }""", epfl) }
  }

  private fun elements(vararg elements: String) =
      """{ "elements": [ ${elements.joinToString(",")} ] }"""
}
