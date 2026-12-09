// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of GitHub Copilot.
package com.android.spotted.ui.alertdetail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.ui.components.DefaultAvatar
import com.android.spotted.ui.components.FullScreenPhoto
import com.android.spotted.ui.components.OfflineReason
import com.android.spotted.ui.components.PIN_TIP_Y
import com.android.spotted.ui.components.PetDetailsChips
import com.android.spotted.ui.components.RequestLocationPermissionOnce
import com.android.spotted.ui.components.SpottedBackButton
import com.android.spotted.ui.components.avatarKind
import com.android.spotted.ui.components.createMapView
import com.android.spotted.ui.components.shareText
import com.android.spotted.ui.theme.SpottedIllustration
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import com.android.spotted.ui.vote.VoteUiState
import com.android.spotted.ui.vote.VoteViewModel
import java.util.Locale
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

object AlertDetailTestTags {
  const val SCREEN = "alertDetail_screen"
  const val LOADING = "alertDetail_loading"
  const val ERROR = "alertDetail_error"
  const val NOT_FOUND = "alertDetail_notFound"
  /** The photo slider, also with a single photo. */
  const val PHOTO = "alertDetail_photo"
  /** Prefix of each photo in the slider: `alertDetail_photo_0`, `_1`... */
  const val PHOTO_PREFIX = "alertDetail_photo_"
  /** The page dots, only with several photos. */
  const val PHOTO_DOTS = "alertDetail_photoDots"
  const val PHOTO_PLACEHOLDER = "alertDetail_photoPlaceholder"
  const val NAME = "alertDetail_name"
  const val SPECIES = "alertDetail_species"
  /** Prefix of the age, sex and size chips: `alertDetail_age`, `_sex`, `_size`. */
  const val DETAILS_PREFIX = "alertDetail"
  const val LOST_AT = "alertDetail_lostAt"
  const val LOSS_SUMMARY = "alertDetail_lossSummary"
  const val MAP = "alertDetail_map"
  /** The tappable layer over the map, which opens the location in the phone's maps app. */
  const val OPEN_MAP = "alertDetail_openMap"
  const val LOCATION = "alertDetail_location"
  const val PLACE = "alertDetail_place"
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

  fun sighting(id: String) = "alertDetail_sighting_$id"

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
  AlertDetailContent(
      state = state,
      onReportSighting = onReportSighting,
      modifier = modifier,
      onBack = onBack,
      // The system share sheet, launched from the View
      onShare = { alert -> viewModel.prepareShare(alert).onSuccess(context::shareText) },
      voteStates = voteStates,
      onVote = { sightingId -> voteViewModels[sightingId]?.vote() },
      // The phone's maps app, launched from the View
      onOpenLocation = context::openInMaps,
  )
}

