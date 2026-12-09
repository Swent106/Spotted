// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.Pet

import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The cover photo of pets and alerts, and the photo limit shared with the Firestore rules. */
class PetPhotosTest {

  @Test
  fun petPhotoUrl_withSeveralPhotos_isTheFirst() {
    assertEquals("fake://1", pet(listOf("fake://1", "fake://2")).photoUrl)
  }

  @Test
  fun petPhotoUrl_withoutPhotos_isNull() {
    assertNull(pet(emptyList()).photoUrl)
  }

  @Test
  fun alertPetPhotoUrl_withSeveralPhotos_isTheFirst() {
    assertEquals("fake://1", alert(listOf("fake://1", "fake://2")).petPhotoUrl)
  }

  @Test
  fun alertPetPhotoUrl_withoutPhotos_isNull() {
    assertNull(alert(emptyList()).petPhotoUrl)
  }

  // The Firestore rules hold the limit on their own: they must use the same value
  @Test
  fun maxPhotos_matchesFirestoreRules() {
    val rulesFile =
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, "firebase/firestore.rules") }
            .firstOrNull { it.exists() }
    assertNotNull("firebase/firestore.rules not found", rulesFile)

    val rulesLimit =
        Regex("""function maxPetPhotos\(\) \{\s*return ([0-9]+);""")
            .find(rulesFile!!.readText())
            ?.groupValues
            ?.get(1)
    assertNotNull("maxPetPhotos() not found in firestore.rules", rulesLimit)
    assertEquals(Pet.MAX_PHOTOS, rulesLimit!!.toInt())
  }

  private fun pet(photoUrls: List<String>) =
      Pet(
          id = "pet-1",
          ownerId = "owner-1",
          name = "Milo",
          species = Species.DOG,
          photoUrls = photoUrls,
      )

  private fun alert(photoUrls: List<String>) =
      Alert(
          id = "alert-1",
          petId = "pet-1",
          ownerId = "owner-1",
          lastKnownLocation = Location(46.5, 6.6),
          lostAtMillis = 1L,
          petName = "Milo",
          petSpecies = Species.DOG,
          petPhotoUrls = photoUrls,
      )
}
