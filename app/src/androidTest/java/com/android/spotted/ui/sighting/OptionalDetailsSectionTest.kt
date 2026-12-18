// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.sighting

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OptionalDetailsSectionTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun foldedByDefault_aTapOpensIt_andASecondTapFoldsIt() {
    setSection()

    content().assertDoesNotExist()
    toggle().assert(hasState("Collapsed"))

    toggle().performClick()
    content().assertIsDisplayed()
    composeTestRule.onNodeWithText(DETAILS).assertIsDisplayed()
    toggle().assert(hasState("Expanded"))

    toggle().performClick()
    content().assertDoesNotExist()
    toggle().assert(hasState("Collapsed"))
  }

  @Test
  fun aDragDown_opensIt_butADragUpDoesNot() {
    setSection()

    toggle().performTouchInput { swipeUp() }
    content().assertDoesNotExist()

    toggle().performTouchInput { swipeDown() }
    content().assertIsDisplayed()
  }

  @Test
  fun inAScrollingForm_aDragOnTheRowScrollsTheForm_andADragDownStillOpensIt() {
    val scroll = ScrollState(0)
    composeTestRule.setContent {
      var expanded by remember { mutableStateOf(false) }
      Column(Modifier.height(400.dp).verticalScroll(scroll)) {
        Spacer(Modifier.height(300.dp))
        OptionalDetailsSection(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            detailsCount = 0,
        ) {
          Text(DETAILS)
        }
        Spacer(Modifier.height(600.dp))
      }
    }

    // Started on the row, a drag up scrolls the form and leaves the details folded
    toggle().performTouchInput { swipeUp(startY = bottom, endY = top) }
    composeTestRule.runOnIdle { assertTrue("the form didn't scroll", scroll.value > 0) }
    content().assertDoesNotExist()

    val scrolled = composeTestRule.runOnIdle { scroll.value }
    toggle().performTouchInput { swipeDown(startY = top, endY = bottom) }
    content().assertExists()
    composeTestRule.runOnIdle { assertTrue("the form didn't scroll", scroll.value < scrolled) }
  }

  @Test
  fun theRowSaysHowManyDetailsAreChosen_onlyWhenThereAreSome() {
    var count by mutableStateOf(0)
    composeTestRule.setContent {
      var expanded by remember { mutableStateOf(false) }
      OptionalDetailsSection(
          expanded = expanded,
          onExpandedChange = { expanded = it },
          detailsCount = count,
      ) {
        Text(DETAILS)
      }
    }

    composeTestRule
        .onNodeWithTag(OptionalDetailsSectionTestTags.COUNT, useUnmergedTree = true)
        .assertDoesNotExist()

    composeTestRule.runOnIdle { count = 1 }
    composeTestRule
        .onNodeWithTag(OptionalDetailsSectionTestTags.COUNT, useUnmergedTree = true)
        .assertTextEquals("1 detail added")

    composeTestRule.runOnIdle { count = 3 }
    composeTestRule
        .onNodeWithTag(OptionalDetailsSectionTestTags.COUNT, useUnmergedTree = true)
        .assertTextEquals("3 details added")
  }

  private fun setSection() {
    composeTestRule.setContent {
      var expanded by remember { mutableStateOf(false) }
      OptionalDetailsSection(
          expanded = expanded,
          onExpandedChange = { expanded = it },
          detailsCount = 0,
      ) {
        Text(DETAILS)
      }
    }
  }

  private fun toggle() = composeTestRule.onNodeWithTag(OptionalDetailsSectionTestTags.TOGGLE)

  private fun content() = composeTestRule.onNodeWithTag(OptionalDetailsSectionTestTags.CONTENT)

  private fun hasState(description: String) =
      SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, description)

  private companion object {
    const val DETAILS = "The direction and the chips"
  }
}
