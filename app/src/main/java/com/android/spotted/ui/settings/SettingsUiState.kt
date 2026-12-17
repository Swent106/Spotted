// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import com.android.spotted.model.settings.ThemeMode

/** State of the Settings screen, filled by [SettingsViewModel]. */
data class SettingsUiState(
    /**
     * True while signing out or deleting the account: both buttons are disabled meanwhile, so the
     * two can't run at once.
     */
    val isLeaving: Boolean = false,
    val errorMessage: String? = null,
    /** True while the "Delete your account?" confirmation is shown. */
    val isDeleteConfirmationVisible: Boolean = false,
    /** The saved theme, shown as the selected option of the Appearance section. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Shown in the Appearance section when the picked theme couldn't be saved. */
    val themeErrorMessage: String? = null,
    /**
     * How many users the user blocked, live, for the Privacy section; null while loading or if the
     * list can't be read.
     */
    val blockedCount: Int? = null,
)
