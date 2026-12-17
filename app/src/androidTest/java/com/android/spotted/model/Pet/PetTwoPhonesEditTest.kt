// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.Pet

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.deleteAccountOnBothPhones
import com.android.spotted.utils.onServer
import com.android.spotted.utils.phoneB
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.setNetwork
import com.android.spotted.utils.signInOnBothPhones
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The conflict rule of #621 for pets, "field by field, last save wins": the owner edits the same
 * pet on two phones while both are offline. Phone B ([phoneB]) is signed in as the same owner.
 */
@RunWith(AndroidJUnit4::class)
class PetTwoPhonesEditTest {
  private lateinit var authA: FirebaseAuth
  private lateinit var firestoreA: FirebaseFirestore
  private lateinit var authB: FirebaseAuth
  private lateinit var firestoreB: FirebaseFirestore
  private val rejectionsA = FakeWriteRejectionReporter()
  private val rejectionsB = FakeWriteRejectionReporter()
  private lateinit var repositoryA: PetRepositoryFirestore
  private lateinit var repositoryB: PetRepositoryFirestore
  private lateinit var pet: Pet

  @Before
  fun setUp() = runTest {
    authA = FirebaseAuth.getInstance()
    firestoreA = FirebaseFirestore.getInstance()
    authB = FirebaseAuth.getInstance(phoneB)
    firestoreB = FirebaseFirestore.getInstance(phoneB)
    repositoryA = PetRepositoryFirestore(firestoreA, FakePhotoRepository(), rejectionsA)
    repositoryB = PetRepositoryFirestore(firestoreB, FakePhotoRepository(), rejectionsB)

    val ownerId = signInOnBothPhones(authA, authB)
    pet =
        Pet(
            id = repositoryA.getNewId(),
            ownerId = ownerId,
            name = "Milo",
            species = Species.DOG,
            breed = "Beagle",
        )
    repositoryA.addPet(pet).getOrThrow()
    firestoreA.awaitServerAnswers()
    // Both phones have loaded the pet, as the edit screen does
    assertEquals(pet, repositoryB.getPet(pet.id).getOrThrow())
  }

  @After
  fun tearDown() = runTest {
    withContext(Dispatchers.IO) {
      // setUp may have failed before the pet was saved
      if (::pet.isInitialized) {
        Tasks.await(firestoreA.collection("pets").document(pet.id).delete())
      }
    }
    deleteAccountOnBothPhones(authA, authB)
  }

  @Test
  fun nameEditedOnA_breedEditedOnB_bothOffline_bothAreKeptAfterReconnecting() = runTest {
    setNetwork(enabled = false, firestoreA, firestoreB)
    try {
      assertTrue(
          returnsWithoutWaitingForServer { repositoryA.updatePet(pet, pet.copy(name = "Rex")) }
              .isSuccess
      )
      assertTrue(
          returnsWithoutWaitingForServer {
            repositoryB.updatePet(pet, pet.copy(breed = "Labrador"))
          }
              .isSuccess
      )
    } finally {
      setNetwork(enabled = true, firestoreA, firestoreB)
    }

    // A reaches the server first, then B: sending every field, B would put the name back to Milo
    firestoreA.awaitServerAnswers()
    firestoreB.awaitServerAnswers()

    val stored = onServer(firestoreA.collection("pets").document(pet.id))
    assertEquals("Rex", stored.getString("name"))
    assertEquals("Labrador", stored.getString("breed"))
    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(emptyList(), firestoreB)
  }

  @Test
  fun theSameFieldEditedOnBothPhones_theLastToReachTheServerWins() = runTest {
    setNetwork(enabled = false, firestoreA, firestoreB)
    try {
      repositoryA.updatePet(pet, pet.copy(name = "Rex")).getOrThrow()
      repositoryB.updatePet(pet, pet.copy(name = "Max")).getOrThrow()
    } finally {
      // A first, B last
      withContext(Dispatchers.IO) { Tasks.await(firestoreA.enableNetwork()) }
      firestoreA.awaitServerAnswers()
      withContext(Dispatchers.IO) { Tasks.await(firestoreB.enableNetwork()) }
    }
    firestoreB.awaitServerAnswers()

    val stored = onServer(firestoreA.collection("pets").document(pet.id))
    assertEquals("Max", stored.getString("name"))
    assertEquals("Beagle", stored.getString("breed"))
  }
}
