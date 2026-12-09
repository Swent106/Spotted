// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test

/** UI tests for the [TabBar] when a tab other than Home is selected, as in the Helper profile. */
class TabBarTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun selectedIndex_movesThePillAndTheSelectedState() {
    composeTestRule.setContent {
      TabBar(onClicks = List(4) { {} }, selectedIndex = TabIndex.PROFILE)
    }

    composeTestRule.onNodeWithTag(HomeScreenTestTags.TAB_PROFILE).assertIsSelected()
    composeTestRule
        .onNode(
            hasText("Profile") and hasAnyAncestor(hasTestTag(HomeScreenTestTags.TAB_PROFILE)),
            useUnmergedTree = true,
        )
        .assertIsDisplayed()
    composeTestRule.onNodeWithTag(HomeScreenTestTags.TAB_HOME).assertIsNotSelected()
    composeTestRule.onAllNodesWithText("Home").assertCountEquals(0)
  }
}
