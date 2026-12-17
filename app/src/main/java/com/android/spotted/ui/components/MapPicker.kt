// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.ColorMatrixColorFilter
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.ui.theme.PlusJakartaSans
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import java.io.File
import kotlin.math.log2
import kotlin.math.round
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

/** Test tags used by UI tests to find the elements of the [MapPicker]. */
object MapPickerTestTags {
  /** The preview shown in the form. */
  const val MAP = "mapPicker_map"
  const val HINT = "mapPicker_hint"
  const val RADIUS_LABEL = "mapPicker_radiusLabel"
  /** The button on the preview that opens the map in full screen. */
  const val EXPAND = "mapPicker_expand"
  /** The map opened in full screen from the preview. */
  const val FULL_SCREEN = "mapPicker_fullScreen"
  const val FULL_SCREEN_TITLE = "mapPicker_fullScreenTitle"
  const val FULL_SCREEN_HINT = "mapPicker_fullScreenHint"
  const val DONE = "mapPicker_done"
}

/** Where the map is centred while no location is chosen yet: Lausanne. */
val DefaultMapCenter = Location(latitude = 46.5197, longitude = 6.6323)

/** "Within 3 km", the default [MapPicker] radius label. */
private fun withinKm(resources: Resources): (Int) -> String = { km ->
  resources.getString(R.string.map_picker_within_km, km)
}

/**
 * Reusable OpenStreetMap map on which the user places a pin, with a circle of [radiusKm] around it.
 * No API key is needed.
 *
 * In the form it is a preview: a tap places the pin there, a drag scrolls the page (#540), and its
 * expand button opens the map in full screen (Figma 04b), where one finger moves the map, a tap
 * places the pin and Done closes it.
 *
 * Stateless: the chosen [location] comes from the caller, and each tap is reported through
 * [onLocationChange]. Used by Personal info (home location), Report missing (last known location of
 * the pet), Report a sighting and the found form. The caller sets the size of the preview through
 * [modifier].
 *
 * @param radiusKm radius of the circle around the pin; with 0, no circle is drawn and the map is
 *   zoomed in on the pin.
 * @param title shown above the full-screen map.
 * @param hint shown on the preview while no location is chosen, and under [title].
 * @param radiusLabel shown once a location is chosen, built from [radiusKm].
 */
@Composable
fun MapPicker(
    location: Location?,
    radiusKm: Int,
    onLocationChange: (Location) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    hint: String = stringResource(R.string.map_picker_hint),
    radiusLabel: (Int) -> String = withinKm(LocalResources.current),
) {
  var isFullScreen by rememberSaveable { mutableStateOf(false) }
  // The preview's view, to turn a tap on the box above it into a place on the map
  var previewMap by remember { mutableStateOf<MapView?>(null) }
  val label = if (location == null || radiusKm == 0) null else radiusLabel(radiusKm)
  Box(
      modifier
          .clip(RoundedCornerShape(16.dp))
          .background(SpottedTheme.colors.mapBackground)
          .testTag(MapPickerTestTags.MAP)
  ) {
    PinMap(
        location,
        radiusKm,
        zoomFor(radiusKm),
        onTap = null,
        cameraFollowsLocation = true,
        Modifier.matchParentSize(),
        onMapView = { previewMap = it },
    )
    val corner = Modifier.align(Alignment.BottomStart).padding(10.dp)
    if (label == null) MapLabel(hint, MapPickerTestTags.HINT, corner)
    else MapLabel(label, MapPickerTestTags.RADIUS_LABEL, corner)
    // Covers the map, so a drag scrolls the page instead of moving the page and the map at once
    // (#540). It only takes taps, and places the pin where the map was tapped.
    Box(
        Modifier.matchParentSize().pointerInput(onLocationChange) {
          detectTapGestures { offset ->
            previewMap?.let { map ->
              val tapped = map.projection.fromPixels(offset.x.toInt(), offset.y.toInt())
              onLocationChange(Location(tapped.latitude, tapped.longitude))
            }
          }
        }
    )
    // Above the box that places the pin, so a tap on it opens the full screen instead (#665)
    ExpandButton(onClick = { isFullScreen = true }, Modifier.align(Alignment.TopEnd))
  }
  if (isFullScreen) {
    FullScreenMap(
        location = location,
        radiusKm = radiusKm,
        onLocationChange = onLocationChange,
        title = title,
        hint = hint,
        label = label,
        onDone = { isFullScreen = false },
    )
  }
}

