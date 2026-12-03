// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import com.android.spotted.model.places.PlaceKind
import kotlin.math.cos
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

  /** A real Overpass answer around EPFL (300 m, 2026-12-02), cut to 12 elements. */
  private fun sample(): String =
      checkNotNull(javaClass.classLoader?.getResource("overpass_epfl.json")).readText()

  // ===================== The real answer =====================

  @Test
  fun realAnswer_givesEachPlace_closestFirst() {
    val places = OverpassParser.parse(sample(), epfl)

    assertEquals(
        listOf(
            PlaceKind.GARDEN,
            PlaceKind.FIELD,
            PlaceKind.FIELD,
            PlaceKind.PARK,
            PlaceKind.WATER,
            PlaceKind.FIELD,
            PlaceKind.PARK,
            PlaceKind.BUSY_ROAD,
            PlaceKind.RESIDENTIAL,
            PlaceKind.BUSY_ROAD,
            PlaceKind.WOOD,
        ),
        places.map { it.kind },
    )
    // Computed separately (Python) from the same file
    assertEquals(
        listOf(60, 85, 118, 145, 161, 188, 208, 211, 231, 232, 274),
        places.map { it.distanceMeters },
    )
  }

  @Test
  fun realAnswer_namedPlace_hasItsNameClosestPointAndDirection() {
    val pond = OverpassParser.parse(sample(), epfl).single { it.name == "Biotope humide" }

    assertEquals(PlaceKind.WATER, pond.kind)
    assertEquals(161, pond.distanceMeters)
    assertEquals("S", pond.direction)
    assertEquals(46.5176554, pond.location.latitude, 1e-6)
    assertEquals(6.5668778, pond.location.longitude, 1e-6)
  }

  @Test
  fun realAnswer_relation_usesItsMembersOutline() {
    val garden = OverpassParser.parse(sample(), epfl).first()

    assertEquals(PlaceKind.GARDEN, garden.kind)
    assertNull(garden.name)
    assertEquals("SW", garden.direction)
    val lawn = OverpassParser.parse(sample(), epfl)[1]
    assertEquals(85, lawn.distanceMeters)
    assertEquals("W", lawn.direction)
  }

  @Test
  fun realAnswer_keepsOnlyTheClosestPieceOfANamedRoad() {
    val roads = OverpassParser.parse(sample(), epfl).filter { it.name == "Route Cantonale" }

    assertEquals(1, roads.size)
    assertEquals(211, roads.single().distanceMeters)
  }

  @Test
  fun realAnswer_outlineCutByTheBox_stillGivesItsClosestPoint() {
    // This forest's outline leaves the search box: 8 of its points are null
    val wood = OverpassParser.parse(sample(), epfl).single { it.kind == PlaceKind.WOOD }

    assertEquals(274, wood.distanceMeters)
    assertEquals("N", wood.direction)
  }

  // ===================== The geometry =====================

  @Test
  fun bigShape_isAtItsNearestEdge_notItsMiddle() {
    // A lake 2 km wide whose shore is 50 m south: its middle is 1 km away
    val lake = way(tags = """"natural": "water"""", square(-1000.0, -2050.0, 1000.0, -50.0))

    val place = OverpassParser.parse(elements(lake), epfl).single()

    assertEquals(50, place.distanceMeters)
    assertEquals("S", place.direction)
  }

  @Test
  fun pointInsideAnArea_isHere_atZeroMetres() {
    val field = way(tags = """"landuse": "meadow"""", square(-100.0, -100.0, 100.0, 100.0))

    val place = OverpassParser.parse(elements(field), epfl).single()

    assertEquals(0, place.distanceMeters)
    assertEquals(OverpassParser.HERE, place.direction)
    assertEquals(epfl, place.location)
  }

  @Test
  fun pointInARelationHole_isOutside_atTheHoleEdge() {
    // A lake around us, with an island (an "inner" ring) we stand on, 30 m from its shore
    val lake =
        """{ "type": "relation", "tags": { "natural": "water" }, "members": [
          { "type": "way", "role": "outer", "geometry": ${points(square(-500.0, -500.0, 500.0, 500.0))} },
          { "type": "way", "role": "inner", "geometry": ${points(square(-30.0, -40.0, 40.0, 40.0))} }
        ] }"""

    val place = OverpassParser.parse(elements(lake), epfl).single()

    assertEquals(30, place.distanceMeters)
    assertEquals("W", place.direction)
  }

  @Test
  fun longRoad_isAtItsClosestPoint_betweenTwoFarPoints() {
    // Two points 1 km apart, the road passing 20 m north of us
    val road = way(tags = """"highway": "primary"""", listOf(-500.0 to 20.0, 500.0 to 20.0))

    val place = OverpassParser.parse(elements(road), epfl).single()

    assertEquals(20, place.distanceMeters)
    assertEquals("N", place.direction)
  }

  @Test
  fun nullPoints_cutTheLine_soNoSegmentJumpsTheGap() {
    // Without the cut, the segment from -300 to 300 would pass 10 m from us
    val road =
        """{ "type": "way", "tags": { "highway": "primary" }, "geometry": [
          ${point(-400.0, 10.0)}, ${point(-300.0, 10.0)}, null, ${point(300.0, 10.0)}, ${point(400.0, 10.0)}
        ] }"""

    assertEquals(300, OverpassParser.parse(elements(road), epfl).single().distanceMeters)
  }

  @Test
  fun closedOutlineCutByTheBox_isNotTreatedAsInside() {
    // Closed, but with a null: we can't know the real shape, so only the distance to an edge
    val geometry = square(-100.0, -100.0, 100.0, 100.0).map { point(it.first, it.second) }
    val field =
        """{ "type": "way", "tags": { "landuse": "meadow" }, "geometry": [
          ${geometry[0]}, ${geometry[1]}, null, ${geometry[2]}, ${geometry[3]}, ${geometry[4]}
        ] }"""

    val place = OverpassParser.parse(elements(field), epfl).single()

    assertTrue(place.distanceMeters > 0)
  }

  @Test
  fun node_isAtItsOwnPosition() {
    val garden =
        """{ "type": "node", ${point(0.0, 67.0).trim('{', '}', ' ')}, "tags": { "leisure": "garden" } }"""

    val place = OverpassParser.parse(elements(garden), epfl).single()

    assertEquals(67, place.distanceMeters)
    assertEquals("N", place.direction)
  }

  // ===================== Tags, names, list =====================

  @Test
  fun parse_mapsEveryKindItKnows() {
    val tags =
        mapOf(
            "\"leisure\": \"park\"" to PlaceKind.PARK,
            "\"natural\": \"grassland\"" to PlaceKind.FIELD,
            "\"landuse\": \"farmland\"" to PlaceKind.FIELD,
            "\"landuse\": \"forest\"" to PlaceKind.WOOD,
            "\"natural\": \"wood\"" to PlaceKind.WOOD,
            "\"waterway\": \"canal\"" to PlaceKind.WATER,
            "\"waterway\": \"river\"" to PlaceKind.WATER,
            "\"highway\": \"motorway\"" to PlaceKind.BUSY_ROAD,
            "\"highway\": \"trunk\"" to PlaceKind.BUSY_ROAD,
            "\"highway\": \"secondary\"" to PlaceKind.BUSY_ROAD,
            "\"landuse\": \"residential\"" to PlaceKind.RESIDENTIAL,
        )
    for ((tag, kind) in tags) {
      val json = elements(way(tag, listOf(0.0 to 50.0, 10.0 to 50.0)))
      assertEquals(tag, listOf(kind), OverpassParser.parse(json, epfl).map { it.kind })
    }
  }

  @Test
  fun parse_dropsUnknownTags_noTags_andNoPosition() {
    val json =
        elements(
            way(""""amenity": "parking"""", listOf(0.0 to 10.0, 5.0 to 10.0)),
            """{ "type": "way", "geometry": ${points(listOf(0.0 to 10.0, 5.0 to 10.0))} }""",
            """{ "type": "way", "tags": { "leisure": "park" }, "geometry": [] }""",
            """{ "type": "way", "tags": { "leisure": "park" }, "geometry": [null, null] }""",
            """{ "type": "relation", "tags": { "leisure": "park" } }""",
            """{ "type": "node", "tags": { "leisure": "park" } }""",
        )

    assertTrue(OverpassParser.parse(json, epfl).isEmpty())
  }

  @Test
  fun parse_ignoresSmallRoads() {
    val json = elements(way(""""highway": "residential"""", listOf(0.0 to 10.0, 5.0 to 10.0)))

    assertTrue(OverpassParser.parse(json, epfl).isEmpty())
  }

  @Test
  fun parse_blankName_isNull_andUnnamedPlacesAreAllKept() {
    val json =
        elements(
            way(""""leisure": "park", "name": " """", listOf(0.0 to 10.0, 5.0 to 10.0)),
            way(""""leisure": "park"""", listOf(0.0 to 90.0, 5.0 to 90.0)),
        )

    val places = OverpassParser.parse(json, epfl)

    assertEquals(2, places.size)
    assertNull(places.first().name)
  }

  @Test
  fun parse_capsTheList_keepingTheClosest() {
    val gardens =
        (1..40).map { i ->
          """{ "type": "node", ${point(0.0, i * 10.0).trim('{', '}', ' ')}, "tags": { "leisure": "garden" } }"""
        }

    val places = OverpassParser.parse(elements(*gardens.toTypedArray()), epfl)

    assertEquals(OverpassParser.MAX_PLACES, places.size)
    assertEquals(10, places.first().distanceMeters)
    assertEquals(2, OverpassParser.parse(elements(*gardens.toTypedArray()), epfl, limit = 2).size)
  }

  // ===================== Errors =====================

  @Test
  fun parse_noElements_isEmpty() {
    assertTrue(OverpassParser.parse(elements(), epfl).isEmpty())
  }

  @Test
  fun parse_remark_isAnError_evenWithA200AndPlaces() {
    val timedOut =
        """{ "version": 0.6, "elements": [ ${way(""""leisure": "park"""", listOf(0.0 to 10.0, 5.0 to 10.0))} ],
          "remark": "runtime error: Query timed out in \"query\" at line 1 after 16 seconds." }"""

    val error =
        assertThrows(OverpassRemarkException::class.java) { OverpassParser.parse(timedOut, epfl) }
    assertTrue(error.message!!.contains("Query timed out"))
  }

  @Test
  fun parse_malformedAnswer_throws() {
    assertThrows(JSONException::class.java) { OverpassParser.parse("<html>busy</html>", epfl) }
    assertThrows(JSONException::class.java) { OverpassParser.parse("""{ "version": 0.6 }""", epfl) }
  }

  // ===================== Helpers: shapes in metres around EPFL (x east, y north)
  // =====================

  private fun point(x: Double, y: Double): String {
    val latitude = epfl.latitude + y / METERS_PER_DEGREE
    val longitude = epfl.longitude + x / (METERS_PER_DEGREE * cos(Math.toRadians(epfl.latitude)))
    return """{ "lat": $latitude, "lon": $longitude }"""
  }

  private fun points(shape: List<Pair<Double, Double>>) =
      shape.joinToString(", ", "[", "]") { point(it.first, it.second) }

  /** A closed square, from (west, south) to (east, north). */
  private fun square(west: Double, south: Double, east: Double, north: Double) =
      listOf(west to south, east to south, east to north, west to north, west to south)

  private fun way(tags: String, shape: List<Pair<Double, Double>>) =
      """{ "type": "way", "tags": { $tags }, "geometry": ${points(shape)} }"""

  private fun elements(vararg elements: String) =
      """{ "elements": [ ${elements.joinToString(",")} ] }"""
}