/**
 * Stateless alert detail.
 *
 * @param voteStates the vote state of each sighting of [state], by sighting ID.
 * @param onVote flags the sighting with the given ID as false.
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
) {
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
    state.notFound ->
        StatusMessage(onBack, modifier) {
          Text(
              text = "This alert is no longer available.",
              modifier = Modifier.padding(24.dp).testTag(AlertDetailTestTags.NOT_FOUND),
          )
        }
    state.alert != null ->
        AlertDetails(
            alert = state.alert,
            distanceText = state.distanceText,
            placeName = state.placeName,
            ageYears = state.ageYears,
            canReportSighting = state.canReportSighting,
            onReportSighting = onReportSighting,
            onBack = onBack,
            shareErrorMessage = state.shareErrorMessage,
            onShare = { onShare(state.alert) },
            onOpenLocation = { onOpenLocation(state.alert.lastKnownLocation) },
            modifier = modifier,
            sightings = {
              LatestSightings(
                  state.sightings,
                  state.sightingsErrorMessage,
                  // Their own alert, e.g. opened from a link they shared: they dismiss in My alert
                  if (state.isOwnAlert) emptyMap() else voteStates,
                  onVote,
              )
            },
        )
  }
}

/**
 * A loading, error or "not found" message, centred, with the back button where the photo header
 * puts it, so the user can always leave the screen.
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

@Composable
private fun AlertDetails(
    alert: Alert,
    distanceText: String?,
    placeName: String?,
    ageYears: Int?,
    canReportSighting: Boolean,
    onReportSighting: () -> Unit,
    onBack: () -> Unit,
    shareErrorMessage: String?,
    onShare: () -> Unit,
    onOpenLocation: () -> Unit,
    modifier: Modifier = Modifier,
    sightings: @Composable () -> Unit = {},
) {
  Column(
      modifier =
          modifier
              .fillMaxSize()
              .background(SpottedTheme.colors.screenBackground)
              .testTag(AlertDetailTestTags.SCREEN),
  ) {
    PetPhotoHeader(alert = alert, onBack = onBack)
    Column(
        modifier =
            Modifier.weight(1f)
                .offset(y = (-18).dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(SpottedTheme.colors.surface)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (alert.status == AlertStatus.CLOSED) {
        Text(
            text = stringResource(R.string.alert_detail_found_message, alert.petName),
            style = jakarta(16, 22f, 700, SpottedTheme.colors.blue),
            modifier = Modifier.testTag(AlertDetailTestTags.FOUND_MESSAGE),
        )
      }
      PetSummary(alert, ageYears, distanceText, placeName)
      PetWarnings(alert)
      LastSeenArea(alert.lastKnownLocation, placeName, onOpenLocation)
      sightings()
    }
    BottomActions(
        canReportSighting = canReportSighting,
        onReportSighting = onReportSighting,
        onShare = onShare,
    )
    shareErrorMessage?.let { message ->
      Text(
          text = message,
          color = SpottedTheme.colors.error,
          modifier =
              Modifier.fillMaxWidth()
                  .background(SpottedTheme.colors.surface)
                  .padding(horizontal = 20.dp, vertical = 8.dp)
                  .testTag(AlertDetailTestTags.ERROR),
      )
    }
  }
}

@Composable
private fun PetPhotoHeader(alert: Alert, onBack: () -> Unit) {
  Box(modifier = Modifier.fillMaxWidth().height(255.dp)) {
    // The species' illustration, under the photos while they load, and alone without one (#546)
    DefaultAvatar(
        kind = alert.petSpecies.avatarKind(),
        illustrationFraction = 0.42f,
        modifier =
            Modifier.fillMaxSize()
                .then(
                    if (alert.petPhotoUrls.isEmpty())
                        Modifier.testTag(AlertDetailTestTags.PHOTO_PLACEHOLDER)
                    else Modifier
                ),
    )
    if (alert.petPhotoUrls.isNotEmpty()) {
      // #564: each photo opens full screen; without a photo, the default avatar above stays
      PhotoSlider(alert.petPhotoUrls, alert.petName)
    }
    SpottedBackButton(
        onClick = onBack,
        testTag = AlertDetailTestTags.BACK,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 48.dp),
    )
    if (alert.status == AlertStatus.OPEN) {
      Row(
          modifier =
              Modifier.align(Alignment.BottomStart)
                  .padding(start = 20.dp, bottom = 30.dp)
                  .clip(RoundedCornerShape(50.dp))
                  .background(SpottedTheme.colors.lostRed)
                  .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(SpottedTheme.colors.onAccent))
        Spacer(Modifier.width(6.dp))
        Text(
            "Missing · ${timeSinceLost(alert.lostAtMillis).removeSuffix(" ago")}",
            style = jakarta(11, 14f, 700, SpottedTheme.colors.onAccent),
        )
      }
    }
  }
}

/**
 * The pet's photos, one per page. With several, dots show which one is on screen: at the bottom
 * right, because the "Missing" badge is at the bottom left.
 */
@Composable
private fun BoxScope.PhotoSlider(photoUrls: List<String>, petName: String) {
  val pagerState = rememberPagerState { photoUrls.size }
  // The photo open full screen, if any: a UI toggle only, kept across a rotation
  var openPage by rememberSaveable { mutableStateOf<Int?>(null) }
  val descriptions =
      photoUrls.indices.map { page ->
        if (photoUrls.size == 1) stringResource(R.string.alert_detail_photo, petName)
        else stringResource(R.string.alert_detail_photo_position, petName, page + 1, photoUrls.size)
      }
  HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize().testTag(AlertDetailTestTags.PHOTO),
  ) { page ->
    AsyncImage(
        model = photoUrls[page],
        contentDescription = descriptions[page],
        contentScale = ContentScale.Crop,
        modifier =
            Modifier.fillMaxSize()
                .clickable(onClickLabel = "Open photo") { openPage = page }
                .testTag("${AlertDetailTestTags.PHOTO_PREFIX}$page"),
    )
  }
  // The photos can change while one is open: show it only if it is still there
  openPage?.let { page ->
    photoUrls.getOrNull(page)?.let { url ->
      FullScreenPhoto(url, descriptions[page]) { openPage = null }
    }
  }
  if (photoUrls.size > 1) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
            Modifier.align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 30.dp)
                .clip(RoundedCornerShape(50.dp))
                // Dark behind the dots, so they stay visible on a light photo
                .background(SpottedIllustration.cameraBackground.copy(alpha = 0.5f))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag(AlertDetailTestTags.PHOTO_DOTS),
    ) {
      photoUrls.indices.forEach { page ->
        val alpha = if (page == pagerState.currentPage) 1f else 0.4f
        Box(
            Modifier.size(7.dp)
                .clip(CircleShape)
                .background(SpottedTheme.colors.onAccent.copy(alpha = alpha))
        )
      }
    }
  }
}

