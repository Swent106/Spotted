// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of GitHub Copilot.
package com.android.spotted.ui.alertdetail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.ui.components.BlockDialog
import com.android.spotted.ui.components.DefaultAvatar
import com.android.spotted.ui.components.FullScreenPhotos
import com.android.spotted.ui.components.LikelyAreaLegend
import com.android.spotted.ui.components.ModerationActions
import com.android.spotted.ui.components.NumberPin
import com.android.spotted.ui.components.OfflineReason
import com.android.spotted.ui.components.ReportDialog
import com.android.spotted.ui.components.RequestLocationPermissionOnce
import com.android.spotted.ui.components.SpottedBackButton
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.ageLabel
import com.android.spotted.ui.components.avatarKind
import com.android.spotted.ui.components.labelRes
import com.android.spotted.ui.components.shareText
import com.android.spotted.ui.home.timeAgo
import com.android.spotted.ui.theme.SpottedIllustration
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import com.android.spotted.ui.vote.VoteUiState
import com.android.spotted.ui.vote.VoteViewModel
import java.util.Locale

object AlertDetailTestTags {
  const val SCREEN = "alertDetail_screen"
  const val LOADING = "alertDetail_loading"
  const val ERROR = "alertDetail_error"
  const val NOT_FOUND = "alertDetail_notFound"
  /** "Go back" under "This alert is no longer available" (Figma 07d). */
  const val NOT_FOUND_BACK = "alertDetail_notFoundBack"
  /** The thumbnail of the pet's first photo, which opens them all full screen. */
  const val PHOTO = "alertDetail_photo"
  /** The number of photos on the thumbnail, only with several. */
  const val PHOTO_COUNT = "alertDetail_photoCount"
  const val PHOTO_PLACEHOLDER = "alertDetail_photoPlaceholder"
  const val NAME = "alertDetail_name"
  /** The line under the name: "Cat · 3 years · Male · Large". */
  const val SPECIES = "alertDetail_species"
  const val LOST_AT = "alertDetail_lostAt"
  const val LOSS_SUMMARY = "alertDetail_lossSummary"
  const val MAP = "alertDetail_map"
  /** The button over the map that opens the last seen place in the phone's maps app. */
  const val OPEN_MAP = "alertDetail_openMap"
  const val LIKELY_AREA_LEGEND = "alertDetail_likelyAreaLegend"
  /** "Most likely still inside the marked area, based on 3 sightings." */
  const val LIKELY_AREA_TEXT = "alertDetail_likelyAreaText"
  const val DISTANCE = "alertDetail_distance"
  const val ALLERGIES = "alertDetail_allergies"
  const val ALLERGY_PREFIX = "alertDetail_allergy_"
  const val BEHAVIORS = "alertDetail_behaviors"
  const val BEHAVIOR_PREFIX = "alertDetail_behavior_"
  const val FOUND_MESSAGE = "alertDetail_foundMessage"
  const val REPORT_SIGHTING = "alertDetail_reportSighting"
  const val BACK = "alertDetail_back"
  const val SHARE = "alertDetail_share"
  const val SIGHTINGS = "alertDetail_sightings"
  const val NO_SIGHTINGS = "alertDetail_noSightings"
  const val SIGHTINGS_ERROR = "alertDetail_sightingsError"
  /** Why voting is disabled while offline, shown once above the sightings. */
  const val OFFLINE_REASON = "alertDetail_offlineReason"
  /** "Report" and "Block" for the owner of someone else's alert. */
  const val REPORT_OWNER = "alertDetail_reportOwner"
  const val BLOCK_OWNER = "alertDetail_blockOwner"
  /** A block or report that failed. */
  const val MODERATION_ERROR = "alertDetail_moderationError"

  fun sighting(id: String) = "alertDetail_sighting_$id"

  /** The sighting's number, the same as on its pin. */
  fun sightingNumber(id: String) = "alertDetail_sightingNumber_$id"

  /** "20 min ago · Ouchy, Lausanne". */
  fun sightingPlace(id: String) = "alertDetail_sightingPlace_$id"

  /** "New" or "Confirmed", when the user can't flag the sighting. */
  fun sightingStatus(id: String) = "alertDetail_sightingStatus_$id"

  fun vote(id: String) = "alertDetail_vote_$id"

  fun flagged(id: String) = "alertDetail_flagged_$id"

  fun voteError(id: String) = "alertDetail_voteError_$id"
}

/**
 * Alert detail wired to [viewModel]. Each sighting gets its own [VoteViewModel], made by
 * [voteViewModel], which decides whether the user may flag it as false.
 */
