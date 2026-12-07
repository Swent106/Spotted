// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import com.android.spotted.model.places.PlaceKind
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Runs with Robolectric for a real `org.json`; the network is replaced by a fake client. */
@RunWith(RobolectricTestRunner::class)
class PlacesRepositoryOverpassTest {

  private val epfl = Location(46.5191, 6.5668)

  private val sample: String =
      checkNotNull(javaClass.classLoader?.getResource("overpass_epfl.json")).readText()

  /** Every query sent to the fake server. */
  private val queries = mutableListOf<String>()

  /** A repository whose server records the query and answers with [answer]. */
  private fun TestScope.repository(answer: () -> String) =
      PlacesRepositoryOverpass(
          client = {
            queries += it
            answer()
          },
          ioDispatcher = StandardTestDispatcher(testScheduler),
      )

  @Test
  fun placesNear_sendsTheQuery_andReturnsTheParsedPlaces() = runTest {
    val result = repository { sample }.placesNear(epfl, 500.0)

    assertEquals(listOf(overpassQuery(epfl, 500.0)), queries)
    val places = result.getOrThrow()
    assertEquals(11, places.size)
    assertEquals(PlaceKind.GARDEN, places.first().kind)
  }

  @Test
  fun placesNear_overpassTimedOut_isAFailure_notAnEmptyArea() = runTest {
    val result = repository {
      """{ "elements": [], "remark": "runtime error: Query timed out in \"query\" at line 1 after 16 seconds." }"""
    }
        .placesNear(epfl, 500.0)

    assertTrue(result.exceptionOrNull() is OverpassRemarkException)
  }

  @Test
  fun placesNear_cancelled_isThrownAgain_notTurnedIntoAFailure() = runTest {
    val cancelled = CancellationException("the screen was closed")

    val thrown = runCatching { repository { throw cancelled }.placesNear(epfl, 500.0) }

    // runCatching only sees it if placesNear threw it again instead of returning a failure. It
    // may be a copy: coroutines recreate an exception crossing withContext to add a stack trace
    val error = thrown.exceptionOrNull()
    assertTrue("$thrown", error is CancellationException)
    assertEquals(cancelled.message, error?.message)
  }

  @Test
  fun placesNear_networkError_isAFailure() = runTest {
    val result = repository { throw IOException("Overpass answered 504") }.placesNear(epfl, 500.0)

    assertTrue(result.exceptionOrNull() is IOException)
  }

  @Test
  fun placesNear_unreadableAnswer_isAFailure() = runTest {
    val result = repository { "<html>Too many requests</html>" }.placesNear(epfl, 500.0)

    assertTrue(result.isFailure)
  }

  @Test
  fun placesNear_emptyArea_isAnEmptyList() = runTest {
    val result = repository { """{ "elements": [] }""" }.placesNear(epfl, 500.0)

    assertEquals(emptyList<Any>(), result.getOrThrow())
  }

  @Test
  fun placesNear_radiusNotPositive_failsWithoutCallingTheServer() = runTest {
    for (radius in listOf(0.0, -10.0, Double.NaN)) {
      val result = repository { error("must not be called") }.placesNear(epfl, radius)
      assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }
    assertTrue(queries.isEmpty())
  }
}
