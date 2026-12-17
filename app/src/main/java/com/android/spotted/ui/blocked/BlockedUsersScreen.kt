// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.blocked

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.spotted.R
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.BlockedUser
import com.android.spotted.ui.components.MessageCard
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/** Test tags used by UI tests to find the elements of [BlockedUsersContent]. */
object BlockedUsersTestTags {
  const val SCREEN = "blockedUsers_screen"
  const val BACK_BUTTON = "blockedUsers_backButton"
  const val LOADING = "blockedUsers_loading"
  const val EMPTY = "blockedUsers_empty"
  const val LOAD_ERROR = "blockedUsers_loadError"
  const val UNBLOCK_ERROR = "blockedUsers_unblockError"
  const val LIST = "blockedUsers_list"
  const val CONFIRM_DIALOG = "blockedUsers_confirmDialog"
  const val CONFIRM_UNBLOCK = "blockedUsers_confirmUnblock"
  const val CANCEL_UNBLOCK = "blockedUsers_cancelUnblock"

  fun row(uid: String) = "blockedUsers_row_$uid"

  fun unblock(uid: String) = "blockedUsers_unblock_$uid"
}

/** "Blocked users" wired to its [BlockedUsersViewModel], opened from the profile and Settings. */
@Composable
fun BlockedUsersScreen(
    viewModel: BlockedUsersViewModel = viewModel(factory = BlockedUsersViewModel.Factory),
    onBack: () -> Unit = {},
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  BlockedUsersContent(
      state = state,
      onBack = onBack,
      onUnblock = viewModel::requestUnblock,
      onConfirmUnblock = viewModel::confirmUnblock,
      onCancelUnblock = viewModel::cancelUnblock,
  )
}

/**
 * Stateless "Blocked users": one row per blocked user, saying who they were when blocked, each with
 * an Unblock button that asks to confirm first.
 */
@Composable
fun BlockedUsersContent(
    state: BlockedUsersUiState,
    onBack: () -> Unit = {},
    onUnblock: (BlockedUser) -> Unit = {},
    onConfirmUnblock: () -> Unit = {},
    onCancelUnblock: () -> Unit = {},
) {
  Box(
      Modifier.fillMaxSize()
          .background(SpottedTheme.colors.screenBackground)
          .testTag(BlockedUsersTestTags.SCREEN)
  ) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
    ) {
      SpottedTopBar(
          title = stringResource(R.string.blocked_users_title),
          subtitle = stringResource(R.string.blocked_users_subtitle),
          onBack = onBack,
          backTestTag = BlockedUsersTestTags.BACK_BUTTON,
      )
      state.unblockErrorMessage?.let {
        ErrorText(stringResource(it), BlockedUsersTestTags.UNBLOCK_ERROR)
      }
      Box(Modifier.weight(1f)) { Body(state, onUnblock) }
    }
  }
  state.confirmingUnblock?.let { user ->
    UnblockDialog(label = user.label(), onConfirm = onConfirmUnblock, onCancel = onCancelUnblock)
  }
}

@Composable
private fun Body(state: BlockedUsersUiState, onUnblock: (BlockedUser) -> Unit) {
  when {
    state.isLoading ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(Modifier.size(32.dp).testTag(BlockedUsersTestTags.LOADING))
        }
    // A failure after a list keeps it on screen, below the message
    state.loadErrorMessage != null && state.users.isEmpty() ->
        MessageCard(
            icon = R.drawable.ic_wifi_off,
            iconColor = SpottedTheme.colors.error,
            iconBackground = SpottedTheme.colors.errorTint,
            title = stringResource(state.loadErrorMessage),
            text = stringResource(R.string.blocked_users_load_failed_text),
            tag = BlockedUsersTestTags.LOAD_ERROR,
        )
    state.isEmpty ->
        MessageCard(
            icon = R.drawable.ic_block,
            iconColor = SpottedTheme.colors.blue,
            iconBackground = SpottedTheme.colors.blueTint,
            title = stringResource(R.string.blocked_users_empty_title),
            text = stringResource(R.string.blocked_users_empty_text),
            tag = BlockedUsersTestTags.EMPTY,
        )
    else ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          state.loadErrorMessage?.let {
            ErrorText(stringResource(it), BlockedUsersTestTags.LOAD_ERROR)
          }
          LazyColumn(
              modifier = Modifier.fillMaxWidth().testTag(BlockedUsersTestTags.LIST),
              verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(state.users, key = { it.uid }) { user -> UserRow(user, onUnblock) }
          }
        }
  }
}

