// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.Pet

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sync.Synced
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks [PetRepositoryFirestore.observePetsByOwner] on the emulator: a pet changed offline is
 * "waiting to sync" at once, and stops being so when the change reaches the server (#623).
 */
@RunWith(AndroidJUnit4::class)
class PetRepositoryFirestoreSyncTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var repository: PetRepositoryFirestore
  private val rejections = FakeWriteRejectionReporter()
  private val insertedPetIds = mutableListOf<String>()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      val photos =
          PhotoRepositoryFirestore(ApplicationProvider.getApplicationContext<Context>(), firestore)
      repository = PetRepositoryFirestore(firestore, photos, rejections)
      Tasks.await(auth.signInAnonymously())
    }
  }

  @After
  fun cleanUp() = runTest {
    withContext(Dispatchers.IO) {
      // The network is back on whatever the test did, so the deletes reach the server
      Tasks.await(firestore.enableNetwork())
      insertedPetIds.forEach { Tasks.await(firestore.collection("pets").document(it).delete()) }
      auth.signOut()
    }
  }

  @Test
  fun aPetOnTheServer_isNotWaitingToSync() = runTest {
    val pet = addOnServer("Milo")

    val pets = repository.observePetsByOwner(pet.ownerId).firstMatching { it.isNotEmpty() }

    assertEquals(listOf(Synced(pet, syncPending = false)), pets)
  }

  @Test
  fun aPetEditedOffline_isWaitingAtOnce_andNoLongerOnceTheServerHasIt() = runTest {
    val pet = addOnServer("Milo")
    val renamed = pet.copy(name = "Milo offline")
    val updates = repository.observePetsByOwner(pet.ownerId)

    withContext(Dispatchers.IO) { Tasks.await(firestore.disableNetwork()) }
    repository.updatePet(pet, renamed).getOrThrow()

    // Read from the cache with the change in it: within a second, with no server
    assertEquals(
        listOf(Synced(renamed, syncPending = true)),
        updates.firstMatching(timeoutMillis = 1_000) { it.singleOrNull()?.syncPending == true },
    )

    withContext(Dispatchers.IO) { Tasks.await(firestore.enableNetwork()) }

    assertEquals(
        listOf(Synced(renamed, syncPending = false)),
        updates.firstMatching { it.singleOrNull()?.value == renamed && !it.single().syncPending },
    )
    rejections.assertReported(emptyList(), firestore)
  }

  @Test
  fun aPetAddedOffline_isListedAndWaiting_beforeTheServerHasIt() = runTest {
    val pet = pet(repository.getNewId(), "Offline")
    insertedPetIds += pet.id

    withContext(Dispatchers.IO) { Tasks.await(firestore.disableNetwork()) }
    repository.addPet(pet).getOrThrow()

    assertEquals(
        listOf(Synced(pet, syncPending = true)),
        repository.observePetsByOwner(pet.ownerId).firstMatching(timeoutMillis = 1_000) {
          it.isNotEmpty()
        },
    )
  }

  /** Adds a pet named [name] for the signed-in user and waits until the server has it. */
  private suspend fun addOnServer(name: String): Pet {
    val pet = pet(repository.getNewId(), name)
    insertedPetIds += pet.id
    repository.addPet(pet).getOrThrow()
    firestore.awaitServerAnswers()
    return pet
  }

  private fun pet(id: String, name: String) =
      Pet(id = id, ownerId = auth.currentUser!!.uid, name = name, species = Species.DOG)

  /**
   * The first list of this flow that [matches], in real time (the emulator doesn't follow the
   * test's virtual clock). A failure emitted by the flow fails the test.
   */
  private suspend fun Flow<Result<List<Synced<Pet>>>>.firstMatching(
      timeoutMillis: Long = 10_000,
      matches: (List<Synced<Pet>>) -> Boolean,
  ): List<Synced<Pet>> =
      withContext(Dispatchers.Default) {
        val found = async { first { result -> matches(result.getOrThrow()) }.getOrThrow() }
        withTimeout(timeoutMillis) { found.await() }
      }
}
