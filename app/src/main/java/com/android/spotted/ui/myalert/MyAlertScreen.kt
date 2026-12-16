// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.myalert

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.alertShareText
import com.android.spotted.model.moderation.ReportReason
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.sighting.compassLabel
import com.android.spotted.model.trust.TrustLevel
import com.android.spotted.ui.components.BlockDialog
import com.android.spotted.ui.components.LikelyAreaLegend
import com.android.spotted.ui.components.ModerationActions
import com.android.spotted.ui.components.NumberPin
import com.android.spotted.ui.components.OfflineReason
import com.android.spotted.ui.components.ReportDialog
import com.android.spotted.ui.components.SpottedBackButton
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.rememberMapView
import com.android.spotted.ui.components.shareText
import com.android.spotted.ui.components.showLikelyArea
import com.android.spotted.ui.components.sightingPin
import com.android.spotted.ui.home.timeAgo
import com.android.spotted.ui.map.loadPhotoPin
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import java.util.Locale
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/** Test tags used by UI tests to find the elements of the My alert screen. */
object MyAlertScreenTestTags {
  const val SCREEN = "myAlertScreen"
  const val BACK_BUTTON = "myAlertBackButton"
  const val MAP = "myAlertMap"
  const val LOADING = "myAlertLoading"
  const val ERROR = "myAlertError"
  const val NO_SIGHTINGS = "myAlertNoSightings"
  const val DETAILS_PREFIX = "myAlertDetails_"
  const val LIKELY_AREA = "myAlertLikelyArea"
  const val SIGHTING_PREFIX = "myAlertSighting_"
  const val STATUS_PREFIX = "myAlertStatus_"
  const val CONFIRM_PREFIX = "myAlertConfirm_"
  const val DISMISS_PREFIX = "myAlertDismiss_"
  const val PET_HOME_BUTTON = "myAlertPetHomeButton"
  const val SHARE_BUTTON = "myAlertShareButton"
  const val PET_HOME_DIALOG = "myAlertPetHomeDialog"
  const val PET_HOME_CONFIRM = "myAlertPetHomeConfirm"
  const val PET_HOME_CANCEL = "myAlertPetHomeCancel"
  const val HIDDEN_SECTION = "myAlertHiddenSection"
  const val HIDDEN_PREFIX = "myAlertHidden_"
  const val RESTORE_PREFIX = "myAlertRestore_"
  const val REPORT_PREFIX = "myAlertReport_"
  const val BLOCK_PREFIX = "myAlertBlock_"
  /** A block or report that failed. */
  const val MODERATION_ERROR = "myAlertModerationError"
  /** Why "It's my pet" and "Restore" are disabled while offline. */
  const val OFFLINE_REASON = "myAlert_offlineReason"
  /** The full-screen "pet is home" celebration. */
  const val FOUND_SCREEN = "myAlertFoundScreen"
  const val FOUND_CONFETTI = "myAlertFoundConfetti"
  const val FOUND_PHOTO = "myAlertFoundPhoto"
  const val FOUND_CHIP = "myAlertFoundChip"
  const val FOUND_TITLE = "myAlertFoundTitle"
  const val FOUND_MESSAGE = "myAlertFoundMessage"
  const val FOUND_THANK_HELPERS = "myAlertFoundThankHelpers"
  const val FOUND_HOW_FOUND = "myAlertFoundHowFound"
  const val FOUND_SKIP = "myAlertFoundSkip"

  fun sighting(id: String) = "$SIGHTING_PREFIX$id"

  fun details(id: String) = "$DETAILS_PREFIX$id"

  fun status(id: String) = "$STATUS_PREFIX$id"

  fun confirm(id: String) = "$CONFIRM_PREFIX$id"

  fun dismiss(id: String) = "$DISMISS_PREFIX$id"

  fun hidden(id: String) = "$HIDDEN_PREFIX$id"

  fun restore(id: String) = "$RESTORE_PREFIX$id"

  fun report(id: String) = "$REPORT_PREFIX$id"