/** A blocked user: who they were when blocked, and a quiet Unblock button. */
@Composable
private fun UserRow(user: BlockedUser, onUnblock: (BlockedUser) -> Unit) {
  val colors = SpottedTheme.colors
  Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
          Modifier.fillMaxWidth()
              .heightIn(min = 64.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(colors.surface)
              .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
              .testTag(BlockedUsersTestTags.row(user.uid)),
  ) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(colors.errorTint),
        contentAlignment = Alignment.Center,
    ) {
      Icon(
          painterResource(R.drawable.ic_block),
          contentDescription = null,
          tint = colors.error,
          modifier = Modifier.size(20.dp),
      )
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(user.label(), style = jakarta(15, 20f, FontWeight.Bold, colors.ink))
      Text(
          stringResource(R.string.blocked_users_row_detail),
          style = jakarta(12, 16f, FontWeight.Medium, colors.textSecondary),
      )
    }
    TextButton(
        onClick = { onUnblock(user) },
        modifier = Modifier.testTag(BlockedUsersTestTags.unblock(user.uid)),
    ) {
      Text(
          stringResource(R.string.blocked_users_unblock),
          style = jakarta(14, 18f, FontWeight.SemiBold, colors.blueText),
      )
    }
  }
}

@Composable
private fun UnblockDialog(label: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
  val colors = SpottedTheme.colors
  AlertDialog(
      onDismissRequest = onCancel,
      containerColor = colors.surface,
      modifier = Modifier.testTag(BlockedUsersTestTags.CONFIRM_DIALOG),
      title = {
        Text(
            stringResource(R.string.blocked_users_confirm_title, label),
            style = jakarta(18, 24f, FontWeight.ExtraBold, colors.ink),
        )
      },
      text = {
        Text(
            stringResource(R.string.blocked_users_confirm_text),
            style = jakarta(14, 20f, FontWeight.Medium, colors.textSecondary),
        )
      },
      confirmButton = {
        TextButton(
            onClick = onConfirm,
            modifier = Modifier.testTag(BlockedUsersTestTags.CONFIRM_UNBLOCK),
        ) {
          Text(
              stringResource(R.string.blocked_users_unblock),
              style = jakarta(15, 20f, FontWeight.SemiBold, colors.blueText),
          )
        }
      },
      dismissButton = {
        TextButton(
            onClick = onCancel,
            modifier = Modifier.testTag(BlockedUsersTestTags.CANCEL_UNBLOCK),
        ) {
          Text(
              stringResource(R.string.cancel),
              style = jakarta(15, 20f, FontWeight.SemiBold, colors.textSecondary),
          )
        }
      },
  )
}

@Composable
private fun ErrorText(text: String, tag: String) {
  Text(
      text,
      style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.error),
      modifier = Modifier.testTag(tag),
  )
}

/**
 * Who [this] user was when blocked: "Helper on Milo's alert", "Milo's owner" or "Blocked person".
 */
@Composable
internal fun BlockedUser.label(): String {
  val context = context ?: return stringResource(R.string.blocked_users_unknown)
  return when (context.role) {
    BlockedRole.HELPER -> stringResource(R.string.blocked_users_helper, context.petName)
    BlockedRole.OWNER -> stringResource(R.string.blocked_users_owner, context.petName)
  }
}