@Composable
fun AlertDetailScreen(
    viewModel: AlertDetailViewModel,
    alertId: String,
    onReportSighting: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    voteViewModel: @Composable (sightingId: String) -> VoteViewModel = { sightingId ->
      viewModel(key = "vote_$sightingId", factory = VoteViewModel.Factory(sightingId, alertId))
    },
) {
  LaunchedEffect(alertId) { viewModel.loadAlert(alertId) }
  // Once granted, reload so the distance is measured from the GPS instead of the home area
  RequestLocationPermissionOnce { viewModel.loadAlert(alertId) }
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current
  // The owner reviews their own sightings in My alert: no vote, so no VoteViewModel either
  val voteViewModels =
      if (state.isOwnAlert) emptyMap()
      else state.sightings.associate { it.id to key(it.id) { voteViewModel(it.id) } }
  val voteStates = voteViewModels.mapValues { (_, vm) -> vm.uiState.collectAsState().value }
  // Their alerts are hidden from now on: nothing left to show. Say it worked, as My alert does
  val ownerBlockedText = stringResource(R.string.moderation_owner_blocked)
  LaunchedEffect(state.ownerBlocked) {
    if (state.ownerBlocked) {
      Toast.makeText(context, ownerBlockedText, Toast.LENGTH_SHORT).show()
      onBack()
    }
  }
  // "Reported. Thank you.": shown once, then cleared
  LaunchedEffect(state.moderationMessage) {
    state.moderationMessage?.let {
      Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
      viewModel.clearModerationMessage()
    }
  }
  AlertDetailContent(
      state = state,
      onReportSighting = onReportSighting,
      modifier = modifier,
      onBack = onBack,
      onBlockOwner = viewModel::blockOwner,
      onReportOwner = viewModel::reportOwner,
      // The system share sheet, launched from the View
      onShare = { alert -> viewModel.prepareShare(alert).onSuccess(context::shareText) },
      voteStates = voteStates,
      onVote = { sightingId -> voteViewModels[sightingId]?.vote() },
      // The phone's maps app, launched from the View
      onOpenLocation = context::openInMaps,
  )
}

/**
 * Stateless alert detail (Figma 07): the map on top, then a sheet with the pet and its latest
 * sightings, and "Report a sighting" and "Share" pinned at the bottom.
 *
 * @param voteStates the vote state of each sighting of [state], by sighting ID.
 * @param onVote flags the sighting with the given ID as false.
 * @param onBlockOwner blocks the alert's owner, once the user confirmed.
 * @param onReportOwner reports the alert's owner, for the reason the user picked.
 */
@Composable
fun AlertDetailContent(
    state: AlertDetailUiState,
    onReportSighting: () -> Unit = {},
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onShare: (Alert) -> Unit = {},
    voteStates: Map<String, VoteUiState> = emptyMap(),
    onVote: (sightingId: String) -> Unit = {},
    onOpenLocation: (Location) -> Unit = {},
    onBlockOwner: () -> Unit = {},
    onReportOwner: (ReportReason) -> Unit = {},
) {
  var askBlock by rememberSaveable { mutableStateOf(false) }
  var askReport by rememberSaveable { mutableStateOf(false) }
  if (askBlock) {
    BlockDialog(
        onConfirm = {
          askBlock = false
          onBlockOwner()
        },
        onDismiss = { askBlock = false },
    )
  }
  if (askReport) {
    ReportDialog(
        onSend = { reason ->
          askReport = false
          onReportOwner(reason)
        },
        onDismiss = { askReport = false },
    )
  }
  when {
    state.isLoading || (state.alert == null && !state.notFound && state.errorMessage == null) ->
        StatusMessage(onBack, modifier) {
          CircularProgressIndicator(modifier = Modifier.testTag(AlertDetailTestTags.LOADING))
        }
    state.errorMessage != null ->
        StatusMessage(onBack, modifier) {
          Text(
              text = state.errorMessage,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.padding(24.dp).testTag(AlertDetailTestTags.ERROR),
          )
        }
    state.notFound -> NoLongerAvailable(onBack, modifier)
    state.alert != null ->
        AlertDetails(
            state = state,
            alert = state.alert,
            onReportSighting = onReportSighting,
            onBack = onBack,
            onShare = { onShare(state.alert) },
            onOpenLocation = { onOpenLocation(state.alert.lastKnownLocation) },
            modifier = modifier,
            sightings = {
              LatestSightings(
                  sightings = state.sightings,
                  numbers = state.sightingNumbers,
                  places = state.sightingPlaces,
                  errorMessage = state.sightingsErrorMessage,
                  // Their own alert, e.g. opened from a link they shared: they dismiss in My alert
                  voteStates = if (state.isOwnAlert) emptyMap() else voteStates,
                  onVote = onVote,
              )
            },
            moderation = {
              if (state.canModerate) {
                state.moderationErrorMessage?.let {
                  Text(
                      it,
                      style = jakarta(13, 18f, 600, SpottedTheme.colors.error),
                      modifier = Modifier.testTag(AlertDetailTestTags.MODERATION_ERROR),
                  )
                }
                ModerationActions(
                    reported = state.isReported,
                    onReport = { askReport = true },
                    onBlock = { askBlock = true },
                    reportTestTag = AlertDetailTestTags.REPORT_OWNER,
                    blockTestTag = AlertDetailTestTags.BLOCK_OWNER,
                )
              }
            },
        )
  }
}