  fun block(id: String) = "$BLOCK_PREFIX$id"
}

/**
 * A sighting drawn on the map, with the number it has in the list below and, when known, the
 * heading the pet took (an arrow on the pin).
 */
data class SightingMarker(
    val number: Int,
    val location: Location,
    val headingDegrees: Int? = null,
)

/**
 * "My alert" wired to [viewModel]: shows [MyAlertContent] with its state and sends the owner's
 * actions to the ViewModel. Calls [onBack] on Back, and once the alert is closed ("My pet is
 * home"), since there is nothing left to review. Calls [onThankHelpers] from "Thank your helpers"
 * on the "My pet is home" screen.
 */
@Composable
fun MyAlertScreen(
    viewModel: MyAlertViewModel,
    onBack: () -> Unit,
    onMarkFound: () -> Unit = viewModel::markFound,
    reloadAfterFound: Boolean = false,
    /** Called once [reloadAfterFound] was handled, so the caller can clear it. */
    onReloadAfterFoundHandled: () -> Unit = {},
    onThankHelpers: () -> Unit = {},
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  LaunchedEffect(reloadAfterFound) {
    if (reloadAfterFound) {
      viewModel.reloadAfterFound()
      onReloadAfterFoundHandled()
    }
  }
  LaunchedEffect(state.isClosed, state.showFoundNextSteps) {
    if (state.isClosed && !state.showFoundNextSteps) onBack()
  }
  // "Blocked." or "Reported.": shown once, then cleared
  LaunchedEffect(state.moderationMessage) {
    state.moderationMessage?.let {
      Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
      viewModel.clearModerationMessage()
    }
  }
  MyAlertContent(
      state = state,
      onBack = onBack,
      onConfirm = viewModel::confirm,
      onDismiss = viewModel::dismiss,
      onRestore = viewModel::restore,
      onBlock = viewModel::blockReporter,
      onReport = viewModel::reportReporter,
      onMarkFound = onMarkFound,
      onThankHelpers = onThankHelpers,
      onSkipFoundNextSteps = onBack,
      // The system share sheet, launched from the View
      onShare = {
        state.alert?.let { alertShareText(it, state.placeName).onSuccess(context::shareText) }
      },
  )
}

/**
 * Stateless "My alert" screen (Figma "02 · Lost pet · prediction map"): the owner sees the
 * sightings of their alert on a map with the likely area, reviews each one, and closes the alert
 * when the pet is home. Every value comes from [state]; every tap goes through a callback.
 *
 * @param map Draws the map. The real one is an OpenStreetMap view; UI tests pass a placeholder.
 */
