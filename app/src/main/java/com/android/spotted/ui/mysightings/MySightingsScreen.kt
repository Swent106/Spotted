// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.mysightings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.spotted.R
import com.android.spotted.ui.components.MessageCard
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.asString
import com.android.spotted.ui.home.PetPhoto
import com.android.spotted.ui.home.timeAgo
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/** Test tags used by UI tests to find the elements of [MySightingsContent]. */
object MySightingsTestTags {
  const val SCREEN = "mySightings_screen"
  const val BACK_BUTTON = "mySightings_backButton"
  const val LOADING = "mySightings_loading"
  const val EMPTY = "mySightings_empty"
  const val ERROR = "mySightings_error"
  const val LIST = "mySightings_list"

  fun row(sightingId: String) = "mySightings_row_$sightingId"
}

/**
 * "My sightings" wired to its [MySightingsViewModel] (Figma 13f to 13h). Tapping a sighting whose
 * alert is still open opens that alert through [onOpenAlert].
 *
 * @param now Current time, read when the list changes, for the "2 h ago" texts.
 */
@Composable
fun MySightingsScreen(
    viewModel: MySightingsViewModel = viewModel(factory = MySightingsViewModel.Factory),
    onBack: () -> Unit = {},
    onOpenAlert: (alertId: String) -> Unit = {},
    now: () -> Long = System::currentTimeMillis,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val nowMillis = remember(state.sightings) { now() }

  LaunchedEffect(state.destinationAlertId) {
    state.destinationAlertId?.let { alertId ->
      onOpenAlert(alertId)
      viewModel.onNavigated()
    }
  }

  MySightingsContent(state, nowMillis, onOpen = viewModel::open, onBack = onBack)
}

/** Stateless "My sightings": the user's sightings, newest first, and what each owner decided. */
@Composable
fun MySightingsContent(
    state: MySightingsUiState,
    nowMillis: Long,
    onOpen: (sightingId: String) -> Unit = {},
    onBack: () -> Unit = {},
) {
  Box(
      Modifier.fillMaxSize()
          .background(SpottedTheme.colors.screenBackground)
          .testTag(MySightingsTestTags.SCREEN)
  ) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
    ) {
      SpottedTopBar(
          title = stringResource(R.string.my_sightings_title),
          subtitle = stringResource(R.string.my_sightings_subtitle),
          onBack = onBack,
          backTestTag = MySightingsTestTags.BACK_BUTTON,
      )
      Box(Modifier.weight(1f)) { Body(state, nowMillis, onOpen) }
      Text(
          stringResource(R.string.my_sightings_privacy_note),
          style = jakarta(12, 16f, FontWeight.SemiBold, SpottedTheme.colors.textSecondary),
          modifier =
              Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(SpottedTheme.colors.blueTint)
                  .padding(horizontal = 14.dp, vertical = 12.dp),
      )
    }
  }
}

@Composable
private fun Body(state: MySightingsUiState, nowMillis: Long, onOpen: (String) -> Unit) {
  when {
    state.isLoading ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(Modifier.size(32.dp).testTag(MySightingsTestTags.LOADING))
        }
    // A failure after a list keeps it on screen, below the message
    state.errorMessage != null && state.sightings.isEmpty() ->
        MessageCard(
            icon = R.drawable.ic_wifi_off,
            iconColor = SpottedTheme.colors.error,
            iconBackground = SpottedTheme.colors.errorTint,
            title = state.errorMessage.asString(),
            text = stringResource(R.string.my_sightings_error_text),
            tag = MySightingsTestTags.ERROR,
        )
    state.isEmpty ->
        MessageCard(
            icon = R.drawable.ic_eye,
            iconColor = SpottedTheme.colors.blue,
            iconBackground = SpottedTheme.colors.blueTint,
            title = stringResource(R.string.my_sightings_empty_title),
            text = stringResource(R.string.my_sightings_empty_text),
            tag = MySightingsTestTags.EMPTY,
        )
    else ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          state.errorMessage?.let {
            Text(
                it.asString(),
                style = jakarta(14, 20f, FontWeight.SemiBold, SpottedTheme.colors.error),
                modifier = Modifier.testTag(MySightingsTestTags.ERROR),
            )
          }
          Text(
              stringResource(R.string.my_sightings_count, state.sightings.size),
              style =
                  jakarta(
                      11,
                      14f,
                      FontWeight.Bold,
                      SpottedTheme.colors.textSecondary,
                      spacing = 0.66f,
                  ),
          )
          LazyColumn(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth().testTag(MySightingsTestTags.LIST),
          ) {
            items(state.sightings, key = { it.id }) { row -> SightingRow(row, nowMillis, onOpen) }
          }
        }
  }
}

