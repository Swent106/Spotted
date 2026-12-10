// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The avatar of Home's header: the user's initial on blue when they have no profile photo, and
 * their photo otherwise.
 */
@RunWith(AndroidJUnit4::class)
class HomeAvatarTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun show(state: HomeUiState) {
    composeTestRule.setContent { HomeScreenContent(state = state) }
  }

  private fun initialInAvatar(initial: String) =
      composeTestRule.onNode(
          hasText(initial) and hasAnyAncestor(hasTestTag(HomeScreenTestTags.AVATAR)),
          useUnmergedTree = true,
      )

  @Test
  fun noPhoto_showsTheInitial() {
    show(HomeUiState(userName = "rayen Elafrit", userPhotoUrl = null))

    composeTestRule.onNodeWithTag(HomeScreenTestTags.AVATAR).assertIsDisplayed()
    initialInAvatar("R").assertIsDisplayed()
  }

  @Test
  fun withPhoto_showsNoInitial() {
    show(HomeUiState(userName = "rayen Elafrit", userPhotoUrl = "https://example.com/rayen.jpg"))

    composeTestRule.onNodeWithTag(HomeScreenTestTags.AVATAR).assertIsDisplayed()
    initialInAvatar("R").assertDoesNotExist()
  }
}
