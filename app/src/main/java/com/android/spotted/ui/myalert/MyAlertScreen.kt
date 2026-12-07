// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.myalert

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.alertShareText
import com.android.spotted.model.formatKm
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
import com.android.spotted.ui.components.SpottedBackButton
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.createMapView
import com.android.spotted.ui.components.shareText
import com.android.spotted.ui.home.timeAgo
import com.android.spotted.ui.map.loadPhotoPin
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import java.util.Locale
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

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
  const val FOUND_NEXT_STEPS_DIALOG = "myAlertFoundNextStepsDialog"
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
          MyAlertMap(markers, likelyArea, center, modifier, state.alert?.petPhotoUrl)
        },
) {
  var askPetHome by rememberSaveable { mutableStateOf(false) }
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
          LikelyAreaChip(
              it,
              Modifier.align(Alignment.BottomStart).padding(18.dp, 0.dp, 0.dp, 46.dp),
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
                style = jakarta(11, 14f, 700, SpottedTheme.colors.textLabel),
            )
            state.hiddenSightings.forEach { sighting ->
              HiddenSightingRow(
                  number = numbers.getValue(sighting.id),
                  sighting = sighting,
                  title = state.sightingTitle(sighting),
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

/**
 * One sighting card (Figma "20e"): number, photo, "20 min ago · Rue de Veyrier", reporter trust,
 * details, heading and status, and the review buttons while it waits for the owner.
 */
@Composable
private fun SightingRow(
    number: Int,
    sighting: Sighting,
    title: String,
    trustLevel: TrustLevel?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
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
    title: String,
    trustLevel: TrustLevel?,
    voteCount: Int?,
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
                (voteCount?.let { " by $it ${if (it == 1) "person" else "people"}" } ?: ""),
            style = jakarta(12, 16f, 500, SpottedTheme.colors.textSecondary),
        )
      }
    }
    Spacer(Modifier.width(8.dp))
    Text(
        "Restore",
        style = jakarta(11, 14f, 700, SpottedTheme.colors.blue),
        modifier =
            Modifier.clip(CircleShape)
                .background(SpottedTheme.colors.blue.copy(alpha = 0.12f))
                .clickable(onClick = onRestore)
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .testTag(MyAlertScreenTestTags.restore(sighting.id)),
    )
  }
}

