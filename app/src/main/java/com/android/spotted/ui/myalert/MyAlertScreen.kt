// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.myalert

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.alertShareText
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
import com.android.spotted.ui.components.LikelyAreaLegend
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.createMapView
import com.android.spotted.ui.components.shareText
import com.android.spotted.ui.components.showLikelyArea
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/** Test tags used by UI tests to find the elements of the My alert screen. */
object MyAlertScreenTestTags {
  const val SCREEN = "myAlertScreen"
  const val BACK_BUTTON = "myAlertBackButton"
  const val MAP = "myAlertMap"
  const val LIKELY_AREA_LEGEND = "myAlertLikelyAreaLegend"
  const val LOADING = "myAlertLoading"
  const val ERROR = "myAlertError"
  const val NO_SIGHTINGS = "myAlertNoSightings"
  const val DETAIL_PREFIX = "myAlertDetail_"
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
  const val FOUND_NEXT_STEPS_DIALOG = "myAlertFoundNextStepsDialog"
  const val FOUND_THANK_HELPERS = "myAlertFoundThankHelpers"
  const val FOUND_HOW_FOUND = "myAlertFoundHowFound"
  const val FOUND_SKIP = "myAlertFoundSkip"

  fun sighting(id: String) = "$SIGHTING_PREFIX$id"

  fun detail(id: String, kind: String) = "$DETAIL_PREFIX${id}_$kind"

  fun status(id: String) = "$STATUS_PREFIX$id"

  fun confirm(id: String) = "$CONFIRM_PREFIX$id"

  fun dismiss(id: String) = "$DISMISS_PREFIX$id"

  fun hidden(id: String) = "$HIDDEN_PREFIX$id"

  fun restore(id: String) = "$RESTORE_PREFIX$id"
}

/** A sighting drawn on the map, with the number it has in the list below. */
data class SightingMarker(val number: Int, val location: Location)

/**
 * "My alert" wired to [viewModel]: shows [MyAlertContent] with its state and sends the owner's
 * actions to the ViewModel. Calls [onBack] on Back, and once the alert is closed ("My pet is
 * home"), since there is nothing left to review.
 */
