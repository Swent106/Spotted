// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.ui.theme.PlusJakartaSans
import com.android.spotted.ui.theme.SpottedTheme
import java.io.File
import kotlin.math.log2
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
  const val MAP = "mapPicker_map"
  const val HINT = "mapPicker_hint"
  const val RADIUS_LABEL = "mapPicker_radiusLabel"
}

/** Where the map is centred while no location is chosen yet: Lausanne. */
val DefaultMapCenter = Location(latitude = 46.5197, longitude = 6.6323)

/**
 * Reusable OpenStreetMap map on which the user places a pin by tapping, optionally with a circle of
 * [radiusKm] around it. No API key is needed.
 *
 * Stateless: the chosen [location] comes from the caller, and each tap is reported through
 * [onLocationChange]. Used by Personal info, Report missing, and sighting reports. The caller sets
 * the size through [modifier].
 *
 * @param hint shown while no location is chosen.
 * @param radiusLabel shown once a location is chosen and [radiusKm] is set.
 */
@Composable
fun MapPicker(
    location: Location?,
    radiusKm: Int?,
    onLocationChange: (Location) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "Tap the map to place a pin",
    radiusLabel: (Int) -> String = { "Within $it km" },
) {
  val context = LocalContext.current
  val currentOnLocationChange by rememberUpdatedState(onLocationChange)
  val mapView = remember { createMapView(context) { tapped -> currentOnLocationChange(tapped) } }
  DisposableEffect(mapView) {
    mapView.onResume()
    onDispose {
      mapView.onPause()
      mapView.onDetach()
    }
  }
  // Keep the pin and the whole circle in view when the location or the radius changes, but not
  // on other recompositions, so the user's panning is not undone.
  val center = (location ?: DefaultMapCenter).toGeoPoint()
  LaunchedEffect(center, radiusKm) {
    mapView.controller.setZoom(radiusKm?.let { zoomFor(it).toDouble() } ?: PIN_PICKER_ZOOM)
    mapView.controller.setCenter(center)
  }

  // Read here: the circle is drawn by osmdroid, outside of Compose
  val circleColor = SpottedTheme.colors.blue
  Box(
      modifier
          .clip(RoundedCornerShape(16.dp))
          .background(SpottedTheme.colors.mapBackground)
          .testTag(MapPickerTestTags.MAP)
  ) {
    AndroidView(
        factory = { mapView },
        modifier = Modifier.matchParentSize(),
        update = { map -> map.showPin(location?.toGeoPoint(), radiusKm, circleColor) },
    )
    val (text, tag) =
        if (location == null || radiusKm == null) hint to MapPickerTestTags.HINT
        else radiusLabel(radiusKm) to MapPickerTestTags.RADIUS_LABEL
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
            Modifier.align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(SpottedTheme.colors.surface.copy(alpha = 0.95f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag(tag),
    )
  }
}

// Converts a kilometre radius from user-facing units to map units.
// The conversion keeps the circle drawing calculation consistent.
// METERS_PER_KM is local to the map implementation.
private const val METERS_PER_KM = 1000.0
private const val PIN_PICKER_ZOOM = 15.0

/** Vertical position of the pin's tip in `ic_map_pin`, as a fraction of its height (22 / 24). */
internal const val PIN_TIP_Y = 22f / 24f

/** Lowest zoom level of every map (about a continent), so a single world fills even a tablet. */
internal const val MIN_MAP_ZOOM = 3.0

/** Zoom level that fits a circle of [radiusKm] in a small map; one level per doubling. */
internal fun zoomFor(radiusKm: Int): Float = (12.0 - log2(radiusKm.toDouble())).toFloat()

private fun Location.toGeoPoint() = GeoPoint(latitude, longitude)

/** An OpenStreetMap view set up for the app; [onTap] receives each tapped point, when given. */
internal fun createMapView(context: Context, onTap: ((Location) -> Unit)? = null): MapView {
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
private fun MapView.showPin(position: GeoPoint?, radiusKm: Int?, circleColor: Color) {
  overlays.removeAll { it is Marker || it is Polygon }
  if (position != null) {
    if (radiusKm != null) {
      val circle =
          Polygon(this).apply {
            points = Polygon.pointsAsCircle(position, radiusKm * METERS_PER_KM)
            fillPaint.color = circleColor.copy(alpha = 0.15f).toArgb()
            outlinePaint.color = circleColor.toArgb()
            outlinePaint.strokeWidth = 4f
          }
      overlays.add(0, circle)
    }
    val pin =
        Marker(this).apply {
          this.position = position
          icon = ContextCompat.getDrawable(context, R.drawable.ic_map_pin)
          setAnchor(Marker.ANCHOR_CENTER, PIN_TIP_Y)
          infoWindow = null
        }
    overlays.add(if (radiusKm == null) 0 else 1, pin)
  }
  invalidate()
}
