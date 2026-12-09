// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.ui.components.PIN_TIP_Y
import com.android.spotted.ui.components.createMapView
import com.android.spotted.ui.components.showLikelyArea
import com.android.spotted.ui.map.loadPhotoPin
import com.android.spotted.ui.theme.SpottedTheme
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * The map at the top of Alert detail (Figma 07): the pet's photo where it was last seen (a red pin
 * without one), a numbered pin per sighting, and the likely area. Centred on the last seen place;
 * the user can pan and zoom.
 *
 * @param numbers the number of each sighting, by sighting ID, the same as in the list.
 */
@Composable
internal fun AlertDetailMap(
    lastSeen: Location,
    sightings: List<Sighting>,
    numbers: Map<String, Int>,
    likelyArea: LikelyArea?,
    petPhotoUrl: String?,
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
  // Centre when the place changes, not on every recomposition, so the user's panning stays
  LaunchedEffect(lastSeen) {
    mapView.controller.setZoom(ALERT_DETAIL_MAP_ZOOM)
    mapView.controller.setCenter(GeoPoint(lastSeen.latitude, lastSeen.longitude))
  }
  // Read here: the pins and the area are drawn by osmdroid, outside of Compose
  val red = SpottedTheme.colors.lostRed
  val blue = SpottedTheme.colors.blue.toArgb()
  val pinBackground = SpottedTheme.colors.surface.toArgb()
  val sightingPins =
      remember(numbers, blue, pinBackground) {
        numbers.mapValues { (_, number) -> numberedPin(context, number, blue, pinBackground) }
      }
  // The pet's photo as a round pin, loaded once; the red pin until then, without one, or on failure
  var petPin by remember { mutableStateOf<Drawable?>(null) }
  LaunchedEffect(petPhotoUrl, red) {
    petPin = petPhotoUrl?.let { loadPhotoPin(context, it, PET_PHOTO_PIN_DP, red.toArgb()) }
  }
  AndroidView(
      factory = { mapView },
      modifier = modifier,
      update = { map ->
        map.showLikelyArea(likelyArea, red)
        map.showPins(lastSeen, sightings, sightingPins, petPin)
      },
  )
}

/** Replaces the pins: one per sighting, then the pet's on top: [petPin], or the red pin. */
private fun MapView.showPins(
    lastSeen: Location,
    sightings: List<Sighting>,
    sightingPins: Map<String, Drawable>,
    petPin: Drawable?,
) {
  overlays.removeAll { it is Marker }
  sightings.forEach { sighting ->
    val pin = sightingPins[sighting.id] ?: return@forEach
    overlays.add(
        Marker(this).apply {
          id = sightingPinId(sighting.id)
          position = GeoPoint(sighting.location.latitude, sighting.location.longitude)
          icon = pin
          setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          infoWindow = null
        }
    )
  }
  overlays.add(
      Marker(this).apply {
        id = PET_PIN_ID
        position = GeoPoint(lastSeen.latitude, lastSeen.longitude)
        if (petPin != null) {
          // A round photo: centred on the place
          icon = petPin
          setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        } else {
          // The red pin: its tip on the place
          icon = ContextCompat.getDrawable(context, R.drawable.ic_map_pin)
          setAnchor(Marker.ANCHOR_CENTER, PIN_TIP_Y)
        }
        infoWindow = null
      }
  )
  invalidate()
}

/** A sighting's pin (Figma 07): its [number] in [color], in a [background] circle with a ring. */
private fun numberedPin(context: Context, number: Int, color: Int, background: Int): Drawable {
  val metrics = context.resources.displayMetrics
  val sizePx = (PIN_DP * metrics.density).toInt()
  val radius = sizePx / 2f
  val pin = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(pin)
  canvas.drawCircle(
      radius,
      radius,
      radius,
      Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color },
  )
  canvas.drawCircle(
      radius,
      radius,
      radius - RING_DP * metrics.density,
      Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = background },
  )
  val text =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TEXT_SP, metrics)
      }
  // Vertically centred: the baseline sits half the text's height below the centre
  canvas.drawText("$number", radius, radius - (text.descent() + text.ascent()) / 2, text)
  return BitmapDrawable(context.resources, pin)
}

/** The id of the pin of the place the pet was last seen, among the map's overlays. */
internal const val PET_PIN_ID = "pet"

/** The id of the pin of the sighting [sightingId], among the map's overlays. */
internal fun sightingPinId(sightingId: String) = "sighting_$sightingId"

private const val ALERT_DETAIL_MAP_ZOOM = 15.0
/** The same size as the photo pins of the alerts map. */
internal const val PET_PHOTO_PIN_DP = 44
private const val PIN_DP = 30
private const val RING_DP = 2f
private const val TEXT_SP = 13f
