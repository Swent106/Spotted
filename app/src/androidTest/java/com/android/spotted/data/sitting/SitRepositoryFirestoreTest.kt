// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sitting

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.sitting.AlreadyOfferedException
import com.android.spotted.model.sitting.SitOffer
import com.android.spotted.model.sitting.SitRequest
import com.android.spotted.model.sitting.SitStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [SitRepositoryFirestore] against the Firestore emulator, with its security rules. Two accounts
 * take turns: the owner of a pet, and a trusted sitter (their trust score is seeded).
 */
@RunWith(AndroidJUnit4::class)
class SitRepositoryFirestoreTest {
  private lateinit var firestore: FirebaseFirestore
  private lateinit var auth: FirebaseAuth
  private lateinit var repository: SitRepositoryFirestore
  private lateinit var owner: String
  private lateinit var sitter: String
  private val run = UUID.randomUUID().toString().take(8)
  private val ownerEmail = "owner-$run@spotted.test"
  private val sitterEmail = "sitter-$run@spotted.test"
  private val petId = "pet-$run"

  // Paths written in the tests, deleted past the rules (no client may delete them)
  private val writtenPaths = mutableListOf<String>()

  @Before
  fun setUp() = runBlocking {
    firestore = FirebaseFirestore.getInstance()
    auth = FirebaseAuth.getInstance()
    repository = SitRepositoryFirestore(firestore)
    sitter = auth.createUserWithEmailAndPassword(sitterEmail, PASSWORD).await().user!!.uid
    owner = auth.createUserWithEmailAndPassword(ownerEmail, PASSWORD).await().user!!.uid
    seed("pets/$petId", mapOf("ownerId" to string(owner), "name" to string("Milo")))
    // TrustLevel.TRUSTED: 3 judged sightings and a score of at least 0.4
    seed("trust/$sitter", mapOf("score" to mapOf("doubleValue" to 0.5), "judged" to long(3)))
  }

  @After
  fun tearDown() = runBlocking {
    writtenPaths.forEach { runCatching { emulatorRequest("DELETE", it) } }
    auth.signOut()
  }

  private suspend fun signInAs(email: String) {
    auth.signOut()
    auth.signInWithEmailAndPassword(email, PASSWORD).await()
  }

  /** The owner publishes a request for their pet; returns it. Signed in as the owner after. */
  private suspend fun publishRequest(
      createdAtMillis: Long = System.currentTimeMillis()
  ): SitRequest {
    signInAs(ownerEmail)
    val request =
        SitRequest(
            id = repository.getNewId(),
            ownerId = owner,
            petId = petId,
            petName = "Milo",
            petSpecies = Species.CAT,
            fromMillis = System.currentTimeMillis() + DAY,
            toMillis = System.currentTimeMillis() + 3 * DAY,
            area = "Ouchy, Lausanne",
            location = Location(46.5, 6.6),
            note = "Twice a day",
            createdAtMillis = createdAtMillis,
        )
    repository.createRequest(request).getOrThrow()
    writtenPaths += "sitRequests/${request.id}"
    return request
  }

  private fun offerOf(request: SitRequest) =
      SitOffer(request.id, sitter, "Sam", "Happy to help", "sam@example.com", 1_000L)

  @Test
  fun aPublishedRequest_isReadBack_asOpen_andAsTheOwners() = runBlocking {
    val request = publishRequest()

    assertEquals(request, repository.getRequest(request.id).getOrThrow())
    signInAs(sitterEmail)
    assertTrue(request in repository.getOpenRequests().getOrThrow())
    assertEquals(listOf(request), repository.getRequestsByOwner(owner).getOrThrow())
  }

  @Test
  fun getRequest_ofAMissingRequest_isNull() = runBlocking {
    signInAs(ownerEmail)
    assertNull(repository.getRequest("missing-$run").getOrThrow())
  }