/**
 * The map in full screen (Figma 04b). A dialog rather than a new screen, so the caller needs no
 * route and keeps receiving each tap; the system Back closes it like [onDone].
 */
@Composable
private fun FullScreenMap(
    location: Location?,
    radiusKm: Int,
    onLocationChange: (Location) -> Unit,
    title: String,
    hint: String,
    label: String?,
    onDone: () -> Unit,
) {
  val colors = SpottedTheme.colors
  Dialog(
      onDismissRequest = onDone,
      properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
        Modifier.fillMaxSize()
            .background(colors.mapBackground)
            .testTag(MapPickerTestTags.FULL_SCREEN)
    ) {
      PinMap(
          location,
          radiusKm,
          fullScreenZoomFor(radiusKm),
          onTap = onLocationChange,
          cameraFollowsLocation = false,
          Modifier.fillMaxSize(),
      )
      Column(
          Modifier.align(Alignment.TopCenter)
              .fillMaxWidth()
              .padding(20.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(colors.surface)
              .padding(horizontal = 16.dp, vertical = 8.dp)
      ) {
        Text(
            title,
            style = jakarta(17, 22f, FontWeight.ExtraBold, colors.ink),
            modifier = Modifier.testTag(MapPickerTestTags.FULL_SCREEN_TITLE),
        )
        Text(
            hint,
            style = jakarta(12, 16f, FontWeight.Medium, colors.textSecondary),
            modifier = Modifier.testTag(MapPickerTestTags.FULL_SCREEN_HINT),
        )
      }
      Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(20.dp),
      ) {
        label?.let { MapLabel(it, testTag = null, Modifier) }
        Button(
            onClick = onDone,
            shape = RoundedCornerShape(14.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = colors.blue,
                    contentColor = colors.onAccent,
                ),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag(MapPickerTestTags.DONE),
        ) {
          Text(
              stringResource(R.string.map_picker_done),
              style = jakarta(15, 20f, FontWeight.Bold, colors.onAccent),
          )
        }
      }
    }
  }
}

/**
 * The map itself, with the pin and its circle, shown at [zoom]; [onTap] receives each tapped point,
 * when given. [onMapView] receives the underlying view once it is created.
 */
@Composable
private fun PinMap(
    location: Location?,
    radiusKm: Int,
    zoom: Float,
    onTap: ((Location) -> Unit)?,
    cameraFollowsLocation: Boolean,
    modifier: Modifier,
    onMapView: (MapView) -> Unit = {},
) {
  val mapView = rememberMapView(onTap)
  // The preview follows the location and the radius, so the pin and the whole circle stay in
  // view. The full-screen map is placed once when it opens: re-centring it on each tap would undo
  // the user's zoom and panning.
  val center = (location ?: DefaultMapCenter).toGeoPoint()
  LaunchedEffect(
      mapView,
      if (cameraFollowsLocation) center else null,
      if (cameraFollowsLocation) zoom else null,
  ) {
    mapView.controller.setZoom(zoom.toDouble())
    mapView.controller.setCenter(center)
  }
  LaunchedEffect(mapView) { onMapView(mapView) }
  // Read here: the circle is drawn by osmdroid, outside of Compose
  val circleColor = SpottedTheme.colors.blue
  AndroidView(
      factory = { if (onTap == null) mapView.apply { ignoreTouches() } else mapView },
      modifier = modifier,
      update = { map -> map.showPin(location?.toGeoPoint(), radiusKm, circleColor) },
  )
}

