// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.android.spotted.R
import com.android.spotted.model.alert.Alert
import com.android.spotted.ui.components.DefaultMapCenter
import com.android.spotted.ui.components.PIN_TIP_Y
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.rememberMapView
import com.android.spotted.ui.home.AlertTitle
import com.android.spotted.ui.home.DistancePill
import com.android.spotted.ui.home.HomeScreenTexts
import com.android.spotted.ui.home.HomeViewModel
import com.android.spotted.ui.home.PetPhoto
import com.android.spotted.ui.home.missingDetail
import com.android.spotted.ui.home.timeAgo
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/** Test tags used by UI tests to find the elements of the [AlertsMapContent]. */
object AlertsMapTestTags {
  const val SCREEN = "alertsMap_screen"
  const val BACK = "alertsMap_back"
  const val MAP = "alertsMap_map"
  const val EMPTY = "alertsMap_empty"
  /** The sheet shown when a pin is tapped, and its "See alert" button. */
  const val SHEET = "alertsMap_sheet"
  const val SEE_ALERT = "alertsMap_seeAlert"
}

/** Zoom level of the map: a few kilometres around the first alert. */
private const val MAP_ZOOM = 13.0

/** Size of a photo pin, in dp. */
private const val PHOTO_PIN_DP = 44

/** Width of the white border of a photo pin, as a fraction of its radius. */
private const val BORDER_RATIO = 0.1f

/**
 * Map tab: the lost pets near the user, including their own, wired to the same [HomeViewModel] as
 * Home. Navigation is done by the caller through [onBack] and [onAlertClick].
 */
@Composable
fun AlertsMapScreen(
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    onBack: () -> Unit = {},
    onAlertClick: (alertId: String) -> Unit = {},
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  // The user's own missing pets are on the map too, unlike in Home's "Lost near you"
  AlertsMapContent(
      alerts = state.ownLostPets + state.lostPetsNearby.items,
      onBack = onBack,
      onAlertClick = onAlertClick,
      nowMillis = state.nowMillis,
      distanceTexts = state.distanceTexts,
  )
}

/**
 * Stateless map of [alerts], one pin per alert. Tapping a pin opens a sheet over the map (Figma
 * 19b) with the pet and "See alert", which calls [onAlertClick]; swiping it down closes it.
 *
 * @param nowMillis time used for "Lost 2 h ago"; 0 while unknown.
 * @param distanceTexts "600 m away" of each alert, by alert id; an alert without one shows none.
 */
