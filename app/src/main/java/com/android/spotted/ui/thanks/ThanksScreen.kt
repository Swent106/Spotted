// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.thanks

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.spotted.R
import com.android.spotted.ui.components.AvatarKind
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.asString
import com.android.spotted.ui.home.PetPhoto
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Test tags used by UI tests to find the elements of [ThanksContent]. */
object ThanksScreenTestTags {
  const val SCREEN = "thanks_screen"
  const val BACK_BUTTON = "thanks_backButton"
  const val LOADING = "thanks_loading"
  const val LOAD_ERROR = "thanks_loadError"
  const val RETRY = "thanks_retry"
  const val EMPTY = "thanks_empty"
  const val SUBMIT_ERROR = "thanks_submitError"
  const val SEND = "thanks_send"
  const val SKIP = "thanks_skip"

  /** The chip of the helper [helperId]. */
  fun helper(helperId: String) = "thanks_helper_$helperId"
}

/**
 * "Thank your helpers" wired to [viewModel] (Figma "3 · My pet is lost", step after "My pet is
 * home"). Calls [onDone] on Back, on "Skip for now", and once every picked helper is thanked.
 */
@Composable
fun ThanksScreen(viewModel: ThanksViewModel, onDone: () -> Unit) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  LaunchedEffect(state.done) { if (state.done) onDone() }
  ThanksContent(
      state = state,
      onBack = onDone,
      onToggle = viewModel::toggle,
      onSend = viewModel::submit,
      onSkip = onDone,
      onRetry = viewModel::retry,
  )
}

/**
 * Stateless "Thank your helpers": the owner picks the people whose sightings they confirmed, then
 * sends them thanks, or skips. Every value comes from [state]; every tap goes through a callback.
 *
 * Helper names aren't shown (a user's profile is readable only by that user): each helper is shown
 * by the photo and the day of their latest confirmed sighting, the ones the owner just reviewed.
 */
@Composable
fun ThanksContent(
    state: ThanksUiState,
    onBack: () -> Unit = {},
    onToggle: (helperId: String) -> Unit = {},
    onSend: () -> Unit = {},
    onSkip: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
  val colors = SpottedTheme.colors
  Column(
      Modifier.fillMaxSize()
          .background(colors.screenBackground)
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 24.dp)
          .testTag(ThanksScreenTestTags.SCREEN)
  ) {
    SpottedTopBar(
        stringResource(R.string.thank_your_helpers),
        onBack,
        backTestTag = ThanksScreenTestTags.BACK_BUTTON,
        // No notification is sent for a thanks yet, so the screen doesn't promise one
        subtitle = stringResource(R.string.thanks_optional),
    )
    Column(
        Modifier.weight(1f)
            .fillMaxWidth()
            .padding(top = 14.dp)
            .verticalScroll(rememberScrollState())
    ) {
      when {
        state.isLoading ->
            Box(Modifier.fillMaxWidth().padding(top = 32.dp), Alignment.Center) {
              CircularProgressIndicator(
                  color = colors.blue,
                  modifier = Modifier.testTag(ThanksScreenTestTags.LOADING),
              )
            }
        state.loadErrorMessage != null -> LoadError(state.loadErrorMessage.asString(), onRetry)
        state.isEmpty ->
            Text(
                stringResource(R.string.thanks_empty),
                style = jakarta(14, 19f, 500, colors.textSecondary),
                modifier = Modifier.testTag(ThanksScreenTestTags.EMPTY),
            )
        else -> HelpersCard(state, onToggle)
      }
      state.submitErrorMessage?.let {
        Text(
            it.asString(),
            style = jakarta(13, 17f, 600, colors.error),
            modifier = Modifier.padding(top = 12.dp).testTag(ThanksScreenTestTags.SUBMIT_ERROR),
        )
      }
    }
    Actions(state, onSend, onSkip)
  }
}

@Composable
private fun LoadError(message: String, onRetry: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
        message,
        style = jakarta(14, 19f, 600, SpottedTheme.colors.error),
        modifier = Modifier.testTag(ThanksScreenTestTags.LOAD_ERROR),
    )
    TextButton(onClick = onRetry, modifier = Modifier.testTag(ThanksScreenTestTags.RETRY)) {
      Text(
          stringResource(R.string.link_tag_retry),
          style = jakarta(14, 18f, 600, SpottedTheme.colors.blue),
      )
    }
  }
}