@Composable
private fun PetSummary(
    alert: Alert,
    ageYears: Int?,
    distanceText: String?,
    placeName: String?,
) {
  Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
          alert.petName,
          style = jakarta(24, 29f, 700, SpottedTheme.colors.ink),
          modifier = Modifier.testTag(AlertDetailTestTags.NAME),
      )
      Spacer(Modifier.width(10.dp))
      Text(
          alert.petSpecies.displayName(),
          modifier =
              Modifier.clip(RoundedCornerShape(50.dp))
                  .background(SpottedTheme.colors.inputBackground)
                  .padding(horizontal = 11.dp, vertical = 5.dp)
                  .testTag(AlertDetailTestTags.SPECIES),
          style = jakarta(11, 15f, 600, SpottedTheme.colors.inkSoft),
      )
    }
    PetDetailsChips(
        ageYears = ageYears,
        sex = alert.petSex,
        size = alert.petSize,
        testTagPrefix = AlertDetailTestTags.DETAILS_PREFIX,
    )
    Text(
        // The place's name once it is known, e.g. "Ouchy, Lausanne"; until then, the coordinates
        "Lost ${timeSinceLost(alert.lostAtMillis)} · " +
            (placeName ?: locationCoordinates(alert.lastKnownLocation)),
        style = jakarta(12, 17f, 600, SpottedTheme.colors.lostRed),
        modifier = Modifier.testTag(AlertDetailTestTags.LOST_AT),
    )
    LossSummaryChips(alert.lossCause, alert.lossEnvironment)
    if (distanceText != null) {
      Text(
          distanceText,
          style = jakarta(12, 17f, 600, SpottedTheme.colors.textSecondary),
          modifier = Modifier.testTag(AlertDetailTestTags.DISTANCE),
      )
    }
  }
}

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
                  if (warning) SpottedTheme.colors.warning else SpottedTheme.colors.lostRed,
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
                    if (warning) SpottedTheme.colors.warning else SpottedTheme.colors.lostRed,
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
                      if (warning) SpottedTheme.colors.warning else SpottedTheme.colors.lostRed,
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
 * A small OpenStreetMap map centred on the last known location, with a pin. Tapping it calls
 * [onOpen]: the map itself doesn't pan, so scrolling the page over it still scrolls the page.
 */
@Composable
private fun LastSeenArea(location: Location, placeName: String?, onOpen: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("LAST SEEN AREA", style = jakarta(11, 14f, 600, SpottedTheme.colors.textSecondary))
    Box(
        modifier =
            Modifier.fillMaxWidth()
                .height(144.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(SpottedTheme.colors.mapBackground)
                .testTag(AlertDetailTestTags.MAP),
    ) {
      // The Android map view can't be drawn in Studio previews
      if (!LocalInspectionMode.current) {
        LastSeenMap(location, Modifier.fillMaxSize())
      }
      // On top of the map, so it gets the taps instead of the map. Named for TalkBack, which has
      // no text to read on a map
      Box(
          Modifier.fillMaxSize()
              .semantics { contentDescription = OPEN_MAP_DESCRIPTION }
              .clickable(onClickLabel = "Open in maps", role = Role.Button, onClick = onOpen)
              .testTag(AlertDetailTestTags.OPEN_MAP),
      )
      Column(
          modifier =
              Modifier.align(Alignment.BottomCenter)
                  .fillMaxWidth()
                  .background(SpottedTheme.colors.inputBackground.copy(alpha = 0.96f))
                  .padding(horizontal = 13.dp, vertical = 9.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
            placeName?.let { "Around $it" } ?: "Around last known location",
            style = jakarta(12, 16f, 700, SpottedTheme.colors.ink),
            modifier = Modifier.testTag(AlertDetailTestTags.PLACE),
        )
        Text(
            locationCoordinates(location),
            style = jakarta(10, 14f, 500, SpottedTheme.colors.textSecondary),
            modifier = Modifier.testTag(AlertDetailTestTags.LOCATION),
        )
      }
    }
  }
}

