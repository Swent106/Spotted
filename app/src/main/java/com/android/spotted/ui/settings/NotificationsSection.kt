// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.ui.components.asString
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import java.util.Locale

object NotificationsSectionTestTags {
  const val SECTION = "settings_notificationsSection"
  const val LOAD_ERROR = "settings_notificationsLoadError"
  const val SAVE_ERROR = "settings_notificationsSaveError"
  const val LOST_PET_NEAR_HOME = "settings_notifLostPetNearHome"
  const val NEW_SIGHTING_ON_MY_ALERT = "settings_notifNewSightingOnMyAlert"
  const val THANKS_RECEIVED = "settings_notifThanksReceived"
  const val QUIET_HOURS = "settings_notifQuietHours"
  const val QUIET_HOURS_START = "settings_quietHoursStart"
  const val QUIET_HOURS_END = "settings_quietHoursEnd"
  const val QUIET_HOURS_ERROR = "settings_quietHoursError"
  const val TIME_PICKER_DIALOG = "settings_timePickerDialog"
  const val TIME_PICKER_CONFIRM = "settings_timePickerConfirm"
  const val TIME_PICKER_CANCEL = "settings_timePickerCancel"
}

/** String resources of the Notifications section that tests check. */
object NotificationsSectionTexts {
  val TITLE = R.string.notifications_section_title
  val LOST_PET_NEAR_HOME = R.string.notifications_section_lost_pet_near_home
  val LOST_PET_NEAR_HOME_DETAIL = R.string.notifications_section_lost_pet_near_home_detail
  val NEW_SIGHTING_ON_MY_ALERT = R.string.notifications_section_new_sighting_on_my_alert
  val NEW_SIGHTING_ON_MY_ALERT_DETAIL =
      R.string.notifications_section_new_sighting_on_my_alert_detail
  val THANKS_RECEIVED = R.string.notifications_section_thanks_received
  val THANKS_RECEIVED_DETAIL = R.string.notifications_section_thanks_received_detail
  val QUIET_HOURS = R.string.notifications_section_quiet_hours
  val QUIET_HOURS_DETAIL = R.string.notifications_section_quiet_hours_detail
  val FROM = R.string.notifications_section_from
  val TO = R.string.notifications_section_to
  val START_TITLE = R.string.notifications_section_start_title
  val END_TITLE = R.string.notifications_section_end_title
  val OK = R.string.ok
  val CANCEL = R.string.cancel
}

/** What the Notifications section asks for; [SettingsScreen] passes the ViewModel's functions. */
data class NotificationsCallbacks(
    val onLostPetNearHomeChanged: (Boolean) -> Unit = {},
    val onNewSightingOnMyAlertChanged: (Boolean) -> Unit = {},
    val onThanksReceivedChanged: (Boolean) -> Unit = {},
    val onQuietHoursEnabledChanged: (Boolean) -> Unit = {},
    /** Minutes since midnight. */
    val onQuietHoursStartChanged: (Int) -> Unit = {},
    /** Minutes since midnight. */
    val onQuietHoursEndChanged: (Int) -> Unit = {},
)

/** Which bound of the quiet hours the time picker is changing. */
private enum class QuietHoursBound {
  START,
  END,
}

/**
 * "Notifications" section of Settings: one switch per type of notification, the quiet hours with
 * their times, and the errors. Stateless: every change goes to [callbacks], and the switches show
 * [state] once it is saved. The only local state is which time picker is open.
 */