/** For the preview: its taps are handled by the Compose box and button above the map. */
@SuppressLint("ClickableViewAccessibility") // the expand button is the labelled element
private fun MapView.ignoreTouches() = setOnTouchListener { _, _ -> true }

/** The hint or the radius in a small pill over the map. */
@Composable
private fun MapLabel(text: String, testTag: String?, modifier: Modifier) {
  Text(
      text,
      style =
          TextStyle(
              fontSize = 11.sp,
              lineHeight = 14.sp,
              fontFamily = PlusJakartaSans,
              fontWeight = FontWeight.SemiBold,
              color = SpottedTheme.colors.ink,
          ),
      modifier =
          modifier
              .clip(RoundedCornerShape(100.dp))
              .background(SpottedTheme.colors.surface.copy(alpha = 0.95f))
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
  )
}

/**
 * Opens the preview in full screen: a 32 dp circle, inside a 48 dp touch area, so it is easy to tap
 * without placing the pin, and 8 dp from the preview's corner.
 */
@Composable
private fun ExpandButton(onClick: () -> Unit, modifier: Modifier) {
  Box(
      modifier
          .minimumInteractiveComponentSize()
          .size(32.dp)
          .clip(CircleShape)
          .background(SpottedTheme.colors.surface)
          .clickable(role = Role.Button, onClick = onClick)
          .testTag(MapPickerTestTags.EXPAND),
      contentAlignment = Alignment.Center,
  ) {
    Icon(
        painterResource(R.drawable.ic_open_in_full),
        contentDescription = stringResource(R.string.map_picker_open_full_screen),
        tint = SpottedTheme.colors.ink,
        modifier = Modifier.size(16.dp),
    )
  }
}

// Converts a kilometre radius from user-facing units to map units.
// The conversion keeps the circle drawing calculation consistent.
// METERS_PER_KM is local to the map implementation.
private const val METERS_PER_KM = 1000.0
/** Zoom level of a map without a circle (a radius of 0): a few streets around the pin. */
internal const val PIN_PICKER_ZOOM = 15f

/** Vertical position of the pin's tip in `ic_map_pin`, as a fraction of its height (22 / 24). */
internal const val PIN_TIP_Y = 22f / 24f

/** Lowest zoom level of every map (about a continent), so a single world fills even a tablet. */
internal const val MIN_MAP_ZOOM = 3.0

/**
 * Zoom level that fits a circle of [radiusKm] in a small map; one level per doubling. Without a
 * circle, [PIN_PICKER_ZOOM] (log2 of 0 would zoom in without end).
 */
internal fun zoomFor(radiusKm: Int): Float =
    if (radiusKm <= 0) PIN_PICKER_ZOOM else (12.0 - log2(radiusKm.toDouble())).toFloat()

/**
 * Zoom level of the full-screen map: 1.5 levels closer than [zoomFor], so the circle fills about
 * half its width (Figma 04b), rounded to a whole level because osmdroid stretches the tiles of the
 * level below for the fraction (11.9 drew level 11 at x1.9, blurry). Without a circle,
 * [PIN_PICKER_ZOOM], like the preview.
 */
internal fun fullScreenZoomFor(radiusKm: Int): Float =
    if (radiusKm <= 0) PIN_PICKER_ZOOM else round(zoomFor(radiusKm) + 1.5f)

private fun Location.toGeoPoint() = GeoPoint(latitude, longitude)

/**
 * Turns the light OpenStreetMap tiles into a night map: grey and inverted, so the land is dark and
 * the names are light, and a bit softened (from 230 down to 26, not pure white and black).
 */
private fun nightMapFilter(): ColorMatrixColorFilter {
  // Each output channel is 230 - 0.8 x the tile's luminance
  val row = floatArrayOf(-0.8f * 0.213f, -0.8f * 0.715f, -0.8f * 0.072f, 0f, 230f)
  return ColorMatrixColorFilter(row + row + row + floatArrayOf(0f, 0f, 0f, 1f, 0f))
}