/**
 * A loading or error message, centred, with the back button where the map puts it, so the user can
 * always leave the screen.
 */
@Composable
private fun StatusMessage(
    onBack: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
  Box(
      modifier = modifier.fillMaxSize().testTag(AlertDetailTestTags.SCREEN),
      contentAlignment = Alignment.Center,
  ) {
    content()
    SpottedBackButton(
        onClick = onBack,
        testTag = AlertDetailTestTags.BACK,
        modifier = Modifier.align(Alignment.TopStart).padding(horizontal = 20.dp, vertical = 48.dp),
    )
  }
}

/**
 * Figma 07d: the alert was deleted, e.g. opened from an old shared link. "Go back" returns to where
 * the user came from, like the back button.
 */
@Composable
private fun NoLongerAvailable(onBack: () -> Unit, modifier: Modifier) {
  Column(
      modifier =
          modifier
              .fillMaxSize()
              .background(SpottedTheme.colors.screenBackground)
              .padding(horizontal = 20.dp, vertical = 48.dp)
              .testTag(AlertDetailTestTags.SCREEN),
      verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SpottedTopBar(
        title = stringResource(R.string.alert_detail_title),
        onBack = onBack,
        backTestTag = AlertDetailTestTags.BACK,
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SpottedTheme.colors.surface)
                .padding(24.dp),
    ) {
      Box(
          Modifier.size(64.dp).clip(CircleShape).background(SpottedTheme.colors.blueTint),
          contentAlignment = Alignment.Center,
      ) {
        Icon(
            painterResource(R.drawable.ic_bell),
            contentDescription = null,
            tint = SpottedTheme.colors.blue,
            modifier = Modifier.size(28.dp),
        )
      }
      Text(
          stringResource(R.string.alert_detail_unavailable),
          style = jakarta(18, 24f, 700, SpottedTheme.colors.ink),
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag(AlertDetailTestTags.NOT_FOUND),
      )
      Text(
          stringResource(R.string.alert_detail_unavailable_detail),
          style = jakarta(13, 18f, 500, SpottedTheme.colors.textSecondary),
          textAlign = TextAlign.Center,
      )
    }
    Spacer(Modifier.weight(1f))
    Button(
        onClick = onBack,
        modifier =
            Modifier.fillMaxWidth().height(48.dp).testTag(AlertDetailTestTags.NOT_FOUND_BACK),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.blueTint),
    ) {
      Text(
          stringResource(R.string.alert_detail_go_back),
          style = jakarta(14, 18f, 600, SpottedTheme.colors.blueText),
      )
    }
  }
}

/**
 * The map on top, and the sheet over its bottom edge; in landscape, side by side. Only the sheet
 * scrolls: the map pans.
 */
@Composable
private fun AlertDetails(
    state: AlertDetailUiState,
    alert: Alert,
    onReportSighting: () -> Unit,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onOpenLocation: () -> Unit,
    modifier: Modifier = Modifier,
    sightings: @Composable () -> Unit = {},
    moderation: @Composable () -> Unit = {},
) {
  BoxWithConstraints(
      modifier =
          modifier
              .fillMaxSize()
              .background(SpottedTheme.colors.screenBackground)
              .testTag(AlertDetailTestTags.SCREEN),
  ) {
    if (maxWidth > maxHeight) {
      // Landscape: the map on the left and the sheet on the right, both full height, so the
      // sheet keeps room for the pet (52 % of a short screen would leave it a few lines)
      val mapWidth = maxWidth * MAP_WIDTH_FRACTION
      MapHeader(state, alert, onBack, onOpenLocation, Modifier.width(mapWidth).fillMaxHeight())
      DetailsSheet(
          state,
          alert,
          onReportSighting,
          onShare,
          sightings,
          moderation,
          Modifier.align(Alignment.CenterEnd)
              .width(maxWidth - mapWidth)
              .fillMaxHeight()
              .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)),
      )
    } else {
      val mapHeight = maxHeight * MAP_HEIGHT_FRACTION
      MapHeader(state, alert, onBack, onOpenLocation, Modifier.fillMaxWidth().height(mapHeight))
      DetailsSheet(
          state,
          alert,
          onReportSighting,
          onShare,
          sightings,
          moderation,
          Modifier.align(Alignment.BottomCenter)
              .fillMaxWidth()
              .height(maxHeight - mapHeight + SHEET_OVERLAP)
              .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
      )
    }
  }
}

