// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.ui.components.UiText

/** State of the Notifications section of Settings, filled by [NotificationPreferencesViewModel]. */
data class NotificationPreferencesUiState(
    /** The saved preferences: each switch shows its value once it is saved. */
    val preferences: NotificationPreferences = NotificationPreferences(),
    /** True until the saved preferences are read for the first time. */
    val isLoading: Boolean = true,
    /** Shown instead of the switches when the preferences can't be read. */
    val loadErrorMessage: UiText? = null,
    /** Shown under the section when the last change couldn't be saved. */
    val saveErrorMessage: UiText? = null,
    /** Shown under the quiet hours when the picked start and end are the same time. */
    val quietHoursErrorMessage: UiText? = null,
) {
  /** The switches and times can be changed: the preferences are read and can be saved. */
  val canEdit: Boolean
    get() = !isLoading && loadErrorMessage == null
}