@Composable
fun MyAlertContent(
    state: MyAlertUiState,
    onBack: () -> Unit = {},
    onConfirm: (sightingId: String) -> Unit = {},
    onDismiss: (sightingId: String) -> Unit = {},
    onRestore: (sightingId: String) -> Unit = {},
    /** Blocks the reporter of the sighting, once the owner confirmed. */
    onBlock: (sightingId: String) -> Unit = {},
    /** Reports the reporter of the sighting, for the reason the owner picked. */
    onReport: (sightingId: String, reason: ReportReason) -> Unit = { _, _ -> },
    onMarkFound: () -> Unit = {},
    onThankHelpers: () -> Unit = {},
    onHowFound: () -> Unit = {},
    onSkipFoundNextSteps: () -> Unit = {},
    onShare: () -> Unit = {},
    map:
        @Composable
        (
            markers: List<SightingMarker>,
            likelyArea: LikelyArea?,
            center: Location,
            Modifier,
        ) -> Unit =
        { markers, likelyArea, center, modifier ->
          MyAlertMap(markers, likelyArea, center, modifier, state.alert?.petPhotoUrl)
        },
) {
  var askPetHome by rememberSaveable { mutableStateOf(false) }
  // The sighting whose reporter the owner is about to block or report, while its dialog is open
  var blockSightingId by rememberSaveable { mutableStateOf<String?>(null) }
  var reportSightingId by rememberSaveable { mutableStateOf<String?>(null) }
  val closedAlert = state.alert
  // The pet is home: the celebration replaces the whole screen until the owner moves on
  if (state.showFoundNextSteps && closedAlert != null) {
    PetHomeCelebrationContent(
        petName = closedAlert.petName,
        photoUrl = closedAlert.petPhotoUrl,
        species = closedAlert.petSpecies,
        sex = closedAlert.petSex,
        helperCount = state.helperCount,
        onThankHelpers = onThankHelpers,
        onHowFound = onHowFound,
        onSkip = onSkipFoundNextSteps,
    )
    return
  }
  // Numbers follow the list (newest first), so a number means the same sighting on the map
  val numbers =
      state.sightings.withIndex().associate { (index, sighting) -> sighting.id to index + 1 }
  val alert = state.alert

  // Nothing to draw a map for yet: the back button and the spinner or the error alone
  if (state.isLoading || alert == null) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(SpottedTheme.colors.screenBackground)
                .padding(16.dp)
                .testTag(MyAlertScreenTestTags.SCREEN),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SpottedTopBar("My alert", onBack, backTestTag = MyAlertScreenTestTags.BACK_BUTTON)
      if (state.isLoading) {
        CircularProgressIndicator(Modifier.size(32.dp).testTag(MyAlertScreenTestTags.LOADING))
      } else {
        state.errorMessage?.let { ErrorMessage(it) }
      }
    }
  } else {
    // Figma "20e · My alert": the map fills the top, the sheet slides over its bottom edge
    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(SpottedTheme.colors.screenBackground)
                .verticalScroll(rememberScrollState())
                .testTag(MyAlertScreenTestTags.SCREEN)
    ) {
      Box(Modifier.fillMaxWidth().height(MAP_HEIGHT)) {
        map(
            state.mapSightings.map {
              SightingMarker(numbers.getValue(it.id), it.location, it.headingDegrees)
            },
            state.likelyArea,
            state.likelyArea?.center
                ?: state.mapSightings.firstOrNull()?.location
                ?: alert.lastKnownLocation,
            Modifier.fillMaxSize()
                .background(SpottedTheme.colors.mapBackground)
                .testTag(MyAlertScreenTestTags.MAP),
        )
        SpottedBackButton(
            onClick = onBack,
            testTag = MyAlertScreenTestTags.BACK_BUTTON,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 52.dp),
        )
        state.likelyArea?.let {
          LikelyAreaLegend(
              radiusMeters = it.radiusMeters,
              testTag = MyAlertScreenTestTags.LIKELY_AREA,
              modifier = Modifier.align(Alignment.BottomStart).padding(18.dp, 0.dp, 0.dp, 46.dp),
          )
        }
      }
      Column(
          modifier =
              Modifier.offset(y = -SHEET_OVERLAP)
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                  .background(SpottedTheme.colors.surface)
                  .padding(horizontal = 20.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
            Modifier.size(42.dp, 4.dp)
                .clip(CircleShape)
                .background(SpottedTheme.colors.textSecondary.copy(alpha = 0.3f))
        )
        PetHeader(alert, state.sightings.size, state.nowMillis)
        // An error with a loaded alert comes from a failed action (confirm, dismiss, pet is home):
        // it is shown above the list, so the owner keeps what they were looking at and can retry
        state.errorMessage?.let { ErrorMessage(it) }
        state.offlineReason?.let {
          OfflineReason(stringResource(it), MyAlertScreenTestTags.OFFLINE_REASON)
        }
        state.moderationErrorMessage?.let {
          Text(
              it,
              style = jakarta(14, 20f, 600, SpottedTheme.colors.error),
              modifier = Modifier.testTag(MyAlertScreenTestTags.MODERATION_ERROR),
          )
        }

        Text("LATEST SIGHTINGS", style = jakarta(11, 14f, 700, SpottedTheme.colors.textLabel))
        if (state.sightings.isEmpty()) {
          Text(
              "No sightings yet. You'll see them here as soon as someone reports one.",
              style = jakarta(13, 18f, 500, SpottedTheme.colors.textSecondary),
              modifier = Modifier.testTag(MyAlertScreenTestTags.NO_SIGHTINGS),
          )
        }
        state.latestSightings.forEach { sighting ->
          SightingRow(
              number = numbers.getValue(sighting.id),
              sighting = sighting,
              title = state.sightingTitle(sighting),
              trustLevel = state.reporterTrustLevels[sighting.reporterId],
              canConfirm = state.canConfirmOrRestore,
              onConfirm = { onConfirm(sighting.id) },
              onDismiss = { onDismiss(sighting.id) },
              moderation =
                  if (state.canModerate(sighting)) {
                    {
                      ModerationActions(
                          reported = sighting.id in state.reportedSightingIds,
                          onReport = { reportSightingId = sighting.id },
                          onBlock = { blockSightingId = sighting.id },
                          reportTestTag = MyAlertScreenTestTags.report(sighting.id),
                          blockTestTag = MyAlertScreenTestTags.block(sighting.id),
                      )
                    }
                  } else null,
          )
        }

        // Figma "20e · My alert · Hidden sightings, restore": flagged false by the votes
        if (state.hiddenSightings.isNotEmpty()) {
          Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.testTag(MyAlertScreenTestTags.HIDDEN_SECTION),
          ) {
            Text(
                "HIDDEN · ${state.hiddenSightings.size}",
                style = jakarta(11, 14f, 700, SpottedTheme.colors.textLabel),
            )
            state.hiddenSightings.forEach { sighting ->
              HiddenSightingRow(
                  number = numbers.getValue(sighting.id),
                  sighting = sighting,
                  title = state.sightingTitle(sighting),
                  trustLevel = state.reporterTrustLevels[sighting.reporterId],
                  voteCount = state.hiddenVoteCounts[sighting.id],
                  canRestore = state.canConfirmOrRestore,
                  onRestore = { onRestore(sighting.id) },
              )
            }
          }
        }

        // Figma "20 · My alert": "My pet is home", then "Share" on the same line
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
              onClick = { askPetHome = true },
              enabled = state.canMarkFound,
              colors = ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.blue),
              shape = RoundedCornerShape(16.dp),
              modifier =
                  Modifier.weight(1f).height(56.dp).testTag(MyAlertScreenTestTags.PET_HOME_BUTTON),
          ) {
            Text("My pet is home", style = jakarta(16, 20f, 700, SpottedTheme.colors.onAccent))
          }
          Button(
              onClick = onShare,
              colors =
                  ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.inputBackground),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.height(56.dp).testTag(MyAlertScreenTestTags.SHARE_BUTTON),
          ) {
            Text("Share", style = jakarta(16, 20f, 700, SpottedTheme.colors.ink))
          }
        }
      }
    }
  }

  if (askPetHome) {
    val petName = state.alert?.petName ?: "Your pet"
    AlertDialog(
        onDismissRequest = { askPetHome = false },
        title = {
          Text(
              "Is $petName home?",
              style = jakarta(22, 28f, 700, SpottedTheme.colors.ink),
              modifier = Modifier.fillMaxWidth(),
          )
        },
        text = {
          Text(
              "We'll close the alert and tell the people helping that $petName was found. You can't reopen it.",
              style = jakarta(14, 20f, 500, SpottedTheme.colors.textSecondary),
              modifier = Modifier.fillMaxWidth(),
          )
        },
        confirmButton = {
          TextButton(
              onClick = {
                askPetHome = false
                onMarkFound()
              },
              modifier = Modifier.testTag(MyAlertScreenTestTags.PET_HOME_CONFIRM),
          ) {
            Text("Yes, $petName is home")
          }
        },
        dismissButton = {
          TextButton(
              onClick = { askPetHome = false },
              modifier = Modifier.testTag(MyAlertScreenTestTags.PET_HOME_CANCEL),
          ) {
            Text("Not yet")
          }
        },
        modifier = Modifier.testTag(MyAlertScreenTestTags.PET_HOME_DIALOG),
    )
  }

  blockSightingId?.let { sightingId ->
    BlockDialog(
        onConfirm = {
          blockSightingId = null
          onBlock(sightingId)
        },
        onDismiss = { blockSightingId = null },
    )
  }
  reportSightingId?.let { sightingId ->
    ReportDialog(
        onSend = { reason ->
          reportSightingId = null
          onReport(sightingId, reason)
        },
        onDismiss = { reportSightingId = null },
    )
  }
}