/**
 * The sheet beside or under the map: the pet, the sightings, the warnings and [moderation] (Report
 * and Block) scroll, the actions stay pinned at the bottom.
 */
@Composable
private fun DetailsSheet(
    state: AlertDetailUiState,
    alert: Alert,
    onReportSighting: () -> Unit,
    onShare: () -> Unit,
    sightings: @Composable () -> Unit,
    moderation: @Composable () -> Unit,
    modifier: Modifier,
) {
  Column(modifier = modifier.background(SpottedTheme.colors.surface)) {
    Column(
        modifier =
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (alert.status == AlertStatus.CLOSED) {
        Text(
            text = stringResource(R.string.alert_detail_found_message, alert.petName),
            style = jakarta(16, 22f, 700, SpottedTheme.colors.blueText),
            modifier = Modifier.testTag(AlertDetailTestTags.FOUND_MESSAGE),
        )
      }
      PetSummary(alert, state.ageYears, state.distanceText, state.placeName)
      if (state.likelyArea != null) {
        Text(
            likelyAreaExplanation(state.confirmedSightingCount),
            style = jakarta(13, 18f, 500, SpottedTheme.colors.textSecondary),
            modifier = Modifier.testTag(AlertDetailTestTags.LIKELY_AREA_TEXT),
        )
      }
      sightings()
      PetWarnings(alert)
      moderation()
    }
    BottomActions(
        canReportSighting = state.canReportSighting,
        onReportSighting = onReportSighting,
        onShare = onShare,
    )
    state.shareErrorMessage?.let { message ->
      Text(
          text = message,
          color = SpottedTheme.colors.error,
          modifier =
              Modifier.fillMaxWidth()
                  .padding(horizontal = 20.dp, vertical = 8.dp)
                  .testTag(AlertDetailTestTags.ERROR),
      )
    }
  }
}

/** The map, with the back button, the "open in maps" button and the likely area's legend. */
@Composable
private fun MapHeader(
    state: AlertDetailUiState,
    alert: Alert,
    onBack: () -> Unit,
    onOpenLocation: () -> Unit,
    modifier: Modifier,
) {
  Box(modifier = modifier.background(SpottedTheme.colors.mapBackground)) {
    // The Android map view can't be drawn in Studio previews
    if (!LocalInspectionMode.current) {
      AlertDetailMap(
          lastSeen = alert.lastKnownLocation,
          sightings = state.sightings,
          numbers = state.sightingNumbers,
          likelyArea = state.likelyArea,
          petPhotoUrl = alert.petPhotoUrl,
          modifier = Modifier.fillMaxSize().testTag(AlertDetailTestTags.MAP),
      )
    }
    SpottedBackButton(
        onClick = onBack,
        testTag = AlertDetailTestTags.BACK,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 48.dp),
    )
    // Named for TalkBack, which has no text to read on an icon
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.align(Alignment.TopEnd)
                .padding(horizontal = 16.dp, vertical = 48.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(SpottedTheme.colors.surface)
                .semantics { contentDescription = OPEN_MAP_DESCRIPTION }
                .clickable(
                    onClickLabel = stringResource(R.string.alert_detail_open_in_maps),
                    role = Role.Button,
                    onClick = onOpenLocation,
                )
                .testTag(AlertDetailTestTags.OPEN_MAP),
    ) {
      Icon(
          painterResource(R.drawable.ic_open_in_full),
          contentDescription = null,
          tint = SpottedTheme.colors.ink,
          modifier = Modifier.size(20.dp),
      )
    }
    state.likelyArea?.let { area ->
      LikelyAreaLegend(
          radiusMeters = area.radiusMeters,
          testTag = AlertDetailTestTags.LIKELY_AREA_LEGEND,
          modifier =
              Modifier.align(Alignment.BottomStart)
                  .padding(start = 18.dp, bottom = SHEET_OVERLAP + 10.dp),
      )
    }
  }
}

