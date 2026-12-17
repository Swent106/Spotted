// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.R
import com.android.spotted.model.settings.AppLanguage
import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The stateless Settings screen, drawn from a hand-built state. */
@RunWith(AndroidJUnit4::class)
class SettingsContentTest {
  private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

  @get:Rule val composeTestRule = createComposeRule()

  private var backClicks = 0
  private var signOutClicks = 0
  private var deleteAccountClicks = 0
  private val selectedThemes = mutableListOf<ThemeMode>()
  private val selectedLanguages = mutableListOf<AppLanguage>()

  private fun setContent(state: SettingsUiState = SettingsUiState()) {
    composeTestRule.setContent {
      SettingsContent(
          state = state,
          onBack = { backClicks++ },
          onSignOut = { signOutClicks++ },
          onDeleteAccount = { deleteAccountClicks++ },
          onThemeSelected = { selectedThemes += it },
          onLanguageSelected = { selectedLanguages += it },
      )
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  /**
   * The node with [tag], scrolled into view first: the Notifications section pushes the Account
   * section below the screen on small devices, and the screen scrolls.
   */
  private fun scrolledTo(tag: String) = node(tag).performScrollTo()

  @Test
  fun screen_showsTitleAndBackButton() {
    setContent()

    node(SettingsScreenTestTags.SCREEN).assertIsDisplayed()
    composeTestRule
        .onNodeWithText(resources.getString(SettingsScreenTexts.TITLE))
        .assertIsDisplayed()
    node(SettingsScreenTestTags.BACK_BUTTON)
        .assertIsDisplayed()
        .assertIsEnabled()
        .assertHasClickAction()
  }

  @Test
  fun backButton_callsOnBackOnce() {
    setContent()
    assertEquals(0, backClicks)

    node(SettingsScreenTestTags.BACK_BUTTON).performClick()

    assertEquals(1, backClicks)
  }

  @Test
  fun everyTestTag_startsWithSettingsPrefix() {
    setContent()

    val tags = collectTags(composeTestRule.onNode(isRoot(), useUnmergedTree = true))

    assertTrue(
        tags.containsAll(
            listOf(
                SettingsScreenTestTags.SCREEN,
                SettingsScreenTestTags.BACK_BUTTON,
                SettingsScreenTestTags.APPEARANCE_SECTION,
                SettingsScreenTestTags.APPEARANCE_TITLE,
                SettingsScreenTestTags.themeOption(ThemeMode.SYSTEM),
                SettingsScreenTestTags.themeOption(ThemeMode.LIGHT),
                SettingsScreenTestTags.themeOption(ThemeMode.DARK),
                SettingsScreenTestTags.ACCOUNT_SECTION,
                SettingsScreenTestTags.SIGN_OUT,
                SettingsScreenTestTags.DELETE_ACCOUNT,
            )
        )
    )
    tags.forEach { tag ->
      assertTrue("\"$tag\" should start with settings_", tag.startsWith("settings_"))
    }
  }

  // ===================== Appearance section =====================

  private fun themeOption(mode: ThemeMode) = node(SettingsScreenTestTags.themeOption(mode))

  /** [selected] is shown as the chosen theme, and no other option is. */
  private fun assertOnlySelected(selected: ThemeMode) {
    ThemeMode.entries.forEach { mode ->
      if (mode == selected) themeOption(mode).assertIsSelected()
      else themeOption(mode).assertIsNotSelected()
    }
  }

  @Test
  fun appearanceSection_showsItsLabelAndTheThreeThemes() {
    setContent()

    node(SettingsScreenTestTags.APPEARANCE_SECTION).assertIsDisplayed()
    node(SettingsScreenTestTags.APPEARANCE_TITLE)
        .assertIsDisplayed()
        .assertTextEquals(resources.getString(SettingsScreenTexts.APPEARANCE))
    // Merged tree: each row is one selectable node holding its label
    mapOf(
            ThemeMode.SYSTEM to resources.getString(SettingsScreenTexts.THEME_SYSTEM),
            ThemeMode.LIGHT to resources.getString(SettingsScreenTexts.THEME_LIGHT),
            ThemeMode.DARK to resources.getString(SettingsScreenTexts.THEME_DARK),
        )
        .forEach { (mode, label) ->
          composeTestRule
              .onNodeWithTag(SettingsScreenTestTags.themeOption(mode))
              .assertIsDisplayed()
              .assert(hasText(label))
        }
  }

  @Test
  fun themeOptions_areRadioButtons() {
    setContent()

    ThemeMode.entries.forEach { mode ->
      themeOption(mode)
          .assertIsDisplayed()
          .assertHasClickAction()
          .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }
  }

  @Test
  fun savedTheme_isTheOnlySelectedOption() {
    var state by mutableStateOf(SettingsUiState())
    composeTestRule.setContent { SettingsContent(state = state) }

    ThemeMode.entries.forEach { saved ->
      state = SettingsUiState(themeMode = saved)
      composeTestRule.waitForIdle()

      assertOnlySelected(saved)
    }
  }

  @Test
  fun tappingEachTheme_callsOnThemeSelectedOnceWithIt_andNothingElse() {
    setContent()

    themeOption(ThemeMode.DARK).performClick()
    themeOption(ThemeMode.LIGHT).performClick()
    themeOption(ThemeMode.SYSTEM).performClick()

    assertEquals(listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM), selectedThemes)
    assertEquals(0, backClicks)
    assertEquals(0, signOutClicks)
    assertEquals(0, deleteAccountClicks)
  }

  @Test
  fun themeOptions_haveAtLeast56DpTouchTarget() {
    setContent()

    ThemeMode.entries.forEach { mode ->
      val heightPx = themeOption(mode).fetchSemanticsNode().boundsInRoot.height
      val heightDp = with(composeTestRule.density) { heightPx.toDp() }
      assertTrue("$mode touch target was $heightDp", heightDp >= 56.dp)
    }
  }

  @Test
  fun themeSaveFailure_showsTheThemeError_andNotTheAccountError() {
    setContent(SettingsUiState(themeErrorMessage = SettingsViewModel.THEME_SAVE_FAILED))

    node(SettingsScreenTestTags.THEME_ERROR)
        .assertIsDisplayed()
        .assertTextEquals(SettingsViewModel.THEME_SAVE_FAILED.asString(resources))
    assertTrue(
        composeTestRule
            .onAllNodesWithTag(SettingsScreenTestTags.ERROR, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .isEmpty()
    )
  }

  @Test
  fun withoutThemeError_noThemeErrorIsShown() {
    setContent()

    assertTrue(
        composeTestRule
            .onAllNodesWithTag(SettingsScreenTestTags.THEME_ERROR, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .isEmpty()
    )
  }

  // ===================== Account section =====================

  @Test
  fun accountSection_showsItsLabelAndAnEnabledSignOutButton() {
    setContent()

    scrolledTo(SettingsScreenTestTags.ACCOUNT_SECTION).assertIsDisplayed()
    composeTestRule
        .onNodeWithText(resources.getString(SettingsScreenTexts.ACCOUNT))
        .assertIsDisplayed()
    scrolledTo(SettingsScreenTestTags.SIGN_OUT)
        .assertIsDisplayed()
        .assertIsEnabled()
        .assertHasClickAction()
    composeTestRule
        .onNodeWithText(resources.getString(SettingsScreenTexts.SIGN_OUT))
        .assertIsDisplayed()
  }

  @Test
  fun signOutButton_callsOnSignOutOnce_andNotOnBack() {
    setContent()

    scrolledTo(SettingsScreenTestTags.SIGN_OUT).performClick()

    assertEquals(1, signOutClicks)
    assertEquals(0, backClicks)
  }

  @Test
  fun signOutButton_whileLeaving_isDisabledAndIgnoresClicks() {
    setContent(SettingsUiState(isLeaving = true))

    scrolledTo(SettingsScreenTestTags.SIGN_OUT).assertIsDisplayed().assertIsNotEnabled()
    scrolledTo(SettingsScreenTestTags.SIGN_OUT).performClick()

    assertEquals(0, signOutClicks)
  }

  @Test
  fun signOutButton_hasAtLeast56DpTouchTarget() {
    setContent()

    val heightPx =
        scrolledTo(SettingsScreenTestTags.SIGN_OUT).fetchSemanticsNode().boundsInRoot.height
    val heightDp = with(composeTestRule.density) { heightPx.toDp() }

    assertTrue("Sign-out touch target was $heightDp", heightDp >= 56.dp)
  }

  @Test
  fun signOutFailure_showsTheErrorMessage() {
    setContent(SettingsUiState(errorMessage = SettingsViewModel.SIGN_OUT_FAILED))

    scrolledTo(SettingsScreenTestTags.ERROR)
        .assertIsDisplayed()
        .assertTextEquals(SettingsViewModel.SIGN_OUT_FAILED.asString(resources))
    // The user can try again
    scrolledTo(SettingsScreenTestTags.SIGN_OUT).assertIsEnabled()
  }

  @Test
  fun deleteAccountButton_isShownAndEnabled() {
    setContent()

    scrolledTo(SettingsScreenTestTags.DELETE_ACCOUNT)
        .assertIsDisplayed()
        .assertIsEnabled()
        .assertHasClickAction()
    composeTestRule
        .onNodeWithText(resources.getString(SettingsScreenTexts.DELETE_ACCOUNT))
        .assertIsDisplayed()
  }

  @Test
  fun deleteAccountButton_callsOnDeleteAccountOnce_andNothingElse() {
    setContent()

    scrolledTo(SettingsScreenTestTags.DELETE_ACCOUNT).performClick()

    assertEquals(1, deleteAccountClicks)
    assertEquals(0, signOutClicks)
    assertEquals(0, backClicks)
  }

  @Test
  fun deleteAccountButton_whileLeaving_isDisabledAndIgnoresClicks() {
    setContent(SettingsUiState(isLeaving = true))

    scrolledTo(SettingsScreenTestTags.DELETE_ACCOUNT).assertIsDisplayed().assertIsNotEnabled()
    scrolledTo(SettingsScreenTestTags.DELETE_ACCOUNT).performClick()

    assertEquals(0, deleteAccountClicks)
  }

  @Test
  fun deleteFailure_showsTheErrorMessage_andTheButtonStaysEnabled() {
    setContent(SettingsUiState(errorMessage = SettingsViewModel.DELETE_FAILED))

    scrolledTo(SettingsScreenTestTags.ERROR)
        .assertIsDisplayed()
        .assertTextEquals(SettingsViewModel.DELETE_FAILED.asString(resources))
    scrolledTo(SettingsScreenTestTags.DELETE_ACCOUNT).assertIsEnabled()
  }

  // ===================== Delete confirmation =====================

  private var confirms = 0
  private var cancels = 0

  private fun setConfirmDialog() {
    composeTestRule.setContent {
      SpottedTheme {
        DeleteAccountConfirmDialog(onConfirm = { confirms++ }, onCancel = { cancels++ })
      }
    }
  }

  @Test
  fun deleteConfirmation_showsTheWarningAndBothButtons() {
    setConfirmDialog()

    composeTestRule.onNodeWithTag(SettingsScreenTestTags.DELETE_CONFIRM_DIALOG).assertIsDisplayed()
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    composeTestRule
        .onNodeWithText(context.getString(R.string.delete_account_confirm_title))
        .assertIsDisplayed()
    composeTestRule
        .onNodeWithText(context.getString(R.string.delete_account_confirm_text))
        .assertIsDisplayed()
    composeTestRule.onNodeWithTag(SettingsScreenTestTags.DELETE_CONFIRM).assertIsDisplayed()
    composeTestRule.onNodeWithTag(SettingsScreenTestTags.DELETE_CANCEL).assertIsDisplayed()
  }

  @Test
  fun deleteConfirmation_cancel_deletesNothing() {
    setConfirmDialog()

    composeTestRule.onNodeWithTag(SettingsScreenTestTags.DELETE_CANCEL).performClick()

    assertEquals(1, cancels)
    assertEquals(0, confirms)
  }

  @Test
  fun deleteConfirmation_delete_confirmsOnce() {
    setConfirmDialog()

    composeTestRule.onNodeWithTag(SettingsScreenTestTags.DELETE_CONFIRM).performClick()

    assertEquals(1, confirms)
    assertEquals(0, cancels)
  }

  @Test
  fun noError_showsNoErrorMessage() {
    setContent()

    node(SettingsScreenTestTags.ERROR).assertDoesNotExist()
  }

  /** Every test tag set on the node of [root] or below it. */
  private fun collectTags(root: SemanticsNodeInteraction): List<String> {
    fun walk(node: SemanticsNode): List<String> =
        listOfNotNull(node.config.getOrNull(SemanticsProperties.TestTag)) +
            node.children.flatMap(::walk)
    return walk(root.fetchSemanticsNode())
  }

  // ===================== Language =====================

  @Test
  fun languageSection_showsItsLabelAndTheThreeLanguages() {
    setContent()

    scrolledTo(SettingsScreenTestTags.LANGUAGE_TITLE)
        .assertIsDisplayed()
        .assertTextEquals(resources.getString(SettingsScreenTexts.LANGUAGE))
    // English and French are written in their own language, whatever the app shows
    mapOf(
            AppLanguage.SYSTEM to resources.getString(SettingsScreenTexts.LANGUAGE_SYSTEM),
            AppLanguage.ENGLISH to "English",
            AppLanguage.FRENCH to "Français",
        )
        .forEach { (language, label) ->
          composeTestRule
              .onNodeWithTag(SettingsScreenTestTags.languageOption(language))
              .performScrollTo()
              .assertIsDisplayed()
              .assert(hasText(label))
              .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        }
  }

  @Test
  fun languageInUse_isTheOnlySelectedOption() {
    setContent(SettingsUiState(language = AppLanguage.FRENCH))

    AppLanguage.entries.forEach { language ->
      val option =
          composeTestRule
              .onNodeWithTag(SettingsScreenTestTags.languageOption(language))
              .performScrollTo()
      if (language == AppLanguage.FRENCH) option.assertIsSelected()
      else option.assertIsNotSelected()
    }
  }

  @Test
  fun tappingALanguage_reportsIt() {
    setContent()

    composeTestRule
        .onNodeWithTag(SettingsScreenTestTags.languageOption(AppLanguage.FRENCH))
        .performScrollTo()
        .performClick()

    assertEquals(listOf(AppLanguage.FRENCH), selectedLanguages)
  }

  @Test
  fun languageError_isShownOnlyWhenThereIsOne() {
    setContent(SettingsUiState(languageErrorMessage = SettingsViewModel.LANGUAGE_SAVE_FAILED))

    scrolledTo(SettingsScreenTestTags.LANGUAGE_ERROR)
        .assertIsDisplayed()
        .assertTextEquals(SettingsViewModel.LANGUAGE_SAVE_FAILED.asString(resources))
  }

  @Test
  fun noLanguageError_showsNoError() {
    setContent()

    node(SettingsScreenTestTags.LANGUAGE_ERROR).assertDoesNotExist()
  }
}
