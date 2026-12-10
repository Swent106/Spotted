// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.User
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * #626: a pet added offline with photos keeps them once the network is back.
 *
 * Photos are Firestore documents written with `startWrite`, like the pet, so Firestore keeps all of
 * them on the phone and sends them in order when it is back online: no queue of our own is needed.
 * This drives the real [AddPetsViewModel] with the real Firestore repositories, on the emulator.
 */
@RunWith(AndroidJUnit4::class)
class AddPetsOfflineTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var viewModel: AddPetsViewModel
  private lateinit var ownerId: String
  private val rejections = FakeWriteRejectionReporter()
  private val localFiles = mutableListOf<File>()
  private val savedDocuments = mutableListOf<String>()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      ownerId = Tasks.await(auth.signInAnonymously()).user!!.uid
    }
    val photos = PhotoRepositoryFirestore(context, firestore, rejections)
    viewModel =
        AddPetsViewModel(
            user = User(uid = ownerId, email = "owner@example.com"),
            petRepository = PetRepositoryFirestore(firestore, photos, rejections),
            photoRepository = photos,
        )
  }

  @After
  fun cleanUp() = runTest {
    withContext(Dispatchers.IO) {
      savedDocuments.forEach { path ->
        runCatching { Tasks.await(firestore.document(path).delete()) }
      }
      localFiles.forEach { it.delete() }
      auth.signOut()
    }
  }

  @Test
  fun petWithTwoPhotos_addedOffline_reachesTheServerWithBothPhotosInOrder() = runTest {
    // Two photos of different widths, so each document can be matched to its photo
    val first = jpeg(width = 40, height = 30)
    val second = jpeg(width = 60, height = 30)

    val pet = firestore.whileOffline {
      viewModel.onNameChanged("Rex")
      viewModel.onSpeciesChanged(Species.DOG)
      viewModel.onPhotoAdded(first)
      viewModel.onPhotoAdded(second)
      viewModel.savePet()
      // Fails if saving waits for the server, which never answers offline
      returnsWithoutWaitingForServer {
        viewModel.uiState.first { it.addedPets.isNotEmpty() && !it.isSaving }
      }
    }
    val state = viewModel.uiState.value
    assertNull("No photo error expected offline", state.errorMessage)
    val added = state.addedPets.single()
    assertEquals(2, added.photoUrls.size)
    val photoIds = added.photoUrls.map { it.substringAfterLast('/') }
    savedDocuments += "pets/${added.id}"
    savedDocuments += photoIds.map { "photos/$it" }

    // Back online: Firestore sends what it kept, and the server accepts all of it
    rejections.assertReported(emptyList(), firestore)

    val petOnServer = onServer(firestore.document("pets/${added.id}"))
    assertTrue("The pet is on the server", petOnServer.exists())
    assertEquals(added.photoUrls, petOnServer.get("photoUrls"))
    val widths = photoIds.map { id -> widthOf(onServer(firestore.document("photos/$id"))) }
    assertEquals("Both photos are on the server, in the order picked", listOf(40, 60), widths)
  }

  private fun widthOf(photo: DocumentSnapshot): Int {
    assertTrue("Photo ${photo.id} is on the server", photo.exists())
    val bytes = Base64.decode(photo.getString("data"), Base64.NO_WRAP)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    return bounds.outWidth
  }

  /** A JPEG file of [width] × [height] pixels in the app's cache, as the photo picker gives. */
  private fun jpeg(width: Int, height: Int): String {
    val file = File.createTempFile("pet", ".jpg", context.cacheDir).also { localFiles += it }
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(Color.rgb(200, 140, 90))
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    return Uri.fromFile(file).toString()
  }
}