/**
 * Photo, pet name, "2 h ago · Carouge" and what the owner decided. Only open alerts can be opened.
 */
@Composable
private fun SightingRow(row: MySightingRow, nowMillis: Long, onOpen: (String) -> Unit) {
  Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(SpottedTheme.colors.surface)
              .then(
                  if (row.isAlertOpen) Modifier.clickable(role = Role.Button) { onOpen(row.id) }
                  else Modifier
              )
              .padding(12.dp)
              .testTag(MySightingsTestTags.row(row.id)),
  ) {
    PetPhoto(
        row.photoUrl,
        Modifier.size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SpottedTheme.colors.avatarBackground),
    )
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
          row.petName
              ?: stringResource(
                  if (row.alertId == null) R.string.my_sightings_no_alert
                  else R.string.my_sightings_alert_unavailable
              ),
          style = jakarta(15, 20f, FontWeight.Bold, SpottedTheme.colors.ink),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
      Text(
          stringResource(
              R.string.my_sightings_seen,
              timeAgo(row.seenAtMillis, nowMillis, LocalResources.current),
              row.place,
          ),
          style = jakarta(12, 16f, FontWeight.Medium, SpottedTheme.colors.textSecondary),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
      Text(
          outcomeText(row),
          style = jakarta(12, 16f, FontWeight.SemiBold, outcomeColor(row.outcome)),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
      )
    }
    if (row.isAlertOpen) {
      Icon(
          painterResource(R.drawable.ic_chevron_left),
          contentDescription = null,
          tint = SpottedTheme.colors.textSecondary,
          modifier = Modifier.size(20.dp).rotate(180f),
      )
    }
  }
}

@Composable
private fun outcomeText(row: MySightingRow): String {
  val pet = row.petName.orEmpty()
  return when (row.outcome) {
    SightingOutcome.STRAY -> stringResource(R.string.my_sightings_stray)
    SightingOutcome.UNAVAILABLE -> stringResource(R.string.my_sightings_unavailable)
    SightingOutcome.WAITING -> stringResource(R.string.my_sightings_waiting)
    SightingOutcome.CONFIRMED -> stringResource(R.string.my_sightings_confirmed, pet)
    SightingOutcome.HOME -> stringResource(R.string.my_sightings_home, pet)
    SightingOutcome.NOT_CHECKED -> stringResource(R.string.my_sightings_not_checked, pet)
    SightingOutcome.AFTER_FOUND -> stringResource(R.string.my_sightings_after_found, pet)
    SightingOutcome.NOT_YOUR_PET -> stringResource(R.string.my_sightings_not_their_pet, pet)
    SightingOutcome.HIDDEN -> stringResource(R.string.my_sightings_hidden)
  }
}

/** Blue while the owner hasn't checked, green once confirmed, grey otherwise (Figma 13f). */
@Composable
private fun outcomeColor(outcome: SightingOutcome) =
    when (outcome) {
      SightingOutcome.WAITING -> SpottedTheme.colors.blue
      SightingOutcome.CONFIRMED,
      SightingOutcome.HOME -> SpottedTheme.colors.success
      else -> SpottedTheme.colors.textSecondary
    }