@Composable
fun NotificationsSection(
    state: NotificationPreferencesUiState,
    callbacks: NotificationsCallbacks = NotificationsCallbacks(),
) {
  val colors = SpottedTheme.colors
  var picking by rememberSaveable { mutableStateOf<QuietHoursBound?>(null) }
  // Quiet hours turned off (e.g. from another device): forget the open picker, so turning them
  // back on does not reopen it by itself
  val quietHoursOn = state.preferences.quietHours != null
  LaunchedEffect(quietHoursOn) { if (!quietHoursOn) picking = null }

  Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().testTag(NotificationsSectionTestTags.SECTION),
  ) {
    Text(
        stringResource(NotificationsSectionTexts.TITLE),
        style = jakarta(11, 14f, FontWeight.SemiBold, colors.textLabel, spacing = 0.66f),
    )
    if (state.loadErrorMessage != null) {
      ErrorText(state.loadErrorMessage.asString(), NotificationsSectionTestTags.LOAD_ERROR)
      return@Column
    }
    val preferences = state.preferences
    // While loading, the switches show the defaults, disabled
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surface)) {
      SwitchRow(
          title = stringResource(NotificationsSectionTexts.LOST_PET_NEAR_HOME),
          detail = stringResource(NotificationsSectionTexts.LOST_PET_NEAR_HOME_DETAIL),
          checked = preferences.lostPetNearHome,
          enabled = state.canEdit,
          onChange = callbacks.onLostPetNearHomeChanged,
          testTag = NotificationsSectionTestTags.LOST_PET_NEAR_HOME,
      )
      RowDivider()
      SwitchRow(
          title = stringResource(NotificationsSectionTexts.NEW_SIGHTING_ON_MY_ALERT),
          detail = stringResource(NotificationsSectionTexts.NEW_SIGHTING_ON_MY_ALERT_DETAIL),
          checked = preferences.newSightingOnMyAlert,
          enabled = state.canEdit,
          onChange = callbacks.onNewSightingOnMyAlertChanged,
          testTag = NotificationsSectionTestTags.NEW_SIGHTING_ON_MY_ALERT,
      )
      RowDivider()
      SwitchRow(
          title = stringResource(NotificationsSectionTexts.THANKS_RECEIVED),
          detail = stringResource(NotificationsSectionTexts.THANKS_RECEIVED_DETAIL),
          checked = preferences.thanksReceived,
          enabled = state.canEdit,
          onChange = callbacks.onThanksReceivedChanged,
          testTag = NotificationsSectionTestTags.THANKS_RECEIVED,
      )
      RowDivider()
      SwitchRow(
          title = stringResource(NotificationsSectionTexts.QUIET_HOURS),
          detail = stringResource(NotificationsSectionTexts.QUIET_HOURS_DETAIL),
          checked = preferences.quietHours != null,
          enabled = state.canEdit,
          onChange = callbacks.onQuietHoursEnabledChanged,
          testTag = NotificationsSectionTestTags.QUIET_HOURS,
      )
      preferences.quietHours?.let { quietHours ->
        QuietHoursTimes(
            quietHours = quietHours,
            enabled = state.canEdit,
            errorMessage = state.quietHoursErrorMessage?.asString(),
            onPick = { picking = it },
        )
      }
    }
    state.saveErrorMessage?.let {
      ErrorText(it.asString(), NotificationsSectionTestTags.SAVE_ERROR)
    }
  }

  // Shown while a time is being picked, and only while the quiet hours are on
  val quietHours = state.preferences.quietHours
  val bound = picking
  if (bound != null && quietHours != null) {
    QuietHoursTimePicker(
        title =
            if (bound == QuietHoursBound.START)
                stringResource(NotificationsSectionTexts.START_TITLE)
            else stringResource(NotificationsSectionTexts.END_TITLE),
        initialMinute =
            if (bound == QuietHoursBound.START) quietHours.startMinute else quietHours.endMinute,
        onConfirm = { minute ->
          picking = null
          if (bound == QuietHoursBound.START) callbacks.onQuietHoursStartChanged(minute)
          else callbacks.onQuietHoursEndChanged(minute)
        },
        onCancel = { picking = null },
    )
  }
}

/** One type of notification: its name and detail, and a switch; the whole row is the target. */
@Composable
private fun SwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    testTag: String,
) {
  val colors = SpottedTheme.colors
  Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
          Modifier.fillMaxWidth()
              .heightIn(min = 64.dp)
              .toggleable(
                  value = checked,
                  enabled = enabled,
                  role = Role.Switch,
                  onValueChange = onChange,
              )
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .testTag(testTag),
  ) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = jakarta(15, 20f, FontWeight.SemiBold, colors.ink))
      Text(detail, style = jakarta(12, 16f, FontWeight.Medium, colors.textSecondary))
    }
    // onCheckedChange = null: the row handles the tap, so the switch and its label are one target
    Switch(
        checked = checked,
        onCheckedChange = null,
        enabled = enabled,
        colors =
            SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.blue,
                uncheckedThumbColor = colors.surface,
                uncheckedTrackColor = colors.buttonBorder,
                uncheckedBorderColor = colors.buttonBorder,
            ),
    )
  }
}

@Composable
private fun RowDivider() {
  HorizontalDivider(
      thickness = 1.dp,
      color = SpottedTheme.colors.inputBackground,
      modifier = Modifier.padding(horizontal = 16.dp),
  )
}

