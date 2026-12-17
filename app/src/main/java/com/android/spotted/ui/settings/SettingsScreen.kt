// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.spotted.R
import com.android.spotted.model.settings.AppLanguage
import com.android.spotted.model.settings.ThemeMode
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.asString
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object SettingsScreenTestTags {
  const val SCREEN = "settings_screen"
  const val BACK_BUTTON = "settings_backButton"
  const val APPEARANCE_SECTION = "settings_appearanceSection"
  const val APPEARANCE_TITLE = "settings_appearanceTitle"
  const val THEME_ERROR = "settings_themeError"
  const val LANGUAGE_SECTION = "settings_languageSection"
  const val LANGUAGE_TITLE = "settings_languageTitle"
  const val LANGUAGE_ERROR = "settings_languageError"
  const val ACCOUNT_SECTION = "settings_accountSection"
  const val SIGN_OUT = "settings_signOut"
  const val DELETE_ACCOUNT = "settings_deleteAccount"
  const val DELETE_CONFIRM_DIALOG = "settings_deleteConfirmDialog"
  const val DELETE_CONFIRM = "settings_deleteConfirm"
  const val DELETE_CANCEL = "settings_deleteCancel"
  const val ERROR = "settings_error"

  /** The row of [mode] in the Appearance section, e.g. `settings_themeOption_dark`. */
  fun themeOption(mode: ThemeMode) = "settings_themeOption_${mode.name.lowercase()}"

  /** The row of [language] in the Language section, e.g. `settings_languageOption_french`. */
  fun languageOption(language: AppLanguage) = "settings_languageOption_${language.name.lowercase()}"
}

/** String resources of the Settings screen that tests check. */
object SettingsScreenTexts {
  val TITLE = R.string.settings_title
  val APPEARANCE = R.string.settings_appearance
  val THEME_SYSTEM = R.string.settings_theme_system
  val THEME_LIGHT = R.string.settings_theme_light
  val THEME_DARK = R.string.settings_theme_dark
  val LANGUAGE = R.string.settings_language
  val LANGUAGE_SYSTEM = R.string.settings_language_system
  val LANGUAGE_ENGLISH = R.string.settings_language_english
  val LANGUAGE_FRENCH = R.string.settings_language_french
  val ACCOUNT = R.string.settings_account
  val SIGN_OUT = R.string.settings_sign_out
  val DELETE_ACCOUNT = R.string.settings_delete_account
}

/**
 * Settings screen wired to its [SettingsViewModel]. [onBack] returns to the previous screen. A
 * picked theme is saved by the ViewModel, and MainActivity redraws the app with it.
 *
 * Deleting the account asks for a confirmation first. Signing out and deleting first clear the
 * Google account remembered by Credential Manager (#75), so the next sign-in asks which account to
 * use; MainViewModel then sends the app back to Sign in.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    notificationsViewModel: NotificationPreferencesViewModel =
        viewModel(factory = NotificationPreferencesViewModel.Factory),
    onBack: () -> Unit = {},
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  // The language may have been changed in Android's app settings while the app was in the
  // background
  LifecycleResumeEffect(viewModel) {
    viewModel.refreshLanguage()
    onPauseOrDispose {}
  }
  val notificationsState by notificationsViewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  // Forgets the chosen Google account; the ViewModel runs it once the buttons are disabled
  val clearCredentials: suspend () -> Unit = {
    runCatching {
      CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }
  }

  SettingsContent(
      state = state,
      onBack = onBack,
      onSignOut = { viewModel.signOut(clearCredentials) },
      onDeleteAccount = viewModel::requestDeleteAccount,
      onThemeSelected = viewModel::onThemeSelected,
      onLanguageSelected = viewModel::onLanguageSelected,
      notificationsState = notificationsState,
      notificationsCallbacks =
          NotificationsCallbacks(
              onLostPetNearHomeChanged = notificationsViewModel::onLostPetNearHomeChanged,
              onNewSightingOnMyAlertChanged = notificationsViewModel::onNewSightingOnMyAlertChanged,
              onThanksReceivedChanged = notificationsViewModel::onThanksReceivedChanged,
              onQuietHoursEnabledChanged = notificationsViewModel::onQuietHoursEnabledChanged,
              onQuietHoursStartChanged = notificationsViewModel::onQuietHoursStartChanged,
              onQuietHoursEndChanged = notificationsViewModel::onQuietHoursEndChanged,
          ),
  )

  if (state.isDeleteConfirmationVisible) {
    DeleteAccountConfirmDialog(
        onConfirm = { viewModel.deleteAccount(clearCredentials) },
        onCancel = viewModel::cancelDeleteAccount,
    )
  }
}

/**
 * Stateless Settings screen: a top bar with a Back button, then the Appearance, Notifications and
 * Account sections, scrolling when they don't fit.
 */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    onBack: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onThemeSelected: (ThemeMode) -> Unit = {},
    onLanguageSelected: (AppLanguage) -> Unit = {},
    notificationsState: NotificationPreferencesUiState = NotificationPreferencesUiState(),
    notificationsCallbacks: NotificationsCallbacks = NotificationsCallbacks(),
) {
  Box(
      Modifier.fillMaxSize()
          .background(SpottedTheme.colors.screenBackground)
          .testTag(SettingsScreenTestTags.SCREEN)
  ) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SpottedTopBar(
          title = stringResource(SettingsScreenTexts.TITLE),
          onBack = onBack,
          backTestTag = SettingsScreenTestTags.BACK_BUTTON,
      )
      AppearanceSection(state, onThemeSelected)
      LanguageSection(state, onLanguageSelected)
      NotificationsSection(notificationsState, notificationsCallbacks)
      AccountSection(state, onSignOut, onDeleteAccount)
    }
  }
}

