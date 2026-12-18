// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.android.spotted.R
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/** Test tags of the block and report actions and of their dialogs. */
object ModerationTestTags {
  const val BLOCK_DIALOG = "moderation_blockDialog"
  const val BLOCK_CONFIRM = "moderation_blockConfirm"
  const val BLOCK_CANCEL = "moderation_blockCancel"
  const val REPORT_DIALOG = "moderation_reportDialog"
  const val REPORT_SEND = "moderation_reportSend"
  const val REPORT_CANCEL = "moderation_reportCancel"

  /** The row of reasons in the Report dialog, one group of choices. */
  const val REASONS = "moderation_reasons"

  fun reason(reason: ReportReason) = "moderation_reason_${reason.name}"
}

/**
 * "Report" and "Block" as quiet text buttons (Figma 13b): Report in red, Block in grey. Once
 * [reported], Report says so and can't be tapped again.
 */
@Composable
fun ModerationActions(
    reported: Boolean,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    reportTestTag: String,
    blockTestTag: String,
    modifier: Modifier = Modifier,
) {
  val colors = SpottedTheme.colors
  Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    TextButton(
        onClick = onReport,
        enabled = !reported,
        modifier = Modifier.testTag(reportTestTag),
    ) {
      Text(
          stringResource(
              if (reported) R.string.moderation_reported else R.string.moderation_report
          ),
          style = jakarta(13, 17f, 700, if (reported) colors.textSecondary else colors.error),
      )
    }
    TextButton(onClick = onBlock, modifier = Modifier.testTag(blockTestTag)) {
      Text(
          stringResource(R.string.moderation_block),
          style = jakarta(13, 17f, 700, colors.textSecondary),
      )
    }
  }
}

/** Asks before blocking (Figma 13d): the blocked user's sightings and alerts are hidden. */
@Composable
fun BlockDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
  ModerationDialog(
      title = R.string.moderation_block_title,
      message = R.string.moderation_block_message,
      confirm = R.string.moderation_block_confirm,
      confirmEnabled = true,
      onConfirm = onConfirm,
      onDismiss = onDismiss,
      dialogTag = ModerationTestTags.BLOCK_DIALOG,
      confirmTag = ModerationTestTags.BLOCK_CONFIRM,
      cancelTag = ModerationTestTags.BLOCK_CANCEL,
  )
}

/**
 * Asks why the user is reported (Figma 13e): one [ReportReason] must be picked before the report
 * can be sent.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportDialog(onSend: (ReportReason) -> Unit, onDismiss: () -> Unit) {
  var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
  ModerationDialog(
      title = R.string.moderation_report_title,
      message = R.string.moderation_report_message,
      confirm = R.string.moderation_report_send,
      confirmEnabled = reason != null,
      onConfirm = { reason?.let(onSend) },
      onDismiss = onDismiss,
      dialogTag = ModerationTestTags.REPORT_DIALOG,
      confirmTag = ModerationTestTags.REPORT_SEND,
      cancelTag = ModerationTestTags.REPORT_CANCEL,
  ) {
    // One group of choices, so TalkBack reads the reasons together
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.selectableGroup().testTag(ModerationTestTags.REASONS),
    ) {
      ReportReason.entries.forEach { option ->
        ReasonChip(option, selected = option == reason, onClick = { reason = option })
      }
    }
  }
}

@Composable
private fun ReasonChip(reason: ReportReason, selected: Boolean, onClick: () -> Unit) {
  val colors = SpottedTheme.colors
  val shape = RoundedCornerShape(50)
  Text(
      stringResource(reason.labelRes()),
      style = jakarta(13, 17f, 600, if (selected) colors.blueText else colors.ink),
      modifier =
          Modifier.clip(shape)
              .background(if (selected) colors.blueTint else colors.inputBackground)
              // Picked: a blue border, like the helper chips of Thank your helpers
              .border(1.dp, if (selected) colors.blue else Color.Transparent, shape)
              .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
              .padding(horizontal = 12.dp, vertical = 7.dp)
              .testTag(ModerationTestTags.reason(reason)),
  )
}

@StringRes
private fun ReportReason.labelRes(): Int =
    when (this) {
      ReportReason.FAKE_SIGHTING -> R.string.moderation_reason_fake_sighting
      ReportReason.SPAM -> R.string.moderation_reason_spam
      ReportReason.INAPPROPRIATE -> R.string.moderation_reason_inappropriate
      ReportReason.OTHER -> R.string.moderation_reason_other
    }

/** The card both dialogs share: title, message, optional content, a red button and Cancel. */
@Composable
private fun ModerationDialog(
    @StringRes title: Int,
    @StringRes message: Int,
    @StringRes confirm: Int,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dialogTag: String,
    confirmTag: String,
    cancelTag: String,
    content: @Composable () -> Unit = {},
) {
  val colors = SpottedTheme.colors
  Dialog(onDismissRequest = onDismiss) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surface)
                .padding(20.dp)
                .testTag(dialogTag),
    ) {
      Text(stringResource(title), style = jakarta(20, 25f, 700, colors.ink))
      Text(stringResource(message), style = jakarta(14, 19f, 500, colors.textSecondary))
      content()
      Button(
          onClick = onConfirm,
          enabled = confirmEnabled,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = colors.error),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag(confirmTag),
      ) {
        Text(stringResource(confirm), style = jakarta(15, 19f, 700, colors.onAccent))
      }
      Button(
          onClick = onDismiss,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = colors.inputBackground),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag(cancelTag),
      ) {
        Text(stringResource(R.string.moderation_cancel), style = jakarta(15, 19f, 700, colors.ink))
      }
    }
  }
}