/** White card (Figma "Card · Helpers"): one chip per helper and the hint below. */
@Composable
private fun HelpersCard(state: ThanksUiState, onToggle: (String) -> Unit) {
  val colors = SpottedTheme.colors
  Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(colors.surface)
              .padding(16.dp),
  ) {
    Text(
        stringResource(R.string.thanks_who_helped),
        style = jakarta(11, 14f, 700, colors.textLabel),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      state.helpers.forEach { helper ->
        HelperChip(helper, enabled = !state.isSubmitting, onClick = { onToggle(helper.helperId) })
      }
    }
    Text(
        stringResource(R.string.thanks_hint),
        style = jakarta(12, 15f, 500, colors.textSecondary),
    )
  }
}

/**
 * One helper: the photo of their latest confirmed sighting, its day and how many were confirmed.
 * Picked: blue border. Already thanked: marked as such, and can't be picked.
 */
@Composable
private fun HelperChip(helper: ThankableHelper, enabled: Boolean, onClick: () -> Unit) {
  val colors = SpottedTheme.colors
  val shape = RoundedCornerShape(50)
  val helperText = helperLabel(helper, LocalResources.current)
  val label =
      if (helper.thanked) stringResource(R.string.thanks_already_thanked, helperText)
      else helperText
  Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
          Modifier.clip(shape)
              .background(colors.blueTint)
              .border(
                  width = if (helper.selected) 2.dp else 1.dp,
                  color = if (helper.selected) colors.blue else colors.buttonBorder,
                  shape = shape,
              )
              .clickable(
                  enabled = enabled && !helper.thanked,
                  role = Role.Checkbox,
                  onClick = onClick,
              )
              .semantics { selected = helper.selected }
              .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
              .testTag(ThanksScreenTestTags.helper(helper.helperId)),
  ) {
    PetPhoto(
        url = helper.photoUrl,
        kind = AvatarKind.USER,
        modifier = Modifier.size(28.dp).clip(CircleShape),
    )
    Text(
        label,
        style = jakarta(13, 16f, 600, if (helper.thanked) colors.success else colors.blue),
    )
  }
}

/** "Send thanks (n)" and "Skip for now", always at the bottom. */
@Composable
private fun Actions(state: ThanksUiState, onSend: () -> Unit, onSkip: () -> Unit) {
  val colors = SpottedTheme.colors
  val toThank = state.helpers.count { it.selected && !it.thanked }
  Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
  ) {
    Button(
        onClick = onSend,
        enabled = state.canSubmit,
        colors = ButtonDefaults.buttonColors(containerColor = colors.blue),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(51.dp).testTag(ThanksScreenTestTags.SEND),
    ) {
      if (state.isSubmitting) {
        CircularProgressIndicator(
            color = colors.onAccent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp),
        )
      } else {
        Text(
            if (toThank > 0) stringResource(R.string.thanks_send_count, toThank)
            else stringResource(R.string.thanks_send),
            style = jakarta(16, 20f, 700, colors.onAccent, TextAlign.Center),
        )
      }
    }
    TextButton(
        onClick = onSkip,
        enabled = !state.isSubmitting,
        modifier = Modifier.testTag(ThanksScreenTestTags.SKIP),
    ) {
      Text(
          stringResource(R.string.skip_for_now),
          style = jakarta(14, 18f, 600, colors.textSecondary),
      )
    }
  }
}

/** "Seen 3 Dec · 2 sightings": the day of the helper's latest confirmed sighting, and the count. */
internal fun helperLabel(
    helper: ThankableHelper,
    resources: Resources,
    zone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault(),
): String {
  val day =
      SimpleDateFormat("d MMM", locale).apply { timeZone = zone }.format(Date(helper.seenAtMillis))
  return resources.getQuantityString(
      R.plurals.thanks_helper_seen,
      helper.confirmedSightings,
      day,
      helper.confirmedSightings,
  )
}

private val PREVIEW_STATE =
    ThanksUiState(
        isLoading = false,
        helpers =
            listOf(
                ThankableHelper("a", "s1", null, 1_764_800_000_000, 2, selected = true),
                ThankableHelper("b", "s2", null, 1_764_700_000_000, 1),
                ThankableHelper("c", "s3", null, 1_764_600_000_000, 1, thanked = true),
            ),
    )

@Preview
@Composable
private fun ThanksPreview() {
  SpottedTheme { ThanksContent(PREVIEW_STATE) }
}

@Preview
@Composable
private fun ThanksDarkPreview() {
  SpottedTheme(darkTheme = true) { ThanksContent(PREVIEW_STATE) }
}