/** The screen's error, alone when the alert couldn't be loaded, else above it. */
@Composable
private fun ErrorMessage(message: String) {
  Text(
      message,
      style = jakarta(14, 20f, 600, SpottedTheme.colors.error),
      modifier = Modifier.testTag(MyAlertScreenTestTags.ERROR),
  )
}

/**
 * One sighting card (Figma "20e"): number, photo, "20 min ago · Rue de Veyrier", reporter trust,
 * details, heading and status, the review buttons while it waits for the owner, then [moderation]
 * (Report and Block) when its reporter can be moderated.
 */
@Composable
private fun SightingRow(
    number: Int,
    sighting: Sighting,
    title: String,
    trustLevel: TrustLevel?,
    canConfirm: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    moderation: (@Composable () -> Unit)? = null,
) {
  val dismissed = sighting.status == SightingStatus.DISMISSED
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(SpottedTheme.colors.inputBackground)
              .padding(12.dp)
              // Dismissed sightings stay in the list, greyed out
              .alpha(if (dismissed) DISMISSED_ALPHA else 1f)
              .testTag(MyAlertScreenTestTags.sighting(sighting.id)),
      verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      NumberPin(number)
      sighting.photoUrl?.let { url ->
        Spacer(Modifier.width(8.dp))
        AsyncImage(
            model = url,
            contentDescription = "Photo of sighting $number",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
        )
      }
      Spacer(Modifier.width(8.dp))
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = jakarta(13, 17f, 700, SpottedTheme.colors.ink))
        trustLevel?.let { TrustBadge(it) }
        SightingDetails(sighting)
      }
      sighting.headingDegrees?.let { DirectionChip(sighting.id, it) }
      Spacer(Modifier.width(6.dp))
      StatusChip(sighting)
    }
    if (sighting.status == SightingStatus.PENDING) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onConfirm,
            enabled = canConfirm,
            colors = ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.blue),
            modifier = Modifier.weight(1f).testTag(MyAlertScreenTestTags.confirm(sighting.id)),
        ) {
          Text("It's my pet")
        }
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).testTag(MyAlertScreenTestTags.dismiss(sighting.id)),
        ) {
          Text("Not my pet")
        }
      }
    }
    moderation?.invoke()
  }
}