/**
 * "Appearance" section: one radio row per [ThemeMode], the saved one selected, and the error if the
 * last pick couldn't be saved.
 */
@Composable
private fun AppearanceSection(state: SettingsUiState, onThemeSelected: (ThemeMode) -> Unit) {
  val colors = SpottedTheme.colors
  Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().testTag(SettingsScreenTestTags.APPEARANCE_SECTION),
  ) {
    Text(
        stringResource(SettingsScreenTexts.APPEARANCE),
        style = jakarta(11, 14f, FontWeight.SemiBold, colors.textLabel, spacing = 0.66f),
        modifier = Modifier.testTag(SettingsScreenTestTags.APPEARANCE_TITLE),
    )
    // One group, so accessibility services read the rows as a single choice
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .selectableGroup()
    ) {
      ThemeMode.entries.forEach { mode ->
        OptionRow(
            label = mode.label(),
            selected = mode == state.themeMode,
            onClick = { onThemeSelected(mode) },
            testTag = SettingsScreenTestTags.themeOption(mode),
        )
      }
    }
    state.themeErrorMessage?.let { message ->
      Text(
          message.asString(),
          style = jakarta(13, 17f, FontWeight.SemiBold, colors.error),
          modifier = Modifier.testTag(SettingsScreenTestTags.THEME_ERROR),
      )
    }
  }
}

/**
 * "Language" section: one radio row per [AppLanguage], the one in use selected, and the error if
 * Android refused the last pick. Picking a language redraws the whole app in it.
 */
@Composable
private fun LanguageSection(state: SettingsUiState, onLanguageSelected: (AppLanguage) -> Unit) {
  val colors = SpottedTheme.colors
  Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().testTag(SettingsScreenTestTags.LANGUAGE_SECTION),
  ) {
    Text(
        stringResource(SettingsScreenTexts.LANGUAGE),
        style = jakarta(11, 14f, FontWeight.SemiBold, colors.textLabel, spacing = 0.66f),
        modifier = Modifier.testTag(SettingsScreenTestTags.LANGUAGE_TITLE),
    )
    // One group, so accessibility services read the rows as a single choice
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .selectableGroup()
    ) {
      AppLanguage.entries.forEach { language ->
        OptionRow(
            label = language.label(),
            selected = language == state.language,
            onClick = { onLanguageSelected(language) },
            testTag = SettingsScreenTestTags.languageOption(language),
        )
      }
    }
    state.languageErrorMessage?.let { message ->
      Text(
          message.asString(),
          style = jakarta(13, 17f, FontWeight.SemiBold, colors.error),
          modifier = Modifier.testTag(SettingsScreenTestTags.LANGUAGE_ERROR),
      )
    }
  }
}

/** One option of a Settings choice: a radio button and its label, the whole row clickable. */
@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit, testTag: String) {
  val colors = SpottedTheme.colors
  Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          Modifier.fillMaxWidth()
              .heightIn(min = 56.dp)
              .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
              .padding(horizontal = 12.dp)
              .testTag(testTag),
  ) {
    // onClick = null: the row handles the click, so the button and its label are one target
    RadioButton(
        selected = selected,
        onClick = null,
        colors =
            RadioButtonDefaults.colors(
                selectedColor = colors.blue,
                unselectedColor = colors.textSecondary,
            ),
    )
    Text(
        label,
        style = jakarta(16, 22f, FontWeight.SemiBold, colors.ink),
        modifier = Modifier.padding(start = 12.dp),
    )
  }
}