/**
 * The map of every screen: an OpenStreetMap view that is dark when the app is
 * ([SpottedTheme.isDark], which can differ from the phone's theme), and that is paused and released
 * with the screen. [onTap] receives each tapped point; whether it is given is read once, when the
 * map is created.
 */
@Composable
internal fun rememberMapView(onTap: ((Location) -> Unit)? = null): MapView {
  val context = LocalContext.current
  val darkTheme = SpottedTheme.isDark
  val currentOnTap by rememberUpdatedState(onTap)
  val mapView = remember {
    val tapListener: ((Location) -> Unit)? =
        if (onTap == null) null else { tapped -> currentOnTap?.invoke(tapped) }
    createMapView(context, darkTheme, tapListener)
  }
  DisposableEffect(mapView) {
    mapView.onResume()
    onDispose {
      mapView.onPause()
      mapView.onDetach()
    }
  }
  return mapView
}

/**
 * Creates the view of [rememberMapView], with dark tiles in [darkTheme]. Screens use
 * [rememberMapView], so that no map stays bright in dark theme; only tests call this directly.
 */
@VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
internal fun createMapView(
    context: Context,
    darkTheme: Boolean = false,
    onTap: ((Location) -> Unit)? = null,
): MapView {
  Configuration.getInstance().apply {
    // OpenStreetMap's tile servers require an identifying user agent.
    userAgentValue = context.packageName
    osmdroidBasePath = File(context.cacheDir, "osmdroid")
    osmdroidTileCache = File(osmdroidBasePath, "tiles")
  }
  return MapView(context).apply {
    setTileSource(TileSourceFactory.MAPNIK)
    setMultiTouchControls(true)
    isTilesScaledToDpi = true
    if (darkTheme) overlayManager.tilesOverlay.setColorFilter(nightMapFilter())
    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    // A single world: when zoomed out, repeated copies drew each pin on another copy as the map
    // moved, so pins appeared more than once and jumped between them
    isHorizontalMapRepetitionEnabled = false
    isVerticalMapRepetitionEnabled = false
    // Panning stops at the edges of the world, and zooming out stops before it gets smaller
    // than the map
    val world = MapView.getTileSystem()
    setScrollableAreaLimitLatitude(world.maxLatitude, world.minLatitude, 0)
    setScrollableAreaLimitLongitude(world.minLongitude, world.maxLongitude, 0)
    setMinZoomLevel(MIN_MAP_ZOOM)
    if (onTap == null) return@apply
    overlays.add(
        MapEventsOverlay(
            object : MapEventsReceiver {
              override fun singleTapConfirmedHelper(point: GeoPoint): Boolean {
                onTap(Location(point.latitude, point.longitude))
                return true
              }

              override fun longPressHelper(point: GeoPoint) = false
            }
        )
    )
  }
}

/**
 * Replaces the pin and the radius circle. They are drawn below the tap overlay, so tapping inside
 * the circle still moves the pin.
 */
private fun MapView.showPin(position: GeoPoint?, radiusKm: Int, circleColor: Color) {
  overlays.removeAll { it is Marker || it is Polygon }
  if (position != null) {
    val pin =
        Marker(this).apply {
          this.position = position
          icon = ContextCompat.getDrawable(context, R.drawable.ic_map_pin)
          setAnchor(Marker.ANCHOR_CENTER, PIN_TIP_Y)
          infoWindow = null
        }
    if (radiusKm > 0) {
      val circle =
          Polygon(this).apply {
            points = Polygon.pointsAsCircle(position, radiusKm * METERS_PER_KM)
            fillPaint.color = circleColor.copy(alpha = 0.15f).toArgb()
            outlinePaint.color = circleColor.toArgb()
            outlinePaint.strokeWidth = 4f
          }
      overlays.add(0, circle)
      overlays.add(1, pin)
    } else {
      overlays.add(pin)
    }
  }
  invalidate()
}