  @Test
  fun aTrustedSitter_offersOnce_andTheOwnerAcceptsThem() = runBlocking {
    val request = publishRequest()
    signInAs(sitterEmail)
    assertFalse(repository.hasOffered(request.id, sitter).getOrThrow())

    repository.offer(offerOf(request)).getOrThrow()
    writtenPaths += "sitRequests/${request.id}/offers/$sitter"

    assertTrue(repository.hasOffered(request.id, sitter).getOrThrow())
    val second = repository.offer(offerOf(request).copy(message = "Again"))
    assertTrue(
        "Expected AlreadyOfferedException, got ${second.exceptionOrNull()}",
        second.exceptionOrNull() is AlreadyOfferedException,
    )
    // The offer holds the sitter's contact: only the owner lists the offers
    assertTrue(repository.getOffers(request.id).isFailure)

    signInAs(ownerEmail)
    assertEquals(listOf(offerOf(request)), repository.getOffers(request.id).getOrThrow())
    repository.accept(request.id, sitter).getOrThrow()

    val accepted = repository.getRequest(request.id).getOrThrow()
    assertEquals(SitStatus.ACCEPTED, accepted?.status)
    assertEquals(sitter, accepted?.sitterId)
    assertFalse(repository.getOpenRequests().getOrThrow().any { it.id == request.id })
  }

  @Test
  fun theOwner_cantOfferOnTheirOwnRequest_norAcceptSomeoneWhoDidntOffer() = runBlocking {
    val request = publishRequest()

    assertTrue(repository.offer(offerOf(request).copy(sitterId = owner)).isFailure)
    assertTrue(repository.accept(request.id, sitter).isFailure)
    assertEquals(SitStatus.OPEN, repository.getRequest(request.id).getOrThrow()?.status)
  }

  @Test
  fun aCancelledRequest_isNoLongerOpen() = runBlocking {
    val request = publishRequest()

    repository.cancel(request.id).getOrThrow()

    assertEquals(SitStatus.CANCELLED, repository.getRequest(request.id).getOrThrow()?.status)
    assertFalse(repository.getOpenRequests().getOrThrow().any { it.id == request.id })
  }

  @Test
  fun requestsByOwner_newestFirst_andMalformedOnesLeftOut() = runBlocking {
    val older = publishRequest(createdAtMillis = 1_000L)
    val newer = publishRequest(createdAtMillis = 2_000L)
    // Written past the rules: its dates are strings, so it can't be read as a request
    seed(
        "sitRequests/broken-$run",
        mapOf(
            "ownerId" to string(owner),
            "status" to string("OPEN"),
            "fromMillis" to string("tomorrow"),
        ),
    )

    assertEquals(listOf(newer, older), repository.getRequestsByOwner(owner).getOrThrow())
  }

  @Test
  fun aSignedOutUser_getsFailures_notCrashes() = runBlocking {
    auth.signOut()

    assertTrue(repository.getOpenRequests().isFailure)
    assertTrue(repository.getRequest("any").isFailure)
  }

  private fun string(value: String) = mapOf("stringValue" to value)

  private fun long(value: Long) = mapOf("integerValue" to value.toString())

  /** Writes [fields] (Firestore REST values) at [path], past the rules. */
  private suspend fun seed(path: String, fields: Map<String, Map<String, Any>>) {
    val collection = path.substringBeforeLast('/')
    val id = path.substringAfterLast('/')
    val response =
        emulatorRequest("POST", "$collection?documentId=$id", JSONObject(mapOf("fields" to fields)))
    assertEquals(HttpURLConnection.HTTP_OK, response)
    writtenPaths += path
  }

  /** Calls the emulator's REST API as its owner, which skips the security rules. */
  private suspend fun emulatorRequest(method: String, path: String, body: JSONObject? = null): Int {
    val url =
        URL(
            "http://${firestore.firestoreSettings.host}/v1/projects/${firestore.app.options.projectId}" +
                "/databases/(default)/documents/$path"
        )
    return withContext(Dispatchers.IO) {
      val connection = url.openConnection() as HttpURLConnection
      try {
        connection.requestMethod = method
        connection.setRequestProperty("Authorization", "Bearer owner")
        if (body != null) {
          connection.doOutput = true
          connection.setRequestProperty("Content-Type", "application/json")
          connection.outputStream.bufferedWriter().use { it.write(body.toString()) }
        }
        connection.responseCode
      } finally {
        connection.disconnect()
      }
    }
  }

  private companion object {
    const val PASSWORD = "sitting-test-password"
    const val DAY = 24 * 60 * 60 * 1000L
  }
}