/** The pet's photo, name and details, then when and where it was lost (Figma 07). */
@Composable
private fun PetSummary(
    alert: Alert,
    ageYears: Int?,
    distanceText: String?,
    placeName: String?,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      PetThumbnail(alert)
      Spacer(Modifier.width(12.dp))
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            alert.petName,
            style = jakarta(22, 27f, 700, SpottedTheme.colors.ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(AlertDetailTestTags.NAME),
        )
        Text(
            petDetailsLine(alert.petSpecies, ageYears, alert.petSex, alert.petSize),
            style = jakarta(13, 17f, 500, SpottedTheme.colors.textSecondary),
            modifier = Modifier.testTag(AlertDetailTestTags.SPECIES),
        )
      }
    }
    Text(
        // The place's name once it is known, e.g. "Ouchy, Lausanne"; until then, the coordinates
        "Lost ${timeAgo(alert.lostAtMillis, System.currentTimeMillis())} · " +
            (placeName ?: locationCoordinates(alert.lastKnownLocation)),
        style = jakarta(12, 17f, 600, SpottedTheme.colors.error),
        modifier = Modifier.testTag(AlertDetailTestTags.LOST_AT),
    )
    if (distanceText != null) {
      Text(
          distanceText,
          style = jakarta(12, 17f, 600, SpottedTheme.colors.textSecondary),
          modifier = Modifier.testTag(AlertDetailTestTags.DISTANCE),
      )
    }
    LossSummaryChips(alert.lossCause, alert.lossEnvironment)
  }
}

/** "Cat · 3 years · Male · Large": the species, then only the details that are known. */
@Composable
private fun petDetailsLine(species: Species, ageYears: Int?, sex: Sex, size: PetSize): String =
    listOfNotNull(
            species.displayName(),
            ageYears?.let { ageLabel(it) },
            sex.labelRes()?.let { stringResource(it) },
            size.labelRes()?.let { stringResource(it) },
        )
        .joinToString(" · ")

/**
 * The pet's first photo, with the number of photos when there are several; tapping it opens them
 * full screen, to swipe through (#564). Without a photo, the species' illustration.
 */
@Composable
private fun PetThumbnail(alert: Alert) {
  val photoUrls = alert.petPhotoUrls
  Box(Modifier.size(50.dp).clip(RoundedCornerShape(12.dp))) {
    // The species' illustration, under the photo while it loads, and alone without one (#546)
    DefaultAvatar(
        kind = alert.petSpecies.avatarKind(),
        illustrationFraction = 0.6f,
        modifier =
            Modifier.fillMaxSize()
                .then(
                    if (photoUrls.isEmpty()) Modifier.testTag(AlertDetailTestTags.PHOTO_PLACEHOLDER)
                    else Modifier
                ),
    )
    if (photoUrls.isNotEmpty()) {
      // The photos open full screen: a UI toggle only, kept across a rotation
      var showPhotos by rememberSaveable { mutableStateOf(false) }
      val descriptions =
          photoUrls.indices.map { page ->
            if (photoUrls.size == 1) stringResource(R.string.alert_detail_photo, alert.petName)
            else
                stringResource(
                    R.string.alert_detail_photo_position,
                    alert.petName,
                    page + 1,
                    photoUrls.size,
                )
          }
      AsyncImage(
          model = photoUrls.first(),
          contentDescription = descriptions.first(),
          contentScale = ContentScale.Crop,
          modifier =
              Modifier.fillMaxSize()
                  .clickable(onClickLabel = stringResource(R.string.alert_detail_open_photo)) {
                    showPhotos = true
                  }
                  .testTag(AlertDetailTestTags.PHOTO),
      )
      if (photoUrls.size > 1) {
        Text(
            "${photoUrls.size}",
            style = jakarta(10, 12f, 700, SpottedTheme.colors.onAccent),
            modifier =
                Modifier.align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(50.dp))
                    // Dark behind the number, so it stays readable on a light photo
                    .background(SpottedIllustration.cameraBackground.copy(alpha = 0.6f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
                    .testTag(AlertDetailTestTags.PHOTO_COUNT),
        )
      }
      if (showPhotos) FullScreenPhotos(photoUrls, descriptions) { showPhotos = false }
    }
  }
}

/** The sentence under the pet, for an area based on [confirmedSightings] confirmed sightings. */
@Composable
internal fun likelyAreaExplanation(confirmedSightings: Int): String =
    pluralStringResource(R.plurals.alert_detail_likely_area, confirmedSightings, confirmedSightings)

@Composable
private fun PetWarnings(alert: Alert) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
        "IF YOU FIND ${alert.petName.uppercase()}",
        style = jakarta(11, 14f, 600, SpottedTheme.colors.textSecondary),
    )
    alert.petBehaviors
        .sortedBy { it.displayName() }
        .forEachIndexed { index, behavior ->
          WarningCard(
              title = behavior.displayName(),
              detail = behavior.warningDetail(),
              warning = true,
              valueTag = "${AlertDetailTestTags.BEHAVIOR_PREFIX}$index",
          )
        }
    if (alert.petBehaviors.isEmpty()) {
      Text("None listed", style = jakarta(11, 15f, 500, SpottedTheme.colors.textSecondary))
    }
    alert.petAllergies.forEachIndexed { index, allergy ->
      WarningCard(
          title = "Allergic to",
          detail = "Please don't give this pet food containing ${allergy.lowercase()}.",
          warning = false,
          emphasis = allergy.replaceFirstChar(Char::titlecase),
          valueTag = "${AlertDetailTestTags.ALLERGY_PREFIX}$index",
      )
    }
    if (alert.petAllergies.isEmpty()) {
      Text("None listed", style = jakarta(11, 15f, 500, SpottedTheme.colors.textSecondary))
    }
  }
}