/**
 * A sighting hidden by the votes: greyed, with how many users flagged it, and "Restore", which puts
 * it back in the owner's review queue.
 */
@Composable
private fun HiddenSightingRow(
    number: Int,
    sighting: Sighting,
    title: String,
    trustLevel: TrustLevel?,
    voteCount: Int?,
    canRestore: Boolean,
    onRestore: () -> Unit,
) {
  Row(
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(SpottedTheme.colors.inputBackground)
              .padding(12.dp)
              .testTag(MyAlertScreenTestTags.hidden(sighting.id)),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
        Modifier.weight(1f).alpha(DISMISSED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
      NumberPin(number)
      Spacer(Modifier.width(8.dp))
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = jakarta(13, 17f, 700, SpottedTheme.colors.ink))
        trustLevel?.let { TrustBadge(it) }
        Text(
            "Flagged as false" +
                // Unknown offline: the offline reason above says why the count is missing
                (voteCount?.let { " by $it ${if (it == 1) "person" else "people"}" } ?: ""),
            style = jakarta(12, 16f, 500, SpottedTheme.colors.textSecondary),
        )
      }
    }
    Spacer(Modifier.width(8.dp))
    Text(
        "Restore",
        style =
            jakarta(
                11,
                14f,
                700,
                if (canRestore) SpottedTheme.colors.blueText else SpottedTheme.colors.textSecondary,
            ),
        modifier =
            Modifier.clip(CircleShape)
                .background(SpottedTheme.colors.blue.copy(alpha = 0.12f))
                .clickable(enabled = canRestore, onClick = onRestore)
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .testTag(MyAlertScreenTestTags.restore(sighting.id)),
    )
  }
}