@Composable
fun MyAlertScreen(viewModel: MyAlertViewModel, onBack: () -> Unit) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  LaunchedEffect(state.isClosed, state.showFoundNextSteps) {
    if (state.isClosed && !state.showFoundNextSteps) onBack()
  }
  MyAlertContent(
      state = state,
      onBack = onBack,
      onConfirm = viewModel::confirm,
      onDismiss = viewModel::dismiss,
      onRestore = viewModel::restore,
      onMarkFound = viewModel::markFound,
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
          MyAlertMap(markers, likelyArea, center, modifier)
        },
) {
  var askPetHome by rememberSaveable { mutableStateOf(false) }
  // Numbers follow the list (newest first), so a number means the same sighting on the map
  val numbers =
      state.sightings.withIndex().associate { (index, sighting) -> sighting.id to index + 1 }

  Column(
      modifier =
          Modifier.fillMaxSize()
              .background(SpottedTheme.colors.screenBackground)
              .verticalScroll(rememberScrollState())
              .padding(16.dp)
              .testTag(MyAlertScreenTestTags.SCREEN),
      verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    SpottedTopBar(
        title = state.alert?.let { "${it.petName} is missing" } ?: "My alert",
        onBack = onBack,
        backTestTag = MyAlertScreenTestTags.BACK_BUTTON,
    )

    // One state shows one thing. An error with a loaded alert comes from a failed action (confirm,
    // dismiss, pet is home): it is shown above the alert instead of replacing it, so the owner
    // keeps
    // what they were looking at and can try again
    val alert = state.alert
    when {
      state.isLoading ->
          CircularProgressIndicator(Modifier.size(32.dp).testTag(MyAlertScreenTestTags.LOADING))
      alert == null -> state.errorMessage?.let { ErrorMessage(it) }
      else -> {
        state.errorMessage?.let { ErrorMessage(it) }
        Box(
            Modifier.fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SpottedTheme.colors.mapBackground)
        ) {
          map(
              state.mapSightings.map { SightingMarker(numbers.getValue(it.id), it.location) },
              state.likelyArea,
              state.likelyArea?.center
                  ?: state.mapSightings.firstOrNull()?.location
                  ?: alert.lastKnownLocation,
              Modifier.fillMaxSize().testTag(MyAlertScreenTestTags.MAP),
          )
          // Outside of [map], so it is shown whichever map is drawn
          state.likelyArea?.let { area ->
            LikelyAreaLegend(
                radiusMeters = area.radiusMeters,
                testTag = MyAlertScreenTestTags.LIKELY_AREA_LEGEND,
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
            )
          }
        }

        Text("LATEST SIGHTINGS", style = jakarta(12, 16f, 700, SpottedTheme.colors.textLabel))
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
              trustLevel = state.reporterTrustLevels[sighting.reporterId],
              onConfirm = { onConfirm(sighting.id) },
              onDismiss = { onDismiss(sighting.id) },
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
                style = jakarta(12, 16f, 700, SpottedTheme.colors.textLabel),
            )
            state.hiddenSightings.forEach { sighting ->
              HiddenSightingRow(
                  number = numbers.getValue(sighting.id),
                  sighting = sighting,
                  trustLevel = state.reporterTrustLevels[sighting.reporterId],
                  voteCount = state.hiddenVoteCounts[sighting.id],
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

  if (state.showFoundNextSteps) {
    val petName = state.alert?.petName ?: "Your pet"
    AlertDialog(
        onDismissRequest = onSkipFoundNextSteps,
        title = {
          Text(
              "$petName is home! \uD83C\uDF89",
              style = jakarta(22, 28f, 700, SpottedTheme.colors.ink),
              modifier = Modifier.fillMaxWidth(),
          )
        },
        text = {
          Text(
              "The alert is closed. Two optional steps help the community. You can skip them.",
              style = jakarta(14, 20f, 500, SpottedTheme.colors.textSecondary),
              modifier = Modifier.fillMaxWidth(),
          )
        },
        confirmButton = {
          Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
                onClick = onThankHelpers,
                colors = ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.blue),
                shape = RoundedCornerShape(12.dp),
                modifier =
                    Modifier.fillMaxWidth()
                        .height(49.dp)
                        .testTag(MyAlertScreenTestTags.FOUND_THANK_HELPERS),
            ) {
              Text(
                  "Thank your helpers",
                  style = jakarta(16, 20f, 700, SpottedTheme.colors.onAccent),
              )
            }
            OutlinedButton(
                onClick = onHowFound,
                shape = RoundedCornerShape(12.dp),
                modifier =
                    Modifier.fillMaxWidth()
                        .heightIn(min = 49.dp)
                        .testTag(MyAlertScreenTestTags.FOUND_HOW_FOUND),
            ) {
              Text(
                  "How was $petName found?",
                  style = jakarta(16, 20f, 700, SpottedTheme.colors.ink),
                  textAlign = TextAlign.Center,
                  softWrap = true,
                  overflow = TextOverflow.Visible,
                  modifier = Modifier.fillMaxWidth(),
              )
            }
            TextButton(
                onClick = onSkipFoundNextSteps,
                modifier =
                    Modifier.align(Alignment.CenterHorizontally)
                        .testTag(MyAlertScreenTestTags.FOUND_SKIP),
            ) {
              Text("Skip for now")
            }
          }
        },
        modifier = Modifier.testTag(MyAlertScreenTestTags.FOUND_NEXT_STEPS_DIALOG),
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

/** One sighting in the list: number, photo, time and place, status, and the review buttons. */
@Composable
private fun SightingRow(
    number: Int,
    sighting: Sighting,
    trustLevel: TrustLevel?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
  val dismissed = sighting.status == SightingStatus.DISMISSED
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .background(SpottedTheme.colors.surface, RoundedCornerShape(16.dp))
              .padding(12.dp)
              // Dismissed sightings stay in the list, greyed out
              .alpha(if (dismissed) DISMISSED_ALPHA else 1f)
              .testTag(MyAlertScreenTestTags.sighting(sighting.id)),
      verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
          Modifier.size(28.dp).clip(CircleShape).background(SpottedTheme.colors.blue),
          contentAlignment = Alignment.Center,
      ) {
        Text("$number", style = jakarta(13, 16f, 700, SpottedTheme.colors.onAccent))
      }
      Spacer(Modifier.width(12.dp))
      Box(
          Modifier.size(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(SpottedTheme.colors.avatarBackground)
      ) {
        sighting.photoUrl?.let { url ->
          AsyncImage(
              model = url,
              contentDescription = "Photo of sighting $number",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
          )
        }
      }
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text(
            formatTime(sighting.seenAtMillis),
            style = jakarta(14, 18f, 700, SpottedTheme.colors.ink),
        )
        Text(
            formatPlace(sighting.location),
            style = jakarta(12, 16f, 500, SpottedTheme.colors.textSecondary),
        )
        sighting.headingDegrees?.let { heading ->
          Row(
              modifier = Modifier.testTag("alertDetail_sightingDirection_${sighting.id}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
                text = "↑",
                modifier = Modifier.graphicsLayer { rotationZ = heading.toFloat() },
                style = jakarta(14, 18f, 700, SpottedTheme.colors.blue),
            )
            Text(
                "Went ${compassLabel(heading)}",
                style = jakarta(11, 15f, 600, SpottedTheme.colors.blue),
            )
          }
        }
      }
      StatusChip(sighting)
    }
    trustLevel?.let { TrustBadge(it) }
    SightingDetails(sighting)
    if (sighting.status == SightingStatus.PENDING) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onConfirm,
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
    trustLevel: TrustLevel?,
    voteCount: Int?,
    onRestore: () -> Unit,
) {
  Row(
      modifier =
          Modifier.fillMaxWidth()
              .background(SpottedTheme.colors.surface, RoundedCornerShape(16.dp))
              .padding(12.dp)
              .testTag(MyAlertScreenTestTags.hidden(sighting.id)),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
        Modifier.weight(1f).alpha(DISMISSED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
          Modifier.size(28.dp).clip(CircleShape).background(SpottedTheme.colors.blue),
          contentAlignment = Alignment.Center,
      ) {
        Text("$number", style = jakarta(13, 16f, 700, SpottedTheme.colors.onAccent))
      }
      Spacer(Modifier.width(12.dp))
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "${formatTime(sighting.seenAtMillis)} · ${formatPlace(sighting.location)}",
            style = jakarta(14, 18f, 700, SpottedTheme.colors.ink),
        )
        trustLevel?.let { TrustBadge(it) }
        Text(
            "Flagged as false" +
                (voteCount?.let { " by $it ${if (it == 1) "person" else "people"}" } ?: ""),
            style = jakarta(12, 16f, 500, SpottedTheme.colors.textSecondary),
        )
      }
    }
    Spacer(Modifier.width(8.dp))
    Text(
        "Restore",
        style = jakarta(12, 16f, 700, SpottedTheme.colors.blue),
        modifier =
            Modifier.clip(RoundedCornerShape(100.dp))
                .background(SpottedTheme.colors.blue.copy(alpha = 0.12f))
                .clickable(onClick = onRestore)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag(MyAlertScreenTestTags.restore(sighting.id)),
    )
  }
}