/** The name of a theme, as shown in the Appearance section. */
@Composable
private fun ThemeMode.label(): String =
    when (this) {
      ThemeMode.SYSTEM -> stringResource(SettingsScreenTexts.THEME_SYSTEM)
      ThemeMode.LIGHT -> stringResource(SettingsScreenTexts.THEME_LIGHT)
      ThemeMode.DARK -> stringResource(SettingsScreenTexts.THEME_DARK)
    }

/**
 * The name of a language, as shown in the Language section. English and French are written in their
 * own language, so a user can find theirs whatever the app is showing.
 */
@Composable
private fun AppLanguage.label(): String =
    when (this) {
      AppLanguage.SYSTEM -> stringResource(SettingsScreenTexts.LANGUAGE_SYSTEM)
      AppLanguage.ENGLISH -> stringResource(SettingsScreenTexts.LANGUAGE_ENGLISH)
      AppLanguage.FRENCH -> stringResource(SettingsScreenTexts.LANGUAGE_FRENCH)
    }

/**
 * "Account" section: the Sign out and Delete account buttons, both disabled while leaving, and the
 * error.
 */
@Composable
private fun AccountSection(
    state: SettingsUiState,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
  val colors = SpottedTheme.colors
  Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().testTag(SettingsScreenTestTags.ACCOUNT_SECTION),
  ) {
    Text(
        stringResource(SettingsScreenTexts.ACCOUNT),
        style = jakarta(11, 14f, FontWeight.SemiBold, colors.textLabel, spacing = 0.66f),
    )
    AccountButton(
        text = stringResource(SettingsScreenTexts.SIGN_OUT),
        enabled = !state.isLeaving,
        onClick = onSignOut,
        testTag = SettingsScreenTestTags.SIGN_OUT,
    )
    AccountButton(
        text = stringResource(SettingsScreenTexts.DELETE_ACCOUNT),
        enabled = !state.isLeaving,
        onClick = onDeleteAccount,
        testTag = SettingsScreenTestTags.DELETE_ACCOUNT,
    )
    state.errorMessage?.let { message ->
      Text(
          message.asString(),
          style = jakarta(13, 17f, FontWeight.SemiBold, colors.error),
          modifier = Modifier.testTag(SettingsScreenTestTags.ERROR),
      )
    }
  }
}

/** Full-width red button of the Account section; greyed out while disabled. */
@Composable
private fun AccountButton(text: String, enabled: Boolean, onClick: () -> Unit, testTag: String) {
  val colors = SpottedTheme.colors
  TextButton(
      onClick = onClick,
      enabled = enabled,
      modifier =
          Modifier.fillMaxWidth()
              .heightIn(min = 56.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.surface)
              .testTag(testTag),
  ) {
    Text(
        text,
        style =
            jakarta(
                16,
                22f,
                FontWeight.SemiBold,
                if (enabled) colors.error else colors.textSecondary,
            ),
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
  }
}

/**
 * Asks the user to confirm the account deletion. Tapping outside the dialog or going back counts as
 * [onCancel].
 */
@Composable
internal fun DeleteAccountConfirmDialog(onConfirm: () -> Unit, onCancel: () -> Unit) {
  val colors = SpottedTheme.colors
  AlertDialog(
      onDismissRequest = onCancel,
      containerColor = colors.surface,
      modifier = Modifier.testTag(SettingsScreenTestTags.DELETE_CONFIRM_DIALOG),
      title = {
        Text(
            stringResource(R.string.delete_account_confirm_title),
            style = jakarta(18, 24f, FontWeight.ExtraBold, colors.ink),
        )
      },
      text = {
        Text(
            stringResource(R.string.delete_account_confirm_text),
            style = jakarta(14, 20f, FontWeight.Medium, colors.textSecondary),
        )
      },
      confirmButton = {
        TextButton(
            onClick = onConfirm,
            modifier = Modifier.testTag(SettingsScreenTestTags.DELETE_CONFIRM),
        ) {
          Text(
              stringResource(R.string.delete_account_confirm_delete),
              style = jakarta(15, 20f, FontWeight.SemiBold, colors.error),
          )
        }
      },
      dismissButton = {
        TextButton(
            onClick = onCancel,
            modifier = Modifier.testTag(SettingsScreenTestTags.DELETE_CANCEL),
        ) {
          Text(
              stringResource(R.string.delete_account_confirm_cancel),
              style = jakarta(15, 20f, FontWeight.SemiBold, colors.blueText),
          )
        }
      },
  )
}