/** "↗ NE": where the pet went, the arrow turned to [heading]. */
@Composable
private fun DirectionChip(sightingId: String, heading: Int) {
  Row(
      modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
              .background(SpottedTheme.colors.blue.copy(alpha = 0.1f))
              .padding(horizontal = 6.dp, vertical = 4.dp)
              .testTag("alertDetail_sightingDirection_$sightingId"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Text(
        "↑",
        modifier = Modifier.graphicsLayer { rotationZ = heading.toFloat() },
        style = jakarta(12, 14f, 700, SpottedTheme.colors.blueText),
    )
    Text(compassLabel(heading), style = jakarta(11, 14f, 700, SpottedTheme.colors.blueText))
  }
}

/** The lost pet at the top of the sheet: photo, name, "Your alert · lost 2 h ago · 3 sightings". */
@Composable
private fun PetHeader(alert: Alert, sightingCount: Int, nowMillis: Long) {
  Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    AsyncImage(
        model = alert.petPhotoUrl,
        contentDescription = "Photo of ${alert.petName}",
        contentScale = ContentScale.Crop,
        modifier =
            Modifier.size(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SpottedTheme.colors.avatarBackground),
    )
    Column {
      Text(alert.petName, style = jakarta(21, 27f, 800, SpottedTheme.colors.ink))
      Text(
          "Your alert · lost ${timeAgo(alert.lostAtMillis, nowMillis)} · $sightingCount " +
              if (sightingCount == 1) "sighting" else "sightings",
          style = jakarta(13, 17f, 500, SpottedTheme.colors.textSecondary),
      )
    }
  }
}

/**
 * A star badge for a trusted reporter. As in the Figma, a New or Low reporter has no badge, so
 * "New" on a card is only the sighting's status.
 */
