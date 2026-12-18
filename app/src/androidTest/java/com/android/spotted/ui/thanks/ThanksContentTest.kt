// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.thanks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.R
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for [ThanksContent], the "Thank your helpers" step after "My pet is home" (#468). */
@RunWith(AndroidJUnit4::class)
class ThanksContentTest {
  private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

  @get:Rule val composeTestRule = createComposeRule()

  private val toggled = mutableListOf<String>()
  private val clicks = mutableMapOf<String, Int>()

  private fun click(name: String): () -> Unit = { clicks[name] = (clicks[name] ?: 0) + 1 }

  private fun clicks(name: String) = clicks[name] ?: 0

  private val marc = ThankableHelper("marc", "s1", null, 1_764_800_000_000, 2)
  private val sofia = ThankableHelper("sofia", "s2", null, 1_764_700_000_000, 1)

  private val loaded = ThanksUiState(isLoading = false, helpers = listOf(marc, sofia))

  private fun setContent(state: ThanksUiState, darkTheme: Boolean = false) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        ThanksContent(
            state = state,
            onBack = click("back"),
            onToggle = { toggled += it },
            onSend = click("send"),
            onSkip = click("skip"),
            onRetry = click("retry"),
        )
      }
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  @Test
  fun helpers_areListedWithTheDayAndCountOfTheirConfirmedSightings() {
    setContent(loaded)

    composeTestRule.onNodeWithText("Thank your helpers").assertIsDisplayed()
    composeTestRule.onNodeWithText(helperLabel(marc, resources)).assertIsDisplayed()
    composeTestRule.onNodeWithText(helperLabel(sofia, resources)).assertIsDisplayed()
  }

  @Test
  fun select_tappingAHelper_togglesThem() {
    setContent(loaded)

    node(ThanksScreenTestTags.helper("sofia")).performClick()

    assertEquals(listOf("sofia"), toggled)
  }

  @Test
  fun select_pickedHelpersAreSelected_andCountedOnTheButton() {
    var state by mutableStateOf(loaded)
    composeTestRule.setContent { SpottedTheme { ThanksContent(state = state) } }

    node(ThanksScreenTestTags.helper("marc")).assertIsNotSelected()
    node(ThanksScreenTestTags.SEND).assertIsNotEnabled()

    state = loaded.copy(helpers = listOf(marc.copy(selected = true), sofia.copy(selected = true)))

    node(ThanksScreenTestTags.helper("marc")).assertIsSelected()
    composeTestRule.onNodeWithText("Send thanks (2)").assertIsDisplayed()
    node(ThanksScreenTestTags.SEND).assertIsEnabled()
  }

  @Test
  fun submit_sendCallsOnSend() {
    setContent(loaded.copy(helpers = listOf(marc.copy(selected = true), sofia)))

    node(ThanksScreenTestTags.SEND).performClick()

    assertEquals(1, clicks("send"))
  }

  @Test
  fun submit_whileSubmitting_nothingCanBeTapped() {
    setContent(
        loaded.copy(helpers = listOf(marc.copy(selected = true), sofia), isSubmitting = true)
    )

    node(ThanksScreenTestTags.SEND).assertIsNotEnabled()
    node(ThanksScreenTestTags.SKIP).assertIsNotEnabled()
    node(ThanksScreenTestTags.helper("sofia")).performClick()
    assertEquals(emptyList<String>(), toggled)
  }

  @Test
  fun submit_failure_showsTheErrorAndKeepsTheList() {
    setContent(
        loaded.copy(
            helpers = listOf(marc.copy(selected = true), sofia),
            submitErrorMessage = ThanksViewModel.SUBMIT_FAILED,
        )
    )

    node(ThanksScreenTestTags.SUBMIT_ERROR).assertTextEquals(ThanksViewModel.SUBMIT_FAILED)
    node(ThanksScreenTestTags.helper("marc")).assertIsDisplayed()
    node(ThanksScreenTestTags.SEND).assertIsEnabled()
  }

  @Test
  fun thanked_helperIsMarkedAndCannotBePicked() {
    setContent(loaded.copy(helpers = listOf(marc.copy(thanked = true), sofia)))

    composeTestRule
        .onNodeWithText("✓ Thanked · ${helperLabel(marc, resources)}")
        .assertIsDisplayed()
    node(ThanksScreenTestTags.helper("marc")).assertIsNotEnabled()
    node(ThanksScreenTestTags.helper("marc")).performClick()
    assertEquals(emptyList<String>(), toggled)
  }

  @Test
  fun skip_andBack_callTheirCallbacks() {
    setContent(loaded)

    node(ThanksScreenTestTags.SKIP).performClick()
    node(ThanksScreenTestTags.BACK_BUTTON).performClick()

    assertEquals(1, clicks("skip"))
    assertEquals(1, clicks("back"))
    assertEquals(0, clicks("send"))
  }

  @Test
  fun loading_showsTheSpinnerOnly() {
    setContent(ThanksUiState())

    node(ThanksScreenTestTags.LOADING).assertIsDisplayed()
    node(ThanksScreenTestTags.helper("marc")).assertDoesNotExist()
    node(ThanksScreenTestTags.SEND).assertIsNotEnabled()
  }

  @Test
  fun loadError_showsTheMessage_andRetryCallsOnRetry() {
    setContent(ThanksUiState(isLoading = false, loadErrorMessage = ThanksViewModel.NOT_CLOSED))

    node(ThanksScreenTestTags.LOAD_ERROR).assertTextEquals(ThanksViewModel.NOT_CLOSED)
    node(ThanksScreenTestTags.RETRY).performClick()

    assertEquals(1, clicks("retry"))
  }

  @Test
  fun empty_saysNobodyToThank_andSkipStillWorks() {
    setContent(ThanksUiState(isLoading = false))

    node(ThanksScreenTestTags.EMPTY).assertIsDisplayed()
    node(ThanksScreenTestTags.SEND).assertIsNotEnabled()
    node(ThanksScreenTestTags.SKIP).performClick()
    assertEquals(1, clicks("skip"))
  }

  @Test
  fun subtitle_saysHelpersGetANotification() {
    setContent(loaded)
    val context = InstrumentationRegistry.getInstrumentation().targetContext

    // A thanks now sends the helper a notification (#667)
    composeTestRule.onNodeWithText(context.getString(R.string.thanks_optional)).assertIsDisplayed()
    composeTestRule.onNodeWithText("they get a notification", substring = true).assertIsDisplayed()
  }

  @Test
  fun darkTheme_showsTheSameScreen() {
    setContent(loaded.copy(helpers = listOf(marc.copy(selected = true), sofia)), darkTheme = true)

    composeTestRule.onNodeWithText("Thank your helpers").assertIsDisplayed()
    node(ThanksScreenTestTags.helper("marc")).assertIsSelected()
    composeTestRule.onNodeWithText("Send thanks (1)").assertIsDisplayed()
  }
}