/** The "From" and "To" times of the quiet hours; tapping one opens its time picker. */
@Composable
private fun QuietHoursTimes(
    quietHours: QuietHours,
    enabled: Boolean,
    errorMessage: String?,
    onPick: (QuietHoursBound) -> Unit,
) {
  val colors = SpottedTheme.colors
  Column(
      Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TimeField(
          label = stringResource(NotificationsSectionTexts.FROM),
          minute = quietHours.startMinute,
          enabled = enabled,
          onClick = { onPick(QuietHoursBound.START) },
          testTag = NotificationsSectionTestTags.QUIET_HOURS_START,
          modifier = Modifier.weight(1f),
      )
      Text("→", style = jakarta(16, 20f, FontWeight.SemiBold, colors.textSecondary))
      TimeField(
          label = stringResource(NotificationsSectionTexts.TO),
          minute = quietHours.endMinute,
          enabled = enabled,
          onClick = { onPick(QuietHoursBound.END) },
          testTag = NotificationsSectionTestTags.QUIET_HOURS_END,
          modifier = Modifier.weight(1f),
      )
    }
    errorMessage?.let { ErrorText(it, NotificationsSectionTestTags.QUIET_HOURS_ERROR) }
  }
}

@Composable
private fun TimeField(
    label: String,
    minute: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
  val colors = SpottedTheme.colors
  Column(
      modifier
          .clip(RoundedCornerShape(12.dp))
          .background(colors.inputBackground)
          .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
          .padding(horizontal = 12.dp, vertical = 8.dp)
          .testTag(testTag),
      verticalArrangement = Arrangement.spacedBy(1.dp),
  ) {
    Text(label, style = jakarta(11, 14f, FontWeight.SemiBold, colors.textLabel, spacing = 0.3f))
    Text(formatMinute(minute), style = jakarta(19, 24f, FontWeight.ExtraBold, colors.ink))
  }
}

/** The Material 3 time picker in a dialog, 24 h; OK gives the time in minutes since midnight. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuietHoursTimePicker(
    title: String,
    initialMinute: Int,
    onConfirm: (Int) -> Unit,
    onCancel: () -> Unit,
) {
  val colors = SpottedTheme.colors
  val pickerState =
      rememberTimePickerState(
          initialHour = initialMinute / MINUTES_PER_HOUR,
          initialMinute = initialMinute % MINUTES_PER_HOUR,
          is24Hour = true,
      )
  AlertDialog(
      onDismissRequest = onCancel,
      containerColor = colors.surface,
      modifier = Modifier.testTag(NotificationsSectionTestTags.TIME_PICKER_DIALOG),
      title = { Text(title, style = jakarta(12, 16f, FontWeight.SemiBold, colors.textSecondary)) },
      text = {
        TimePicker(
            state = pickerState,
            colors =
                TimePickerDefaults.colors(
                    clockDialColor = colors.inputBackground,
                    selectorColor = colors.blue,
                    timeSelectorSelectedContainerColor = colors.blueTint,
                    timeSelectorSelectedContentColor = colors.blueText,
                    timeSelectorUnselectedContainerColor = colors.inputBackground,
                    timeSelectorUnselectedContentColor = colors.ink,
                ),
        )
      },
      confirmButton = {
        TextButton(
            onClick = { onConfirm(pickerState.hour * MINUTES_PER_HOUR + pickerState.minute) },
            modifier = Modifier.testTag(NotificationsSectionTestTags.TIME_PICKER_CONFIRM),
        ) {
          Text(
              stringResource(NotificationsSectionTexts.OK),
              style = jakarta(15, 20f, FontWeight.SemiBold, colors.blueText),
          )
        }
      },
      dismissButton = {
        TextButton(
            onClick = onCancel,
            modifier = Modifier.testTag(NotificationsSectionTestTags.TIME_PICKER_CANCEL),
        ) {
          Text(
              stringResource(NotificationsSectionTexts.CANCEL),
              style = jakarta(15, 20f, FontWeight.SemiBold, colors.blueText),
          )
        }
      },
  )
}

@Composable
private fun ErrorText(message: String, testTag: String) {
  Text(
      message,
      style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.error),
      modifier = Modifier.testTag(testTag),
  )
}

/** "22:00" for 1320: minutes since midnight as a 24 h time. */
internal fun formatMinute(minute: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR)

private const val MINUTES_PER_HOUR = 60