@Composable
private fun WarningCard(
    title: String,
    detail: String,
    warning: Boolean,
    emphasis: String? = null,
    valueTag: String? = null,
    modifier: Modifier = Modifier,
) {
  Row(
      modifier =
          modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(
                  if (warning) SpottedTheme.colors.warningTint else SpottedTheme.colors.errorTint
              )
              .padding(horizontal = 13.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
        modifier = Modifier.size(30.dp).clip(CircleShape).background(SpottedTheme.colors.surface),
        contentAlignment = Alignment.Center,
    ) {
      Text(
          if (warning) "!" else "⊘",
          style =
              jakarta(
                  17,
                  20f,
                  700,
                  if (warning) SpottedTheme.colors.warning else SpottedTheme.colors.error,
              ),
      )
    }
    Spacer(Modifier.width(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style =
                jakarta(
                    13,
                    17f,
                    700,
                    if (warning) SpottedTheme.colors.warning else SpottedTheme.colors.error,
                ),
            modifier =
                if (emphasis == null && valueTag != null) Modifier.testTag(valueTag) else Modifier,
        )
        if (emphasis != null) {
          Spacer(Modifier.width(3.dp))
          Text(
              emphasis,
              style =
                  jakarta(
                      13,
                      17f,
                      700,
                      if (warning) SpottedTheme.colors.warning else SpottedTheme.colors.error,
                  ),
              modifier = valueTag?.let(Modifier::testTag) ?: Modifier,
          )
        }
      }
      Text(
          detail,
          style = jakarta(11, 15f, 500, SpottedTheme.colors.textSecondary),
      )
    }
  }
}

/**
 * Opens [location] in the phone's maps app (Google Maps or another one), with a pin on it. Does
 * nothing if no app can open it.
 */
private fun Context.openInMaps(location: Location) {
  val coordinates = "${location.latitude},${location.longitude}"
  try {
    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coordinates?q=$coordinates")))
  } catch (e: ActivityNotFoundException) {
    // No maps app on this phone: the place stays shown on the map
  }
}

/** What TalkBack reads for the button that opens the last seen place in the maps app. */
internal const val OPEN_MAP_DESCRIPTION = "Open the last seen place in your maps app"

/** Share of the screen's height taken by the map (Figma 07: 470 of 844). */
private const val MAP_HEIGHT_FRACTION = 0.52f
/** In landscape, the map's share of the width: the sheet gets the rest, full height. */
private const val MAP_WIDTH_FRACTION = 0.45f

/** How far the sheet covers the bottom of the map, under its rounded corners. */
private val SHEET_OVERLAP = 24.dp

/**
 * The actions pinned at the bottom (Figma 07): "Report a sighting" while the alert is open and not
 * the user's own, and "Share", which stays once the pet is found.
 */