/** The map view behind [LastSeenArea], set up like the app's other maps ([createMapView]). */
@Composable
private fun LastSeenMap(location: Location, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val mapView = remember { createMapView(context) }
  DisposableEffect(mapView) {
    mapView.onResume()
    onDispose {
      mapView.onPause()
      mapView.onDetach()
    }
  }
  val point = GeoPoint(location.latitude, location.longitude)
  // Centre when the location changes, not on every recomposition
  LaunchedEffect(location) {
    mapView.controller.setZoom(LAST_SEEN_ZOOM)
    mapView.controller.setCenter(point)
  }
  AndroidView(factory = { mapView }, modifier = modifier, update = { it.showPin(point) })
}

/** Replaces the pin with one at [point]. */
private fun MapView.showPin(point: GeoPoint) {
  overlays.removeAll { it is Marker }
  overlays.add(
      Marker(this).apply {
        position = point
        icon = ContextCompat.getDrawable(context, R.drawable.ic_map_pin)
        setAnchor(Marker.ANCHOR_CENTER, PIN_TIP_Y)
        infoWindow = null
      }
  )
  invalidate()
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
    // No maps app on this phone: the coordinates stay shown under the map
  }
}

private const val LAST_SEEN_ZOOM = 15.0

/** What TalkBack reads for the map of the last seen area. */
internal const val OPEN_MAP_DESCRIPTION = "Map of the last seen area. Opens in your maps app."

/**
 * The actions at the bottom (Figma "07 · Alert detail"): "I have seen this pet" while the alert is
 * open, and "Share", which stays once the pet is found.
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
        Text("I have seen this pet", fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
 * "Latest sightings" (Figma "5 · I saw a pet"): number, time and place of each sighting, with "⚑
 * This looks false" when the user may flag it, or "✓ Flagged" once they did. The reporter and users
 * not trusted enough see neither.
 */
@Composable
private fun LatestSightings(
    sightings: List<Sighting>,
    errorMessage: String?,
    voteStates: Map<String, VoteUiState>,
    onVote: (sightingId: String) -> Unit,
) {
  Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().testTag(AlertDetailTestTags.SIGHTINGS),
  ) {
    Text("LATEST SIGHTINGS", style = jakarta(12, 16f, 700, SpottedTheme.colors.textLabel))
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
        ?.let { OfflineReason(it, AlertDetailTestTags.OFFLINE_REASON) }
    sightings.forEachIndexed { index, sighting ->
      val vote = voteStates[sighting.id]
      SightingVoteRow(index + 1, sighting, vote) { onVote(sighting.id) }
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
    number: Int,
    sighting: Sighting,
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
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(SpottedTheme.colors.blue),
        contentAlignment = Alignment.Center,
    ) {
      Text("$number", style = jakarta(13, 16f, 700, SpottedTheme.colors.onAccent))
    }
    Spacer(Modifier.width(12.dp))
    Text(
        "${timeSinceLost(sighting.seenAtMillis)} · ${locationCoordinates(sighting.location)}",
        style = jakarta(13, 17f, 700, SpottedTheme.colors.ink),
        modifier = Modifier.weight(1f),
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
    }
  }
}

private fun locationCoordinates(location: Location) =
    "%.4f, %.4f".format(Locale.US, location.latitude, location.longitude)

private fun timeSinceLost(timestampMillis: Long): String {
  val minutes = ((System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L) / 60_000L)
  return when {
    minutes < 1 -> "just now"
    minutes < 60 -> "$minutes min ago"
    minutes < 24 * 60 -> "${minutes / 60}h ago"
    else -> "${minutes / (24 * 60)}d ago"
  }
}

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

@Preview(showBackground = true, name = "Alert detail", widthDp = 360, heightDp = 775)
@Composable
private fun AlertDetailScreenPreview() {
  MaterialTheme {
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
            ),
    )
  }
}

/** Figma "5 · I saw a pet": one sighting to flag, one already flagged; light and dark. */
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
