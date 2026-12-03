// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.android.spotted.model.Location
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlacesRepository
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sends an Overpass query and returns the raw answer. Blocking: call it off the main thread. */
fun interface OverpassClient {
  /** @throws IOException if the server can't be reached or doesn't answer 200. */
  fun fetch(query: String): String
}

/**
 * [PlacesRepository] backed by OpenStreetMap, through the public Overpass API (free, no key).
 *
 * The public server has fair-use limits and is sometimes busy (it then answers 429 or 504): that
 * comes back as a failure, like no network.
 *
 * @param client sends the query; tests replace it so they don't need the internet.
 * @param ioDispatcher where the blocking request and the parsing run.
 */
class PlacesRepositoryOverpass(
    private val client: OverpassClient = HttpOverpassClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PlacesRepository {

  override suspend fun placesNear(center: Location, radiusMeters: Double): Result<List<Place>> {
    if (!(radiusMeters > 0)) {
      return Result.failure(IllegalArgumentException("The radius must be positive"))
    }
    return try {
      withContext(ioDispatcher) {
        val answer = client.fetch(overpassQuery(center, radiusMeters))
        Result.success(OverpassParser.parse(answer, center))
      }
    } catch (exception: CancellationException) {
      throw exception
    } catch (exception: Exception) {
      Result.failure(exception)
    }
  }
}

/** [OverpassClient] posting to the public Overpass server with [HttpURLConnection]. */
class HttpOverpassClient(private val endpoint: String = OVERPASS_ENDPOINT) : OverpassClient {

  override fun fetch(query: String): String {
    val connection = URL(endpoint).openConnection() as HttpURLConnection
    try {
      connection.requestMethod = "POST"
      connection.connectTimeout = TIMEOUT_MILLIS
      connection.readTimeout = TIMEOUT_MILLIS
      connection.doOutput = true
      connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
      // Overpass asks clients to say who they are; a generic name, nothing about the user
      connection.setRequestProperty("User-Agent", USER_AGENT)
      connection.outputStream.use {
        it.write("data=${URLEncoder.encode(query, "UTF-8")}".toByteArray())
      }
      val code = connection.responseCode
      if (code != HttpURLConnection.HTTP_OK) {
        throw IOException("Overpass answered $code")
      }
      return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
      connection.disconnect()
    }
  }

  private companion object {
    const val OVERPASS_ENDPOINT = "https://overpass-api.de/api/interpreter"
    const val USER_AGENT = "Spotted-app"
    const val TIMEOUT_MILLIS = 20_000
  }
}