@Composable
private fun TrustBadge(level: TrustLevel) {
  val label =
      when (level) {
        TrustLevel.NEW,
        TrustLevel.LOW -> return
        TrustLevel.TRUSTED -> "Trusted"
        TrustLevel.VERY_TRUSTED -> "Very trusted"
      }

  Row(
      modifier =
          Modifier.clip(CircleShape)
              .background(SpottedTheme.colors.badgeEarned)
              .padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag("myalert_trustBadge"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text("★", style = jakarta(14, 18f, 700, SpottedTheme.colors.blueText))
    Text(label, style = jakarta(12, 16f, 700, SpottedTheme.colors.blueText))
  }
}

/** What the helper saw, on one line: "Walking · Injured · Park"; an injury stands out in red. */
@Composable
private fun SightingDetails(sighting: Sighting) {
  val conditions = sighting.conditions.takeIf { it.isNotEmpty() }?.displayNames()
  val parts =
      listOfNotNull(
          sighting.activities.takeIf { it.isNotEmpty() }?.displayNames(),
          conditions,
          sighting.reactions.takeIf { it.isNotEmpty() }?.displayNames(),
          sighting.placeType.takeIf { it != PlaceType.UNKNOWN }?.displayName(),
          sighting.collar.takeIf { it != CollarStatus.UNKNOWN }?.displayName(),
      )
  if (parts.isEmpty()) return
  val injured = sighting.conditions.any(AnimalCondition::isInjury)
  val error = SpottedTheme.colors.error
  Text(
      buildAnnotatedString {
        parts.forEachIndexed { index, part ->
          if (index > 0) append(" · ")
          if (injured && part == conditions) {
            withStyle(SpanStyle(color = error, fontWeight = FontWeight.Bold)) { append(part) }
          } else {
            append(part)
          }
        }
      },
      style = jakarta(12, 16f, 500, SpottedTheme.colors.textSecondary),
      modifier = Modifier.testTag(MyAlertScreenTestTags.details(sighting.id)),
  )
}

internal fun <T : Enum<T>> T.displayName(): String =
    name.lowercase(Locale.ROOT).split('_').joinToString(" ") { word ->
      word.replaceFirstChar { it.uppercase(Locale.ROOT) }
    }

private fun <T : Enum<T>> Iterable<T>.displayNames(): String = sortedBy {
  it.ordinal
}
    .joinToString(", ") { it.displayName() }

@Composable
private fun StatusChip(sighting: Sighting) {
  val (label, color) =
      when (sighting.status) {
        SightingStatus.PENDING -> "New" to SpottedTheme.colors.blueText
        SightingStatus.CONFIRMED -> "Confirmed" to SpottedTheme.colors.success
        SightingStatus.DISMISSED -> "Dismissed" to SpottedTheme.colors.error
        SightingStatus.VOTED_FALSE -> "Hidden" to SpottedTheme.colors.textSecondary
      }
  Text(
      label,
      style = jakarta(11, 14f, 700, color),
      modifier =
          Modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
              .padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag(MyAlertScreenTestTags.status(sighting.id)),
  )
}

/**
 * OpenStreetMap view with a numbered pin per sighting and the likely area as a circle, the pet's
 * photo at its centre. It reuses the app's map setup ([rememberMapView]) and pauses the map with
 * the screen.
 */
@Composable
private fun MyAlertMap(
    markers: List<SightingMarker>,
    likelyArea: LikelyArea?,
    center: Location,
    modifier: Modifier = Modifier,
    petPhotoUrl: String? = null,
) {
  val context = LocalContext.current
  val mapView = rememberMapView()
  // Re-centre when the centre moves (a new likely area), not on every recomposition
  LaunchedEffect(center) {
    mapView.controller.setZoom(MAP_ZOOM)
    mapView.controller.setCenter(GeoPoint(center.latitude, center.longitude))
  }
  // Read here: the pins are drawn by osmdroid, outside of Compose
  val colors =
      PinColors(
          blue = SpottedTheme.colors.blue.toArgb(),
          fill = SpottedTheme.colors.surface.toArgb(),
          // The same red as the likely area on Alert detail
          area = SpottedTheme.colors.lostRed.toArgb(),
      )
  // The pet's photo for the likely centre, loaded once; the red-ringed dot until then or without
  var petPin by remember { mutableStateOf<Drawable?>(null) }
  LaunchedEffect(petPhotoUrl) {
    petPin = petPhotoUrl?.let { loadPhotoPin(context, it, LIKELY_PIN_DP.toInt(), colors.area) }
  }
  AndroidView(
      factory = { mapView },
      modifier = modifier,
      update = { map -> map.showSightings(markers, likelyArea, colors, petPin) },
  )
}

/** Colours of the pins, read from the theme (osmdroid draws outside of Compose). */
private data class PinColors(val blue: Int, val fill: Int, val area: Int)

/** Replaces the pins and the likely area (light, with a dashed ring: [showLikelyArea]). */
private fun MapView.showSightings(
    markers: List<SightingMarker>,
    likelyArea: LikelyArea?,
    colors: PinColors,
    petPin: Drawable?,
) {
  overlays.removeAll { it is Marker }
  showLikelyArea(likelyArea, Color(colors.area))
  likelyArea?.let { area ->
    val centre = GeoPoint(area.center.latitude, area.center.longitude)
    overlays.add(pin(centre, petPin ?: likelyCentrePin(colors), 0.5f, 0.5f))
  }
  markers.forEach { marker ->
    val point = GeoPoint(marker.location.latitude, marker.location.longitude)
    val (icon, anchorU, anchorV) =
        sightingPin(marker.number, marker.headingDegrees, colors.blue, colors.fill)
    overlays.add(pin(point, icon, anchorU, anchorV))
  }
  invalidate()
}

private fun MapView.pin(point: GeoPoint, icon: Drawable, anchorU: Float, anchorV: Float) =
    Marker(this).apply {
      position = point
      this.icon = icon
      setAnchor(anchorU, anchorV)
      infoWindow = null
    }

/** The likely centre without the pet's photo: a white circle with a red ring and a red dot. */
private fun MapView.likelyCentrePin(colors: PinColors): BitmapDrawable {
  val dp = resources.displayMetrics.density
  val size = LIKELY_PIN_DP * dp
  val radius = size / 2
  val ring = 2.5f * dp
  val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  canvas.drawCircle(radius, radius, radius - ring / 2, paint.apply { color = colors.fill })
  canvas.drawCircle(radius, radius, radius / 3, paint.apply { color = colors.area })
  paint.apply {
    style = Paint.Style.STROKE
    strokeWidth = ring
  }
  canvas.drawCircle(radius, radius, radius - ring / 2, paint)
  return BitmapDrawable(resources, bitmap)
}

/** "20 min ago · Rue de Veyrier"; the coordinates while the street is unknown. */
private fun MyAlertUiState.sightingTitle(sighting: Sighting): String =
    "${timeAgo(sighting.seenAtMillis, nowMillis)} · " +
        (streetNames[sighting.id] ?: formatPlace(sighting.location))

private fun formatPlace(location: Location): String =
    String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)