@Composable
private fun TrustBadge(level: TrustLevel) {
  val label =
      when (level) {
        TrustLevel.NEW -> "New"
        TrustLevel.LOW -> "Low"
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
    Text("★", style = jakarta(14, 18f, 700, SpottedTheme.colors.rankYou))
    Text(label, style = jakarta(12, 16f, 700, SpottedTheme.colors.rankYou))
  }
}

@Composable
private fun SightingDetails(sighting: Sighting) {
  val activities = sighting.activities.takeIf { it.isNotEmpty() }
  val conditions = sighting.conditions.takeIf { it.isNotEmpty() }
  val reactions = sighting.reactions.takeIf { it.isNotEmpty() }
  val placeType = sighting.placeType.takeIf { it != PlaceType.UNKNOWN }
  val collar = sighting.collar.takeIf { it != CollarStatus.UNKNOWN }

  if (
      activities == null &&
          conditions == null &&
          reactions == null &&
          placeType == null &&
          collar == null
  ) {
    return
  }

  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    activities?.let {
      SightingDetail(
          sighting.id,
          "activity",
          "Activity",
          it.displayNames(),
      )
    }
    conditions?.let {
      SightingDetail(
          sighting.id,
          "conditions",
          "Condition",
          it.displayNames(),
          highlighted = it.any(AnimalCondition::isInjury),
      )
    }
    reactions?.let {
      SightingDetail(
          sighting.id,
          "reactions",
          "Reaction",
          it.displayNames(),
      )
    }
    placeType?.let { SightingDetail(sighting.id, "place", "Place", it.displayName()) }
    collar?.let { SightingDetail(sighting.id, "collar", "Collar", it.displayName()) }
  }
}

