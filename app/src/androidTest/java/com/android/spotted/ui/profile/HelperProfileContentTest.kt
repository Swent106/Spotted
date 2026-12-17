// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.profile

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.R
import com.android.spotted.model.trust.TrustScore
import com.android.spotted.ui.home.HomeScreenTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HelperProfileContentTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val clicks = mutableMapOf<String, Int>()

  private fun click(name: String): () -> Unit = { clicks[name] = (clicks[name] ?: 0) + 1 }

  private fun setContent(state: HelperProfileUiState) {
    composeTestRule.setContent {
      HelperProfileContent(
          state = state,
          navigation =
              HelperProfileNavigation(
                  onHomeClick = click("home"),
                  onMapClick = click("map"),
                  onCameraClick = click("camera"),
                  onEditProfileClick = click("edit"),
                  onMySightingsClick = click("sightings"),
                  onBlockedUsersClick = click("blocked"),
              ),
      )
    }
  }

  @Test
  fun showsTheNameUsernameAreaAndCount() {
    setContent(
        HelperProfileUiState(
            name = "Rayen",
            username = "rayen",
            homeArea = "Lausanne",
            petsBroughtHome = 4,
        )
    )

    composeTestRule.onNodeWithTag(HelperProfileTestTags.NAME).assertTextEquals("Rayen")
    composeTestRule.onNodeWithTag(HelperProfileTestTags.USERNAME).assertTextEquals("@rayen")
    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.AREA)
        .assertTextEquals("Helping out in Lausanne")
    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.PETS_BROUGHT_HOME)
        .assertTextEquals("4 pets brought home")
  }

  @Test
  fun trustLevel_eachLevel_showsItsLabel() {
    val labels =
        mapOf(
            TrustScore(score = 0.9, judged = 2) to "★ New",
            TrustScore(score = 0.2, judged = 5) to "★ Low",
            TrustScore(score = 0.5, judged = 5) to "★ Trusted",
            TrustScore(score = 0.9, judged = 10) to "★ Very trusted",
        )
    var trust by mutableStateOf(labels.keys.first())
    composeTestRule.setContent {
      HelperProfileContent(state = HelperProfileUiState(name = "Rayen", trust = trust))
    }

    for ((score, label) in labels) {
      trust = score
      composeTestRule.onNodeWithTag(HelperProfileTestTags.TRUST_LEVEL).assertTextEquals(label)
    }
  }

  @Test
  fun trustLevel_showsHowManyJudgedSightingsItIsBasedOn() {
    var trust by mutableStateOf(TrustScore(score = 0.5, judged = 9))
    composeTestRule.setContent {
      HelperProfileContent(state = HelperProfileUiState(name = "Rayen", trust = trust))
    }

    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.TRUST_JUDGED)
        .assertTextEquals("Based on 9 judged sightings")
    trust = TrustScore(score = 0.37, judged = 1)
    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.TRUST_JUDGED)
        .assertTextEquals("Based on 1 judged sighting")
  }

  @Test
  fun thanksCount_isShownInTheTrustCard() {
    var thanksCount by mutableStateOf(4)
    composeTestRule.setContent {
      HelperProfileContent(
          state =
              HelperProfileUiState(
                  name = "Rayen",
                  trust = TrustScore(score = 0.5, judged = 9),
                  thanksCount = thanksCount,
              )
      )
    }

    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.THANKS_COUNT)
        .assertTextEquals("♥ Thanked 4 times by owners")
    thanksCount = 1
    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.THANKS_COUNT)
        .assertTextEquals("♥ Thanked once by owners")
  }

  @Test
  fun thanksCount_zeroOrNotLoaded_isNotShown() {
    var thanksCount by mutableStateOf<Int?>(0)
    composeTestRule.setContent {
      HelperProfileContent(
          state =
              HelperProfileUiState(
                  name = "Rayen",
                  trust = TrustScore(score = 0.5, judged = 9),
                  thanksCount = thanksCount,
              )
      )
    }

    composeTestRule.onNodeWithTag(HelperProfileTestTags.THANKS_COUNT).assertDoesNotExist()
    thanksCount = null
    composeTestRule.onNodeWithTag(HelperProfileTestTags.THANKS_COUNT).assertDoesNotExist()
    composeTestRule.onNodeWithTag(HelperProfileTestTags.TRUST_LEVEL).assertIsDisplayed()
  }

  @Test
  fun trustLevel_notLoaded_showsNoTrustCard() {
    setContent(HelperProfileUiState(name = "Rayen", petsBroughtHome = 4))

    composeTestRule.onNodeWithTag(HelperProfileTestTags.TRUST_LEVEL).assertDoesNotExist()
    composeTestRule.onNodeWithTag(HelperProfileTestTags.TRUST_JUDGED).assertDoesNotExist()
    composeTestRule.onNodeWithTag(HelperProfileTestTags.PETS_BROUGHT_HOME).assertIsDisplayed()
  }

  @Test
  fun profilePhoto_isShownOverTheInitial_onlyWhenThereIsOne() {
    setContent(HelperProfileUiState(name = "Rayen", photoUrl = "firestore://photos/profile_user-1"))

    composeTestRule
        .onNodeWithContentDescription("Profile photo", useUnmergedTree = true)
        .assertExists()
  }

  @Test
  fun noProfilePhotoOrUsername_showsOnlyTheInitialAndTheName() {
    setContent(HelperProfileUiState(name = "Rayen"))

    composeTestRule
        .onNodeWithContentDescription("Profile photo", useUnmergedTree = true)
        .assertDoesNotExist()
    composeTestRule.onNodeWithTag(HelperProfileTestTags.USERNAME).assertDoesNotExist()
  }

  @Test
  fun buttonsCallTheirCallbacks() {
    setContent(HelperProfileUiState(name = "Rayen"))

    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.MY_SIGHTINGS)
        .performScrollTo()
        .performClick()
    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.EDIT_PROFILE)
        .performScrollTo()
        .performClick()
    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.BLOCKED_USERS)
        .performScrollTo()
        .performClick()
    composeTestRule.onNodeWithTag(HomeScreenTestTags.TAB_HOME).performClick()
    composeTestRule.onNodeWithTag(HomeScreenTestTags.TAB_MAP).performClick()
    composeTestRule.onNodeWithTag(HomeScreenTestTags.TAB_CAMERA).performClick()

    assertEquals(
        mapOf(
            "sightings" to 1,
            "edit" to 1,
            "blocked" to 1,
            "home" to 1,
            "map" to 1,
            "camera" to 1,
        ),
        clicks,
    )
  }

  @Test
  fun mySightingsCard_showsTheCount() {
    setContent(HelperProfileUiState(name = "Rayen", sightingsCount = 5))

    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.MY_SIGHTINGS)
        .assertTextEquals("5", context.getString(R.string.my_sightings_title))
  }

  @Test
  fun mySightingsCard_withoutACount_showsNoNumber() {
    setContent(HelperProfileUiState(name = "Rayen", sightingsCount = null))

    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.MY_SIGHTINGS)
        .assertTextEquals(context.getString(R.string.my_sightings_title))
  }

  @Test
  fun blockedUsersCard_showsTheCount_orNoNumberWithoutOne() {
    setContent(HelperProfileUiState(name = "Rayen", blockedCount = 2))

    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.BLOCKED_USERS)
        .assertTextEquals("2", context.getString(R.string.blocked_users_title))
  }

  @Test
  fun blockedUsersCard_withoutACount_showsNoNumber() {
    setContent(HelperProfileUiState(name = "Rayen", blockedCount = null))

    composeTestRule
        .onNodeWithTag(HelperProfileTestTags.BLOCKED_USERS)
        .assertTextEquals(context.getString(R.string.blocked_users_title))
  }

  @Test
  fun errorMessage_isShown() {
    setContent(HelperProfileUiState(errorMessage = HelperProfileViewModel.LOAD_FAILED))

    composeTestRule.onNodeWithTag(HelperProfileTestTags.ERROR).assertIsDisplayed()
  }

  @Test
  fun profileScreen_offersNoSignOutOrDeleteAccount() {
    setContent(HelperProfileUiState(name = "Rayen"))

    // Both live in Settings only (#504, #506)
    for (action in listOf("Sign out", "Delete account")) {
      composeTestRule.onNodeWithText(action).assertDoesNotExist()
      composeTestRule
          .onNodeWithContentDescription(action, useUnmergedTree = true)
          .assertDoesNotExist()
    }
  }
}
