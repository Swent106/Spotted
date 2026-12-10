// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.tag

import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.tag.PetTag
import com.android.spotted.model.tag.TagAlreadyLinkedException
import com.android.spotted.model.user.UserProfile
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.cached
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PetTagRepositoryFirestoreTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var repository: PetTagRepositoryFirestore
  private lateinit var userRepository: UserRepositoryFirestore
  private lateinit var ownerId: String
  private val insertedPetIds = mutableListOf<String>()
  private val insertedTagIds = mutableListOf<String>()
  private var currentTimeMillis = 100L
  private val rejections = FakeWriteRejectionReporter()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      repository =
          PetTagRepositoryFirestore(firestore, auth, rejections = rejections) { currentTimeMillis }
      Tasks.await(auth.signInAnonymously())
      ownerId = currentUserId()
      userRepository = UserRepositoryFirestore(firestore)
      userRepository
          .saveUser(
              UserProfile(
                  uid = ownerId,
                  name = "Jamie",
                  phone = "+41 79 123 45 67",
                  email = "jamie@example.com",
                  username = "jamie",
              )
          )
          .getOrThrow()
    }
  }

  @After
  fun cleanUp() = runTest {
    withContext(Dispatchers.IO) {
      insertedTagIds.forEach { id -> emulatorRequest("DELETE", "petTags/$id") }
      insertedPetIds.forEach { id -> emulatorRequest("DELETE", "pets/$id") }
      userRepository.deleteUser(ownerId)
      auth.signOut()
    }
  }

  @Test
  fun linkMoveReadUnlinkAndUnknownTag() = runTest {
    val petId = addPet()
    val secondPetId = addPet()
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId

    repository.linkTag(tagId, petId, SHOWN, SHOWN).getOrThrow()
    assertEquals(tagId, repository.getTagForPet(petId).getOrThrow()?.tagId)
    currentTimeMillis = 200L

    repository.linkTag(tagId, secondPetId, SHOWN, SHOWN).getOrThrow()
    assertEquals(
        PetTag(
            tagId,
            secondPetId,
            currentUserId(),
            currentTimeMillis,
            showPhone = true,
            showEmail = true,
            contactPhone = "+41 79 123 45 67",
            contactEmail = "jamie@example.com",
        ),
        repository.getTag(tagId).getOrThrow(),
    )
    assertNull(repository.getTagForPet(petId).getOrThrow())
    Tasks.await(firestore.collection("pets").document(secondPetId).delete())
    insertedPetIds.remove(secondPetId)
    repository.unlinkTag(tagId).getOrThrow()
    assertNull(repository.getTag(tagId).getOrThrow())
  }

  @Test
  fun linkTag_failsWhenTagIsOwnedByAnotherUser() = runTest {
    val petId = addPet()
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId
    seedTagBypassingRules(PetTag(tagId, "another-pet", "another-owner", 100L))

    assertTrue(repository.unlinkTag(tagId).exceptionOrNull() is SecurityException)
    val result = repository.linkTag(tagId, petId, SHOWN, SHOWN)

    assertTrue(result.exceptionOrNull() is TagAlreadyLinkedException)
    assertEquals("another-owner", repository.getTag(tagId).getOrThrow()?.ownerId)
  }

  @Test
  fun linkTag_failsWhenPetDoesNotExist() = runTest {
    val result = repository.linkTag("A1B2C3D4", "missing-pet", SHOWN, SHOWN)

    assertTrue(result.isFailure)
    assertNull(repository.getTag("A1B2C3D4").getOrThrow())
  }

  @Test
  fun linkTag_failsWhenSignedOut() = runTest {
    auth.signOut()

    assertTrue(
        repository.linkTag("A1B2C3D4", "pet-1", SHOWN, SHOWN).exceptionOrNull()
            is IllegalStateException
    )
    assertTrue(repository.unlinkTag("A1B2C3D4").exceptionOrNull() is IllegalStateException)
    assertTrue(repository.getTag("A1B2C3D4").exceptionOrNull() is IllegalStateException)
    assertTrue(repository.getTagForPet("pet-1").exceptionOrNull() is IllegalStateException)
  }

  @Test
  fun getNewId_isUniqueAndAcceptedAsATagId() = runTest {
    val first = repository.getNewId()
    val second = repository.getNewId()

    assertTrue(first.matches(Regex("[0-9A-F]{32}")))
    assertTrue(first != second)
    // The security rules accept it: a tag can be linked with it.
    val petId = addPet()
    insertedTagIds += first
    repository.linkTag(first, petId, SHOWN, SHOWN).getOrThrow()
    assertEquals(petId, repository.getTag(first).getOrThrow()?.petId)
  }

  @Test
  fun unlinkTag_succeedsWhenTagDoesNotExist() = runTest {
    repository.unlinkTag("A1B2C3D4").getOrThrow()

    assertNull(repository.getTag("A1B2C3D4").getOrThrow())
  }

  @Test
  fun getTagAndGetTagForPet_failForMalformedStoredTag() = runTest {
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId
    seedMalformedTagBypassingRules(tagId, "pet-1", currentUserId())

    assertTrue(repository.getTag(tagId).isFailure)
    assertTrue(repository.getTagForPet("pet-1").isFailure)
  }

  @Test
  fun setVisibleContacts_hidesPhoneAndStoresNullDespiteSuppliedValue() = runTest {
    val tagId = linkTestTag()

    repository
        .setVisibleContacts(
            tagId,
            showPhone = false,
            showEmail = true,
            phone = "+41 79 123 45 67",
            email = "jamie@example.com",
        )
        .getOrThrow()
    var tag = requireNotNull(repository.getTag(tagId).getOrThrow())
    assertTrue(!tag.showPhone)
    assertNull(tag.contactPhone)
    assertTrue(tag.showEmail)
    assertEquals("jamie@example.com", tag.contactEmail)
    val phoneSnapshot = Tasks.await(firestore.collection("petTags").document(tagId).get())
    assertTrue(phoneSnapshot.contains("contactPhone"))
    assertNull(phoneSnapshot.getString("contactPhone"))
  }

  @Test
  fun setVisibleContacts_hidesEmailAndStoresNullDespiteSuppliedValue() = runTest {
    val tagId = linkTestTag()
    repository
        .setVisibleContacts(
            tagId,
            showPhone = true,
            showEmail = false,
            phone = "+41 79 123 45 67",
            email = "jamie@example.com",
        )
        .getOrThrow()
    val tag = requireNotNull(repository.getTag(tagId).getOrThrow())
    assertTrue(tag.showPhone)
    assertEquals("+41 79 123 45 67", tag.contactPhone)
    assertTrue(!tag.showEmail)
    assertNull(tag.contactEmail)
    val emailSnapshot = Tasks.await(firestore.collection("petTags").document(tagId).get())
    assertTrue(emailSnapshot.contains("contactEmail"))
    assertNull(emailSnapshot.getString("contactEmail"))
  }

  @Test
  fun setVisibleContacts_refusesHidingBothWithoutChangingDocument() = runTest {
    val tagId = linkTestTag()
    val before = requireNotNull(repository.getTag(tagId).getOrThrow())
    val result =
        repository.setVisibleContacts(
            tagId,
            showPhone = false,
            showEmail = false,
            phone = "+41 79 123 45 67",
            email = "jamie@example.com",
        )
    assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    assertEquals(before, repository.getTag(tagId).getOrThrow())
    val snapshot = Tasks.await(firestore.collection("petTags").document(tagId).get())
    assertEquals(before.contactPhone, snapshot.getString("contactPhone"))
    assertEquals(before.contactEmail, snapshot.getString("contactEmail"))
  }

  @Test
  fun setVisibleContacts_offline_returnsAtOnceAndReachesTheServerAfterReconnecting() = runTest {
    val tagId = linkTestTag()
    val tag = firestore.collection("petTags").document(tagId)
    // Read first, as a screen showing the contacts does: a transaction's write isn't cached
    repository.getTag(tagId).getOrThrow()

    firestore.whileOffline {
      val result = returnsWithoutWaitingForServer {
        repository.setVisibleContacts(tagId, false, true, "+41 79 123 45 67", "a@b.ch")
      }
      assertTrue(result.isSuccess)
      // Shown at once from the phone's cache
      assertEquals(false, cached(tag).getBoolean("showPhone"))
    }

    rejections.assertReported(emptyList(), firestore)
    val stored = onServer(tag)
    assertEquals(false, stored.getBoolean("showPhone"))
    assertNull(stored.getString("contactPhone"))
    assertEquals("a@b.ch", stored.getString("contactEmail"))
  }

  @Test
  fun setVisibleContacts_onSomeoneElsesTag_isRefusedByTheRulesAndReported() = runTest {
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId
    seedTagBypassingRules(PetTag(tagId, "another-pet", "another-owner", 100L))

    // Not waiting for the server, it can't see the refusal: the rules decide and it is reported
    assertTrue(repository.setVisibleContacts(tagId, false, true, null, "a@b.ch").isSuccess)

    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    val stored = onServer(firestore.collection("petTags").document(tagId))
    assertEquals("another-owner", stored.getString("ownerId"))
    assertEquals(true, stored.getBoolean("showPhone"))
  }

  @Test
  fun linkTag_withThePhoneHidden_storesNullForItInTheSameWrite() = runTest {
    val petId = addPet()
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId

    repository.linkTag(tagId, petId, showPhone = false, showEmail = true).getOrThrow()

    assertEquals(
        PetTag(
            tagId,
            petId,
            currentUserId(),
            currentTimeMillis,
            showPhone = false,
            showEmail = true,
            contactPhone = null,
            contactEmail = "jamie@example.com",
        ),
        repository.getTag(tagId).getOrThrow(),
    )
    // Stored as null, not left out: the rules require every field
    val snapshot = Tasks.await(firestore.collection("petTags").document(tagId).get())
    assertTrue(snapshot.contains("contactPhone"))
  }

  @Test
  fun linkTag_withTheEmailHidden_storesNullForIt() = runTest {
    val petId = addPet()
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId

    repository.linkTag(tagId, petId, showPhone = true, showEmail = false).getOrThrow()

    val tag = requireNotNull(repository.getTag(tagId).getOrThrow())
    assertEquals(listOf(true, false), listOf(tag.showPhone, tag.showEmail))
    assertEquals("+41 79 123 45 67", tag.contactPhone)
    assertNull(tag.contactEmail)
  }

  @Test
  fun linkTag_relinkingMyTagReplacesItsContacts() = runTest {
    val tagId = linkTestTag()

    repository
        .linkTag(tagId, repository.getTag(tagId).getOrThrow()!!.petId, false, true)
        .getOrThrow()

    val tag = requireNotNull(repository.getTag(tagId).getOrThrow())
    assertEquals(false, tag.showPhone)
    assertNull(tag.contactPhone)
  }

  @Test
  fun linkTag_refusesHidingBothAndCreatesNothing() = runTest {
    val petId = addPet()

    val result = repository.linkTag("A1B2C3D4", petId, showPhone = false, showEmail = false)

    assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    assertNull(repository.getTag("A1B2C3D4").getOrThrow())
  }

  @Test
  fun linkTag_withoutAServer_failsQuicklyAndLinksNothing() = runTest {
    val petId = addPet()
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId
    // disableNetwork() can't be used: a transaction still reaches the server through it (it
    // succeeded in 18 ms). A server that refuses every connection is what an offline phone sees.
    val unreachable = unreachableFirestore()
    val offlineRepository =
        PetTagRepositoryFirestore(unreachable, auth, userRepository) { currentTimeMillis }
    try {
      val startedAt = System.nanoTime()
      // Tasks.await can't be interrupted: run it apart, so a hang fails here instead of freezing
      val link =
          CoroutineScope(Dispatchers.IO).async {
            offlineRepository.linkTag(tagId, petId, SHOWN, SHOWN)
          }
      val result =
          withContext(Dispatchers.Default) { withTimeoutOrNull(OFFLINE_LIMIT_MS) { link.await() } }
      val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
      Log.i("PetTagRepositoryFirestoreTest", "Offline linkTag returned after $elapsedMs ms")

      assertNotNull("linkTag still waiting offline after $OFFLINE_LIMIT_MS ms (#630)", result)
      assertTrue("linkTag succeeded without a server", result!!.isFailure)
    } finally {
      Tasks.await(unreachable.terminate())
    }
    // Nothing reached the real server
    assertNull(repository.getTag(tagId).getOrThrow())
  }

  /** A Firestore whose server refuses every connection: a closed port on the phone itself. */
  private fun unreachableFirestore(): FirebaseFirestore {
    val app =
        FirebaseApp.getApps(ApplicationProvider.getApplicationContext()).firstOrNull {
          it.name == UNREACHABLE_APP
        }
            ?: FirebaseApp.initializeApp(
                ApplicationProvider.getApplicationContext(),
                FirebaseApp.getInstance().options,
                UNREACHABLE_APP,
            )
    return FirebaseFirestore.getInstance(app).apply { useEmulator("127.0.0.1", CLOSED_PORT) }
  }

  private suspend fun linkTestTag(): String {
    val petId = addPet()
    val tagId = "A1B2C3D4"
    insertedTagIds += tagId
    repository.linkTag(tagId, petId, SHOWN, SHOWN).getOrThrow()
    return tagId
  }

  private suspend fun addPet(): String {
    val id = "pet-${insertedPetIds.size + 1}"
    insertedPetIds += id
    // The pet rules require a name (#533)
    Tasks.await(
        firestore
            .collection("pets")
            .document(id)
            .set(mapOf("ownerId" to currentUserId(), "name" to "Rex"))
    )
    return id
  }

  private fun currentUserId(): String =
      requireNotNull(auth.currentUser) { "Test user was not authenticated" }.uid

  private suspend fun seedTagBypassingRules(tag: PetTag) {
    val fields =
        mapOf(
            "tagId" to mapOf("stringValue" to tag.tagId),
            "petId" to mapOf("stringValue" to tag.petId),
            "ownerId" to mapOf("stringValue" to tag.ownerId),
            "linkedAtMillis" to mapOf("integerValue" to tag.linkedAtMillis.toString()),
            "showPhone" to mapOf("booleanValue" to tag.showPhone),
            "showEmail" to mapOf("booleanValue" to tag.showEmail),
            "contactPhone" to contactField(tag.contactPhone),
            "contactEmail" to contactField(tag.contactEmail),
        )
    val response =
        emulatorRequest(
            "POST",
            "petTags?documentId=${tag.tagId}",
            JSONObject(mapOf("fields" to fields)),
        )
    assertEquals(HttpURLConnection.HTTP_OK, response)
  }

  private fun contactField(value: String?): Map<String, Any?> =
      if (value == null) mapOf("nullValue" to null) else mapOf("stringValue" to value)

  private suspend fun seedMalformedTagBypassingRules(
      tagId: String,
      petId: String,
      ownerId: String,
  ) {
    val fields =
        mapOf(
            "tagId" to mapOf("stringValue" to tagId),
            "petId" to mapOf("stringValue" to petId),
            "ownerId" to mapOf("stringValue" to ownerId),
        )
    val response =
        emulatorRequest(
            "POST",
            "petTags?documentId=$tagId",
            JSONObject(mapOf("fields" to fields)),
        )
    assertEquals(HttpURLConnection.HTTP_OK, response)
  }

  private companion object {
    /** A shown contact, for tests about the link rather than the contacts. */
    const val SHOWN = true

    /**
     * Proves linkTag fails instead of hanging (#630). Measured 5.9–9.5 s on an emulator and 8.2 s
     * with airplane mode on a phone: 20 s leaves room for slower CI emulators.
     */
    const val OFFLINE_LIMIT_MS = 20_000L

    const val UNREACHABLE_APP = "unreachable-firestore"

    /** Port 1 (tcpmux) is never served on Android: connecting to it is refused at once. */
    const val CLOSED_PORT = 1
  }

  private suspend fun emulatorRequest(
      method: String,
      path: String,
      body: JSONObject? = null,
  ): Int {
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
}