@Composable
fun AlertsMapContent(
    alerts: List<Alert>,
    onBack: () -> Unit = {},
    onAlertClick: (alertId: String) -> Unit = {},
    nowMillis: Long = 0L,
    distanceTexts: Map<String, String> = emptyMap(),
) {
  // The pet whose pin was tapped: only the sheet changes, so the map stays where it was
  var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
  Column(
      Modifier.fillMaxSize()
          .background(SpottedTheme.colors.screenBackground)
          .statusBarsPadding()
          .testTag(AlertsMapTestTags.SCREEN)
  ) {
    SpottedTopBar(
        title = stringResource(R.string.alerts_map_title),
        onBack = onBack,
        backTestTag = AlertsMapTestTags.BACK,
        modifier = Modifier.padding(16.dp),
    )
    Box(
        Modifier.fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .testTag(AlertsMapTestTags.MAP)
    ) {
      AlertsMap(alerts, onPinClick = { selectedId = it }, Modifier.fillMaxSize())
      if (alerts.isEmpty()) {
        Text(
            stringResource(HomeScreenTexts.NO_LOST_PETS),
            style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.ink),
            modifier =
                Modifier.align(Alignment.BottomStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(SpottedTheme.colors.surface.copy(alpha = 0.95f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag(AlertsMapTestTags.EMPTY),
        )
      }
    }
  }
  // An alert that is no longer listed (found meanwhile) closes its sheet
  alerts
      .firstOrNull { it.id == selectedId }
      ?.let { alert ->
        PetSheet(
            alert = alert,
            nowMillis = nowMillis,
            distanceText = distanceTexts[alert.id],
            onSeeAlert = {
              selectedId = null
              onAlertClick(alert.id)
            },
            onDismiss = { selectedId = null },
        )
      }
}

/**
 * The tapped pet over the map (Figma 19b): photo, name, how long it has been lost, when a sighting
 * was last confirmed, the distance, and "See alert". No scrim, so the map stays visible; swiping
 * down or tapping the map closes it through [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PetSheet(
    alert: Alert,
    nowMillis: Long,
    distanceText: String?,
    onSeeAlert: () -> Unit,
    onDismiss: () -> Unit,
) {
  val colors = SpottedTheme.colors
  val resources = LocalResources.current
  val lost = missingDetail(alert.lostAtMillis, nowMillis, resources)
  val lastSeen = alert.lastSeenAtMillis
  val lostText =
      if (lastSeen == null || nowMillis <= 0L) lost
      else
          stringResource(
              R.string.alerts_map_last_seen,
              lost,
              timeAgo(lastSeen, nowMillis, resources),
          )
  ModalBottomSheet(
      onDismissRequest = onDismiss,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = colors.surface,
      scrimColor = Color.Transparent,
  ) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            Modifier.fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                .testTag(AlertsMapTestTags.SHEET),
    ) {
      Row(
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalAlignment = Alignment.CenterVertically,
      ) {
        PetPhoto(
            alert.petPhotoUrl,
            Modifier.size(96.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.featuredPhotoBackground),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          AlertTitle(alert, lostText)
          distanceText?.let { DistancePill(it) }
        }
      }
      Button(
          onClick = onSeeAlert,
          shape = RoundedCornerShape(14.dp),
          colors =
              ButtonDefaults.buttonColors(
                  containerColor = colors.blue,
                  contentColor = colors.onAccent,
              ),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag(AlertsMapTestTags.SEE_ALERT),
      ) {
        Text(
            stringResource(R.string.alerts_map_see_alert),
            style = jakarta(15, 20f, FontWeight.Bold, colors.onAccent),
        )
      }
    }
  }
}

@Composable
private fun AlertsMap(
    alerts: List<Alert>,
    onPinClick: (alertId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val currentOnPinClick by rememberUpdatedState(onPinClick)
  val mapView = rememberMapView()
  // Where the user left the map (latitude, longitude, zoom), saved when an alert is opened above
  // it, so Back returns to the same view instead of the first alert
  var savedCamera by rememberSaveable { mutableStateOf<DoubleArray?>(null) }
  // Runs before rememberMapView releases the map: effects are disposed last to first
  DisposableEffect(mapView) {
    onDispose {
      val mapCenter = mapView.mapCenter
      savedCamera = doubleArrayOf(mapCenter.latitude, mapCenter.longitude, mapView.zoomLevelDouble)
    }
  }
  // Centre on the first alert once the alerts are loaded, not on every recomposition
  val center = alerts.firstOrNull()?.lastKnownLocation ?: DefaultMapCenter
  LaunchedEffect(center) {
    val camera = savedCamera
    if (camera != null) {
      mapView.controller.setZoom(camera[2])
      mapView.controller.setCenter(GeoPoint(camera[0], camera[1]))
    } else {
      mapView.controller.setZoom(MAP_ZOOM)
      mapView.controller.setCenter(GeoPoint(center.latitude, center.longitude))
    }
  }
  // Each lost pet's photo, as a round pin; loaded after the alerts, so pins start as red ones
  var photoPins by remember { mutableStateOf<Map<String, Drawable>>(emptyMap()) }
  LaunchedEffect(alerts) { photoPins = loadPhotoPins(context, alerts) }
  AndroidView(
      factory = { mapView },
      modifier = modifier,
      update = { map ->
        map.showAlerts(alerts, photoPins) { alertId -> currentOnPinClick(alertId) }
      },
  )
}

/** Loads the photo of each alert that has one, as a round pin; alerts without one are left out. */
private suspend fun loadPhotoPins(context: Context, alerts: List<Alert>): Map<String, Drawable> =
    alerts
        .mapNotNull { alert ->
          alert.petPhotoUrl?.let { url -> loadPhotoPin(context, url)?.let { alert.id to it } }
        }
        .toMap()

/**
 * The photo at [url] as a round pin of [sizeDp], with a [borderColor] border so it stands out on
 * the map; null when it can't be loaded. Also used by My alert, for the pet at the likely centre.
 */
internal suspend fun loadPhotoPin(
    context: Context,
    url: String,
    sizeDp: Int = PHOTO_PIN_DP,
    borderColor: Int = android.graphics.Color.WHITE,
): Drawable? {
  val sizePx = (sizeDp * context.resources.displayMetrics.density).toInt()
  val request =
      ImageRequest.Builder(context)
          .data(url)
          .size(sizePx)
          // Drawn on a software canvas below, which can't read hardware bitmaps
          .allowHardware(false)
          .build()
  val photo = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
  return photo?.let { roundPin(context, it.toBitmap(), sizePx, borderColor) }
}

/** [photo] cropped to a circle of [sizePx], with a [borderColor] border. */
private fun roundPin(context: Context, photo: Bitmap, sizePx: Int, borderColor: Int): Drawable {
  val pin = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(pin)
  val radius = sizePx / 2f
  val border = radius * BORDER_RATIO
  canvas.drawCircle(
      radius,
      radius,
      radius,
      Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor },
  )
  // Centre-crop the photo into the inner circle
  val inner = radius - border
  val scale = (2 * inner) / minOf(photo.width, photo.height)
  val shader =
      BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(
            Matrix().apply {
              postScale(scale, scale)
              postTranslate(radius - photo.width * scale / 2, radius - photo.height * scale / 2)
            }
        )
      }
  canvas.drawCircle(
      radius,
      radius,
      inner,
      Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader },
  )
  return BitmapDrawable(context.resources, pin)
}

/**
 * Replaces the pins with one per alert: the pet's photo in a circle, or a red pin without one.
 * Tapping a pin calls [onPinClick] with its alert id.
 */
private fun MapView.showAlerts(
    alerts: List<Alert>,
    photoPins: Map<String, Drawable>,
    onPinClick: (alertId: String) -> Unit,
) {
  overlays.removeAll { it is Marker }
  alerts.forEach { alert ->
    overlays.add(
        Marker(this).apply {
          position = GeoPoint(alert.lastKnownLocation.latitude, alert.lastKnownLocation.longitude)
          val photoPin = photoPins[alert.id]
          if (photoPin != null) {
            icon = photoPin
            // The circle is centred on the place the pet was last seen
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          } else {
            icon = ContextCompat.getDrawable(context, R.drawable.ic_map_pin)
            setAnchor(Marker.ANCHOR_CENTER, PIN_TIP_Y)
          }
          title = alert.petName
          infoWindow = null
          setOnMarkerClickListener { _, _ ->
            onPinClick(alert.id)
            true
          }
        }
    )
  }
  invalidate()
}
