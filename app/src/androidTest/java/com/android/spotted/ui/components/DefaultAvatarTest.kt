// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.ui.alertdetail.AlertDetailContent
import com.android.spotted.ui.alertdetail.AlertDetailTestTags
import com.android.spotted.ui.alertdetail.AlertDetailUiState
import com.android.spotted.ui.petprofile.PetProfileContent
import com.android.spotted.ui.petprofile.PetProfileScreenTestTags
import com.android.spotted.ui.petprofile.PetProfileUiState
import com.android.spotted.ui.profile.HelperProfileContent
import com.android.spotted.ui.profile.HelperProfileUiState
import com.android.spotted.ui.scantag.ScanTagContent
import com.android.spotted.ui.scantag.ScanTagScreenTestTags
import com.android.spotted.ui.scantag.ScanTagStep
import com.android.spotted.ui.scantag.ScanTagUiState
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The default avatars (#546): each illustration on its own, and on the main screens when a user or
 * a pet has no photo.
 */
@RunWith(AndroidJUnit4::class)
class DefaultAvatarTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun illustration(kind: AvatarKind) =
      composeTestRule.onNodeWithTag(
          DefaultAvatarTestTags.illustration(kind),
          useUnmergedTree = true,
      )

  @Test
  fun eachKind_showsItsIllustration() {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = false) {
        Column { AvatarKind.entries.forEach { DefaultAvatar(it, Modifier.size(40.dp)) } }
      }
    }
    AvatarKind.entries.forEach { illustration(it).assertIsDisplayed() }
  }

  @Test
  fun darkMode_showsTheIllustrationToo() {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = true) { DefaultAvatar(AvatarKind.DOG, Modifier.size(56.dp)) }
    }
    illustration(AvatarKind.DOG).assertIsDisplayed()
  }

  @Test
  fun alertWithoutPhoto_showsItsSpeciesIllustration() {
    composeTestRule.setContent {
      AlertDetailContent(state = AlertDetailUiState(alert = alert(Species.DOG, photoUrl = null)))
    }

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_PLACEHOLDER).assertIsDisplayed()
    illustration(AvatarKind.DOG).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO).assertDoesNotExist()
  }

  @Test
  fun alertWithPhoto_showsThePhoto_overTheIllustration() {
    composeTestRule.setContent {
      AlertDetailContent(
          state = AlertDetailUiState(alert = alert(Species.CAT, "https://example.com/luna.jpg"))
      )
    }

    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO).assertIsDisplayed()
    composeTestRule.onNodeWithTag(AlertDetailTestTags.PHOTO_PLACEHOLDER).assertDoesNotExist()
  }

  @Test
  fun petProfileWithoutPhoto_showsItsSpeciesIllustration_namedForTalkBack() {
    val pet = Pet(id = "pet-1", ownerId = "owner-1", name = "Milo", species = Species.OTHER)
    composeTestRule.setContent {
      PetProfileContent(state = PetProfileUiState(pet = pet, isLoading = false))
    }
    val noPhoto =
        InstrumentationRegistry.getInstrumentation()
            .targetContext
            .getString(R.string.pet_profile_no_photo)

    composeTestRule.onNodeWithTag(PetProfileScreenTestTags.IMAGE_PLACEHOLDER).assertIsDisplayed()
    illustration(AvatarKind.OTHER_PET).assertIsDisplayed().assertContentDescriptionEquals(noPhoto)
  }

  @Test
  fun scannedPetWithoutPhotoNorSpecies_showsAPaw_namedForTalkBack() {
    composeTestRule.setContent {
      ScanTagContent(state = ScanTagUiState(step = ScanTagStep.Found, petName = "Luna"))
    }

    composeTestRule
        .onNodeWithTag(ScanTagScreenTestTags.PHOTO_PLACEHOLDER)
        .assertIsDisplayed()
        .assertContentDescriptionEquals("Photo unavailable")
    illustration(AvatarKind.OTHER_PET).assertIsDisplayed()
  }

  @Test
  fun profileWithoutPhoto_showsTheUserSilhouette() {
    composeTestRule.setContent {
      HelperProfileContent(state = HelperProfileUiState(name = "Rayen", photoUrl = null))
    }

    illustration(AvatarKind.USER).assertIsDisplayed()
  }

  private fun alert(species: Species, photoUrl: String?) =
      Alert(
          id = "alert-1",
          petId = "pet-1",
          ownerId = "owner-1",
          lastKnownLocation = Location(46.5197, 6.6323),
          lostAtMillis = 1_700_000_000_000L,
          petName = "Luna",
          petSpecies = species,
          petPhotoUrls = listOfNotNull(photoUrl),
      )
}