private const val MAP_ZOOM = 15.0
private val MAP_HEIGHT = 470.dp
private const val LIKELY_PIN_DP = 40f
/** How far the sheet slides over the bottom of the map. */
private val SHEET_OVERLAP = 24.dp
private const val DISMISSED_ALPHA = 0.45f

@Preview(showBackground = true, name = "My alert · injured sighting", widthDp = 390, heightDp = 844)
@Composable
private fun MyAlertScreenPreview() {
  val alert =
      Alert(
          id = "preview-alert",
          petId = "preview-pet",
          ownerId = "preview-owner",
          lastKnownLocation = Location(46.5197, 6.6323),
          lostAtMillis = 1_700_000_000_000L,
          petName = "Milo",
          petSpecies = Species.CAT,
      )
  val sighting =
      Sighting(
          id = "preview-sighting",
          reporterId = "preview-helper",
          location = Location(46.5200, 6.6330),
          seenAtMillis = 1_700_000_300_000L,
          species = Species.CAT,
          alertId = alert.id,
          activities = setOf(AnimalActivity.WALKING, AnimalActivity.EATING),
          conditions = setOf(AnimalCondition.INJURED),
          reactions = setOf(AnimalReaction.CAME_CLOSER),
          placeType = PlaceType.PARK,
          collar = CollarStatus.WORE_COLLAR,
      )

  SpottedTheme {
    MyAlertContent(
        state =
            MyAlertUiState(
                alert = alert,
                sightings = listOf(sighting),
                reporterTrustLevels = mapOf(sighting.reporterId to TrustLevel.VERY_TRUSTED),
                isLoading = false,
            ),
        map = { _, _, _, modifier -> Box(modifier) },
    )
  }
}

/** Figma "20e · My alert · Hidden sightings, restore", in the light and dark themes. */
@Preview(showBackground = true, name = "My alert · hidden")
@Preview(showBackground = true, name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MyAlertHiddenPreview() {
  val hidden =
      Sighting(
          id = "hidden",
          reporterId = "sofia",
          location = Location(46.52, 6.633),
          seenAtMillis = 1_700_000_300_000L,
          species = Species.CAT,
          status = SightingStatus.VOTED_FALSE,
      )
  SpottedTheme {
    MyAlertContent(
        state =
            MyAlertUiState(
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
                sightings = listOf(hidden),
                reporterTrustLevels = mapOf("sofia" to TrustLevel.VERY_TRUSTED),
                hiddenVoteCounts = mapOf("hidden" to 4),
                isLoading = false,
            ),
        map = { _, _, _, modifier -> Box(modifier) },
    )
  }
}
