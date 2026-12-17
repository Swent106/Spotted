// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.User
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.utils.FirebaseEmulators
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.decodePhoto
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.testJpeg
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * #626: a pet added offline with photos keeps them once the network is back, even after the app is
 * restarted.
 *
 * Photos are Firestore documents written with `startWrite`, like the pet, so Firestore keeps all of
 * them on the phone, on disk, and sends them once back online: no queue of our own is needed. These
 * tests drive the real [AddPetsViewModel] with the real Firestore repositories, on the emulator.
 */
@RunWith(AndroidJUnit4::class)
class AddPetsOfflineTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val localFiles = mutableListOf<File>()
  private val viewModels = mutableListOf<AddPetsViewModel>()
  /** Each phone the test signed in on, with its current Firestore, to clean up after the test. */
  private val phones = mutableListOf<Pair<FirebaseAuth, () -> FirebaseFirestore>>()

  @After
  fun cleanUp() = runTest {
    viewModels.forEach { it.viewModelScope.cancel() }
    withContext(Dispatchers.IO) {
      phones.forEach { (auth, firestore) ->
        auth.currentUser?.uid?.let { deletePetsOf(it, firestore()) }
        auth.signOut()
      }
      localFiles.forEach { it.delete() }
    }
  }

  @Test
  fun petWithTwoPhotos_addedOffline_reachesTheServerWithBothPhotosInOrder() = runTest {
    val auth = FirebaseAuth.getInstance()
    val firestore = FirebaseFirestore.getInstance()
    phones += auth to { firestore }
    val rejections = FakeWriteRejectionReporter()
    val viewModel = addPetsViewModel(signIn(auth), firestore, rejections)

    val added = firestore.whileOffline { addPetWithPhotos(viewModel) }

    // Back online: Firestore sends what it kept, and the server accepts all of it
    rejections.assertReported(emptyList(), firestore)
    assertPetAndPhotosOnServer(added, firestore)
  }

  @Test
  fun petWithTwoPhotos_addedOffline_reachesTheServerAfterTheAppRestarts() = runTest {
    val auth = FirebaseAuth.getInstance(restartingPhone)
    var firestore = FirebaseFirestore.getInstance(restartingPhone)
    phones += auth to { firestore }
    val viewModel = addPetsViewModel(signIn(auth), firestore, FakeWriteRejectionReporter())

    withContext(Dispatchers.IO) { Tasks.await(firestore.disableNetwork()) }
    val added = addPetWithPhotos(viewModel)
    // As if the app were killed while offline: everything in memory is gone, only the writes
    // Firestore kept on disk remain. (Its pending writes fail here, so refusals aren't checked.)
    viewModel.viewModelScope.cancel()
    withContext(Dispatchers.IO) { Tasks.await(firestore.terminate()) }

    // The app starts again, online: the new instance reads the kept writes and sends them
    firestore =
        FirebaseFirestore.getInstance(restartingPhone).also { FirebaseEmulators.configure(it) }
    firestore.awaitServerAnswers()
    assertPetAndPhotosOnServer(added, firestore)
  }

  private suspend fun signIn(auth: FirebaseAuth): String =
      withContext(Dispatchers.IO) { Tasks.await(auth.signInAnonymously()).user!!.uid }

  private fun addPetsViewModel(
      ownerId: String,
      firestore: FirebaseFirestore,
      rejections: FakeWriteRejectionReporter,
  ): AddPetsViewModel {
    val photos = PhotoRepositoryFirestore(context, firestore, rejections)
    return AddPetsViewModel(
            user = User(uid = ownerId, email = "owner@example.com"),
            petRepository = PetRepositoryFirestore(firestore, photos, rejections),
            photoRepository = photos,
        )
        .also { viewModels += it }
  }

  /** Adds a pet with one photo of each of [PICKED_WIDTHS], offline, and returns it as saved. */
  private suspend fun addPetWithPhotos(viewModel: AddPetsViewModel): Pet {
    viewModel.onNameChanged("Rex")
    viewModel.onSpeciesChanged(Species.DOG)
    PICKED_WIDTHS.forEach { width ->
      viewModel.onPhotoAdded(testJpeg(context, width, height = 300, files = localFiles))
    }
    viewModel.savePet()
    // Fails if saving waits for the server, which never answers offline
    val state = returnsWithoutWaitingForServer {
      viewModel.uiState.first { it.addedPets.isNotEmpty() && !it.isSaving }
    }
    assertNull("No photo error expected offline", state.errorMessage)
    val added = state.addedPets.single()
    assertEquals(PICKED_WIDTHS.size, added.photoUrls.size)
    return added
  }

  /** The pet is on the server with its photos, each holding the image picked, in that order. */
  private suspend fun assertPetAndPhotosOnServer(pet: Pet, firestore: FirebaseFirestore) {
    val petOnServer = onServer(firestore.collection(PETS).document(pet.id))
    assertTrue("The pet is on the server", petOnServer.exists())
    assertEquals(pet.photoUrls, petOnServer.get("photoUrls"))
    val widths =
        pet.photoUrls.map { url ->
          val photo = onServer(photoDocument(firestore, url))
          assertTrue("Photo ${photo.id} is on the server", photo.exists())
          decodePhoto(photo.getString("data")).width
        }
    assertEquals("Both photos are on the server, in the order picked", PICKED_WIDTHS, widths)
  }

  /**
   * Deletes [ownerId]'s pets and their photos from the server. Found by owner, so it also cleans up
   * after a test that failed before it knew the pet's id. The rules don't let photos be listed, so
   * they are found through the pets.
   */
  private fun deletePetsOf(ownerId: String, firestore: FirebaseFirestore) {
    runCatching { Tasks.await(firestore.waitForPendingWrites()) }
    val pets = runCatching {
      Tasks.await(firestore.collection(PETS).whereEqualTo("ownerId", ownerId).get())
    }
        .getOrNull()
        ?.documents
        .orEmpty()
    pets.forEach { pet ->
      @Suppress("UNCHECKED_CAST")
      (pet.get("photoUrls") as? List<String>).orEmpty().forEach { url ->
        runCatching { Tasks.await(photoDocument(firestore, url).delete()) }
      }
      runCatching { Tasks.await(pet.reference.delete()) }
    }
  }

  private fun photoDocument(firestore: FirebaseFirestore, url: String) =
      firestore
          .collection(PhotoRepositoryFirestore.PHOTOS_COLLECTION)
          .document(url.removePrefix(PhotoRepositoryFirestore.photoUrl("")))

  private companion object {
    /** `PetRepositoryFirestore.PETS_COLLECTION`, which is private. */
    const val PETS = "pets"

    /** Different widths, so each photo document can be matched to the photo picked. */
    val PICKED_WIDTHS = listOf(400, 600)

    /**
     * A second app, whose Firestore the restart test terminates, so the other tests keep using the
     * default one. Made once for the class: Firebase Auth keeps using a deleted app.
     */
    val restartingPhone: FirebaseApp by lazy {
      FirebaseApp.initializeApp(
              ApplicationProvider.getApplicationContext<Context>(),
              FirebaseApp.getInstance().options,
              "restartingPhone",
          )
          .also { FirebaseEmulators.configure(it) }
    }
  }
}