@Composable
private fun BottomActions(
    canReportSighting: Boolean,
    onReportSighting: () -> Unit,
    onShare: () -> Unit,
) {
  Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
          Modifier.fillMaxWidth()
              .background(SpottedTheme.colors.surface)
              .padding(horizontal = 20.dp, vertical = 12.dp),
  ) {
    if (canReportSighting) {
      Button(
          onClick = onReportSighting,
          modifier = Modifier.weight(1f).height(48.dp).testTag(AlertDetailTestTags.REPORT_SIGHTING),
          shape = RoundedCornerShape(13.dp),
          colors = ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.blue),
      ) {
        Text(
            stringResource(R.string.alert_detail_report_sighting),
            style = jakarta(14, 18f, 700, SpottedTheme.colors.onAccent),
        )
      }
    }
    // Same look as "Share" on My alert
    Button(
        onClick = onShare,
        modifier =
            (if (canReportSighting) Modifier else Modifier.weight(1f))
                .height(48.dp)
                .testTag(AlertDetailTestTags.SHARE),
        shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.inputBackground),
    ) {
      Text(
          stringResource(R.string.share),
          style = jakarta(14, 18f, 700, SpottedTheme.colors.ink),
      )
    }
  }
}

/**
 * "Latest sightings", newest first (Figma 07 and 07b): the number of each sighting (the same as on
 * its pin), when and where it was seen, then "⚑ This looks false" when the user may flag it, "✓
 * Flagged" once they did, else "New" or "Confirmed".
 */
@Composable
private fun LatestSightings(
    sightings: List<Sighting>,
    numbers: Map<String, Int>,
    places: Map<String, String>,
    errorMessage: String?,
    voteStates: Map<String, VoteUiState>,
    onVote: (sightingId: String) -> Unit,
) {
  Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().testTag(AlertDetailTestTags.SIGHTINGS),
  ) {
    Text(
        stringResource(R.string.alert_detail_latest_sightings),
        style = jakarta(12, 16f, 700, SpottedTheme.colors.textLabel),
    )
    when {
      errorMessage != null ->
          Text(
              errorMessage,
              style = jakarta(13, 18f, 500, SpottedTheme.colors.error),
              modifier = Modifier.testTag(AlertDetailTestTags.SIGHTINGS_ERROR),
          )
      sightings.isEmpty() ->
          Text(
              "No sightings yet.",
              style = jakarta(13, 18f, 500, SpottedTheme.colors.textSecondary),
              modifier = Modifier.testTag(AlertDetailTestTags.NO_SIGHTINGS),
          )
    }
    // Shown once rather than on every sighting: they all need the connection
    voteStates.values
        .firstOrNull { it.isBlockedOffline }
        ?.offlineReason
        ?.let { OfflineReason(stringResource(it), AlertDetailTestTags.OFFLINE_REASON) }
    sightings.forEach { sighting ->
      val vote = voteStates[sighting.id]
      // Until the place is named, or if it can't be, the coordinates
      val place = places[sighting.id] ?: locationCoordinates(sighting.location)
      SightingVoteRow(numbers[sighting.id], sighting, place, vote) { onVote(sighting.id) }
      // E.g. the rules refused the vote: the user must know it was not counted
      vote?.errorMessage?.let {
        Text(
            it,
            style = jakarta(12, 16f, 600, SpottedTheme.colors.error),
            modifier = Modifier.testTag(AlertDetailTestTags.voteError(sighting.id)),
        )
      }
    }
  }
}

@Composable
private fun SightingVoteRow(
    number: Int?,
    sighting: Sighting,
    place: String,
    vote: VoteUiState?,
    onVote: () -> Unit,
) {
  Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(SpottedTheme.colors.inputBackground)
              .padding(12.dp)
              .testTag(AlertDetailTestTags.sighting(sighting.id)),
  ) {
    // Same look as the sighting's pin on the map, and as on My alert
    number?.let { NumberPin(it, AlertDetailTestTags.sightingNumber(sighting.id)) }
    Spacer(Modifier.width(12.dp))
    Text(
        "${timeAgo(sighting.seenAtMillis, System.currentTimeMillis())} · $place",
        style = jakarta(13, 17f, 700, SpottedTheme.colors.ink),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).testTag(AlertDetailTestTags.sightingPlace(sighting.id)),
    )
    val canVote = vote?.canVote == true
    // Offline, the button stays in place, disabled: the offline reason above says why
    val blockedOffline = vote?.isBlockedOffline == true
    if (canVote || blockedOffline || vote?.alreadyVoted == true) {
      val color = if (canVote) SpottedTheme.colors.error else SpottedTheme.colors.textSecondary
      Text(
          if (canVote || blockedOffline) "⚑ This looks false" else "✓ Flagged",
          style = jakarta(12, 16f, 700, color),
          modifier =
              Modifier.padding(start = 8.dp)
                  .clip(RoundedCornerShape(100.dp))
                  .background(color.copy(alpha = 0.12f))
                  .clickable(enabled = canVote, onClick = onVote)
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag(
                      if (canVote || blockedOffline) AlertDetailTestTags.vote(sighting.id)
                      else AlertDetailTestTags.flagged(sighting.id)
                  ),
      )
    } else {
      val confirmed = sighting.status == SightingStatus.CONFIRMED
      val color = if (confirmed) SpottedTheme.colors.success else SpottedTheme.colors.blueText
      Text(
          stringResource(
              if (confirmed) R.string.alert_detail_sighting_confirmed
              else R.string.alert_detail_sighting_new
          ),
          style = jakarta(11, 14f, 700, color),
          modifier =
              Modifier.padding(start = 8.dp)
                  .clip(RoundedCornerShape(100.dp))
                  .background(color.copy(alpha = 0.12f))
                  .padding(horizontal = 10.dp, vertical = 5.dp)
                  .testTag(AlertDetailTestTags.sightingStatus(sighting.id)),
      )
    }
  }
}