/** The sighting's number, in the same blue ring as its pin on the map. */
@Composable
private fun NumberPin(number: Int) {
  Box(
      Modifier.size(30.dp)
          .clip(CircleShape)
          .background(SpottedTheme.colors.surface)
          .border(2.dp, SpottedTheme.colors.blue, CircleShape),
      contentAlignment = Alignment.Center,
  ) {
    Text("$number", style = jakarta(12, 16f, 800, SpottedTheme.colors.blue))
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
        style = jakarta(12, 14f, 700, SpottedTheme.colors.blue),
    )
    Text(compassLabel(heading), style = jakarta(11, 14f, 700, SpottedTheme.colors.blue))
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

/** "● Most likely area · 400 m", over the bottom of the map. */
@Composable
private fun LikelyAreaChip(area: LikelyArea, modifier: Modifier) {
  Row(
      modifier =
          modifier
              .clip(CircleShape)
              .background(SpottedTheme.colors.surface)
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag(MyAlertScreenTestTags.LIKELY_AREA),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(Modifier.size(12.dp).clip(CircleShape).background(SpottedTheme.colors.error))
    Text(
        "Most likely area · ${formatKm(area.radiusMeters / 1000)}",
        style = jakarta(12, 16f, 600, SpottedTheme.colors.ink),
    )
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
    Text("★", style = jakarta(14, 18f, 700, SpottedTheme.colors.rankYou))
    Text(label, style = jakarta(12, 16f, 700, SpottedTheme.colors.rankYou))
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
        SightingStatus.PENDING -> "New" to SpottedTheme.colors.blue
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
 * photo at its centre. It reuses the app's map setup ([createMapView]) and pauses the map with the
 * screen.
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
  // Read here: the pins are drawn by osmdroid, outside of Compose
  val colors =
      PinColors(
          blue = SpottedTheme.colors.blue.toArgb(),
          fill = SpottedTheme.colors.surface.toArgb(),
          area = SpottedTheme.colors.error.toArgb(),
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

/** Replaces the pins and the likely-area circle. */
private fun MapView.showSightings(
    markers: List<SightingMarker>,
    likelyArea: LikelyArea?,
    colors: PinColors,
    petPin: Drawable?,
) {
  overlays.removeAll { it is Marker || it is Polygon }
  likelyArea?.let { area ->
    val centre = GeoPoint(area.center.latitude, area.center.longitude)
    overlays.add(
        Polygon(this).apply {
          // In metres, so the circle keeps its real size when the user zooms
          points = Polygon.pointsAsCircle(centre, area.radiusMeters)
          fillPaint.color = ColorUtils.setAlphaComponent(colors.area, AREA_ALPHA)
          outlinePaint.color = colors.area
          outlinePaint.strokeWidth = 4f
        }
    )
    overlays.add(pin(centre, petPin ?: likelyCentrePin(colors), 0.5f, 0.5f))
  }
  markers.forEach { marker ->
    val point = GeoPoint(marker.location.latitude, marker.location.longitude)
    val (icon, anchorU, anchorV) = sightingPin(marker.number, marker.headingDegrees, colors)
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

/**
 * Figma "Pin 1": the number in a white circle with a blue ring, and a blue badge at the top right
 * with an arrow turned to [heading] when it is known. Returns the icon and where its circle's
 * centre is (the point on the map), as fractions of its size.
 */
private fun MapView.sightingPin(
    number: Int,
    heading: Int?,
    colors: PinColors,
): Triple<BitmapDrawable, Float, Float> {
  val dp = resources.displayMetrics.density
  val radius = PIN_DP / 2 * dp
  val ring = 2.5f * dp
  val badgeRadius = BADGE_DP / 2 * dp
  // The badge sticks out above and to the right of the circle (Figma: x + 28 dp, y - 14 dp)
  val width = (BADGE_LEFT_DP + BADGE_DP) * dp
  val height = (BADGE_ABOVE_DP + PIN_DP) * dp
  val bitmap = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  val cx = radius
  val cy = BADGE_ABOVE_DP * dp + radius

  canvas.drawCircle(cx, cy, radius - ring / 2, paint.apply { color = colors.fill })
  paint.apply {
    style = Paint.Style.STROKE
    strokeWidth = ring
    color = colors.blue
  }
  canvas.drawCircle(cx, cy, radius - ring / 2, paint)
  paint.apply {
    style = Paint.Style.FILL
    textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, resources.displayMetrics)
    typeface = Typeface.DEFAULT_BOLD
    textAlign = Paint.Align.CENTER
  }
  canvas.drawText("$number", cx, cy - (paint.descent() + paint.ascent()) / 2, paint)

  heading?.let {
    val bx = BADGE_LEFT_DP * dp + badgeRadius
    val by = badgeRadius
    canvas.drawCircle(bx, by, badgeRadius, paint.apply { color = colors.blue })
    // An arrow pointing north, then turned to the heading
    canvas.rotate(it.toFloat(), bx, by)
    paint.apply {
      style = Paint.Style.STROKE
      strokeWidth = 1.5f * dp
      strokeCap = Paint.Cap.ROUND
      color = colors.fill
    }
    val arm = badgeRadius / 2
    canvas.drawLine(bx, by + arm, bx, by - arm, paint)
    canvas.drawLine(bx - arm * 0.6f, by - arm * 0.4f, bx, by - arm, paint)
    canvas.drawLine(bx + arm * 0.6f, by - arm * 0.4f, bx, by - arm, paint)
  }
  return Triple(BitmapDrawable(resources, bitmap), cx / width, cy / height)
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
private const val PIN_DP = 30f
private const val BADGE_DP = 20f
private const val BADGE_LEFT_DP = 28f
private const val BADGE_ABOVE_DP = 14f
private const val LIKELY_PIN_DP = 40f
/** 15 % of 255: the likely area is a light tint under the pins. */
private const val AREA_ALPHA = 38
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
