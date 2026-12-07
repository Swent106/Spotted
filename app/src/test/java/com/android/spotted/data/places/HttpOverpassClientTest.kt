// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.places

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URLDecoder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Tests the real HTTP client against a small local server (the JDK's), not the internet. */
class HttpOverpassClientTest {

  private var status = 200
  private var answer = """{ "elements": [] }"""
  private var receivedBody = ""
  private var receivedMethod = ""
  private var receivedHeaders = mapOf<String, String?>()

  private val server =
      HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/api/interpreter") { exchange ->
          receivedMethod = exchange.requestMethod
          receivedHeaders =
              listOf("Content-Type", "User-Agent").associateWith {
                exchange.requestHeaders.getFirst(it)
              }
          receivedBody = exchange.requestBody.bufferedReader().readText()
          val bytes = answer.toByteArray()
          exchange.sendResponseHeaders(status, bytes.size.toLong())
          exchange.responseBody.use { it.write(bytes) }
        }
        start()
      }

  private val client = HttpOverpassClient("http://127.0.0.1:${server.address.port}/api/interpreter")

  @After
  fun stopServer() {
    server.stop(0)
  }

  @Test
  fun fetch_postsTheFormEncodedQuery_andReturnsTheAnswer() {
    answer = """{ "elements": [ { "id": 1 } ] }"""

    val result = client.fetch("[out:json];nwr[\"leisure\"~\"^(park)$\"];out center tags;")

    assertEquals(answer, result)
    assertEquals("POST", receivedMethod)
    assertEquals("application/x-www-form-urlencoded", receivedHeaders["Content-Type"])
    assertEquals("Spotted-app", receivedHeaders["User-Agent"])
    assertEquals(
        "[out:json];nwr[\"leisure\"~\"^(park)$\"];out center tags;",
        URLDecoder.decode(receivedBody.removePrefix("data="), "UTF-8"),
    )
  }

  @Test
  fun fetch_serverBusy_throwsAnIOException() {
    status = 504
    answer = "Gateway timeout"

    val error = assertThrows(IOException::class.java) { client.fetch("[out:json];") }
    assertEquals("Overpass answered 504", error.message)
  }

  @Test
  fun fetch_serverUnreachable_throwsAnIOException() {
    server.stop(0)

    assertThrows(IOException::class.java) { client.fetch("[out:json];") }
  }
}