private fun locationCoordinates(location: Location) =
    "%.4f, %.4f".format(Locale.US, location.latitude, location.longitude)

private fun Species.displayName() =
    when (this) {
      Species.DOG -> "Dog"
      Species.CAT -> "Cat"
      Species.OTHER -> "Other"
    }

private fun Behavior.displayName() =
    when (this) {
      Behavior.STRESSED_IN_CROWDS -> "Stressed in crowds"
      Behavior.DOESNT_LIKE_BEING_TOUCHED -> "Doesn't like being touched"
      Behavior.REACTIVE_TO_OTHER_ANIMALS -> "Reactive to other animals"
      Behavior.FEARFUL_OF_STRANGERS -> "Fearful of strangers"
    }

private fun Behavior.warningDetail() =
    when (this) {
      Behavior.STRESSED_IN_CROWDS -> "Approach calmly and give them room."
      Behavior.DOESNT_LIKE_BEING_TOUCHED -> "Please don't try to pet or pick them up."
      Behavior.REACTIVE_TO_OTHER_ANIMALS -> "Keep some distance from other animals."
      Behavior.FEARFUL_OF_STRANGERS -> "Crouch, call their name softly, don't grab them."
    }

@Preview(showBackground = true, name = "Alert detail", widthDp = 390, heightDp = 844)
@Composable
private fun AlertDetailScreenPreview() {
  SpottedTheme {
    AlertDetailContent(
        state =
            AlertDetailUiState(
                alert =
                    Alert(
                        id = "preview-alert",
                        petId = "preview-pet",
                        ownerId = "preview-owner",
                        lastKnownLocation = Location(46.5197, 6.6323),
                        lostAtMillis = 1_700_000_000_000L,
                        petName = "Luna",
                        petSpecies = Species.CAT,
                        petAllergies = listOf("Chicken", "Dairy"),
                        petBehaviors =
                            setOf(
                                Behavior.FEARFUL_OF_STRANGERS,
                                Behavior.DOESNT_LIKE_BEING_TOUCHED,
                            ),
                    ),
                ageYears = 3,
                likelyArea = LikelyArea(Location(46.5197, 6.6323), 400.0),
            ),
    )
  }
}

/** Figma 07b: one sighting to flag, one already flagged; light and dark. */
@Preview(showBackground = true, name = "Alert detail · vote")
@Preview(showBackground = true, name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AlertDetailVotePreview() {
  val recent = Sighting("recent", "marc", Location(46.52, 6.633), 0L, Species.CAT)
  SpottedTheme {
    AlertDetailContent(
        state =
            AlertDetailUiState(
                alert =
                    Alert(
                        "a",
                        "p",
                        "o",
                        Location(46.52, 6.632),
                        0L,
                        petName = "Milo",
                        petSpecies = Species.CAT,
                    ),
                sightings = listOf(recent, recent.copy(id = "older")),
            ),
        voteStates =
            mapOf(
                "recent" to VoteUiState(canVote = true, isLoading = false),
                "older" to VoteUiState(alreadyVoted = true, isLoading = false),
            ),
    )
  }
}

/** Figma 07d: the alert was deleted; light and dark. */
@Preview(showBackground = true, name = "Alert detail · deleted")
@Preview(showBackground = true, name = "deleted · dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AlertDetailNotFoundPreview() {
  SpottedTheme { AlertDetailContent(state = AlertDetailUiState(notFound = true)) }
}