@Composable
private fun SightingDetail(
    sightingId: String,
    kind: String,
    label: String,
    value: String,
    highlighted: Boolean = false,
) {
  val color = if (highlighted) SpottedTheme.colors.error else SpottedTheme.colors.textSecondary
  Text(
      "$label: $value",
      style = jakarta(12, 16f, if (highlighted) 700 else 500, color),
      modifier =
          Modifier.then(
                  if (highlighted) {
                    Modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                  } else {
                    Modifier
                  }
              )
              .testTag(MyAlertScreenTestTags.detail(sightingId, kind)),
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
        SightingStatus.PENDING -> "To review" to SpottedTheme.colors.blue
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
 * OpenStreetMap view with a numbered marker per sighting and the likely area ([showLikelyArea]). It
 * reuses the app's map setup ([createMapView]) and pauses the map with the screen.
 */
@Composable
private fun MyAlertMap(
    markers: List<SightingMarker>,
    likelyArea: LikelyArea?,
    center: Location,
    modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val mapView = remember { createMapView(context) }
  DisposableEffect(mapView) {
    mapView.onResume()
    onDispose {
      mapView.onPause()
      mapView.onDetach()
    }
  }
  // Re-centre when the centre moves (a new likely area), not on every recomposition
  LaunchedEffect(center) {
    mapView.controller.setZoom(MAP_ZOOM)
    mapView.controller.setCenter(GeoPoint(center.latitude, center.longitude))
  }
  // Read here: the likely area is drawn by osmdroid, outside of Compose
  val areaColor = SpottedTheme.colors.lostRed
  AndroidView(
      factory = { mapView },
      modifier = modifier,
      update = { map -> map.showSightings(markers, likelyArea, areaColor) },
  )
}

/** Replaces the markers and the likely area (light red, with a dashed ring). */
private fun MapView.showSightings(
    markers: List<SightingMarker>,
    likelyArea: LikelyArea?,
    areaColor: Color,
) {
  overlays.removeAll { it is Marker }
  showLikelyArea(likelyArea, areaColor)
  markers.forEach { marker ->
    overlays.add(
        Marker(this).apply {
          position = GeoPoint(marker.location.latitude, marker.location.longitude)
          setTextIcon("${marker.number}")
          setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          infoWindow = null
        }
    )
  }
  invalidate()
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(millis))

private fun formatPlace(location: Location): String =
    String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)

private const val MAP_ZOOM = 15.0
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
