// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.content.res.Resources
import android.graphics.DashPathEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.model.formatKm
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polygon

/**
 * The legend of the likely area, e.g. "Most likely area · 400 m": metres under 1 km (rounded to 10
 * m), then kilometres, like the other distances of the app ([formatKm]).
 */
fun likelyAreaLegend(radiusMeters: Double, resources: Resources): String =
    resources.getString(R.string.likely_area_legend, formatKm(radiusMeters / METERS_PER_KM))

/**
 * The legend shown over a map with a likely area (Figma 07 and My alert): a red dot, the same red
 * as the area, then [likelyAreaLegend]. [testTag] is on the text.
 */
@Composable
fun LikelyAreaLegend(radiusMeters: Double, testTag: String, modifier: Modifier = Modifier) {
  Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          modifier
              .clip(RoundedCornerShape(100.dp))
              .background(SpottedTheme.colors.surface)
              .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Box(Modifier.size(12.dp).clip(CircleShape).background(SpottedTheme.colors.lostRed))
    Spacer(Modifier.width(8.dp))
    // On the text, so tests read it whether or not they merge the tree
    Text(
        likelyAreaLegend(radiusMeters, LocalResources.current),
        style = jakarta(12, 16f, 600, SpottedTheme.colors.ink),
        modifier = Modifier.testTag(testTag),
    )
  }
}

/**
 * Draws [area] on this map as a light red disc with a dashed red ring, below the pins, replacing
 * the one drawn before. Removes it when [area] is null. Other overlays are left alone.
 *
 * @param color the red of the area, read from the theme by the caller (this runs outside Compose).
 */
fun MapView.showLikelyArea(area: LikelyArea?, color: Color) {
  overlays.removeAll { it is Polygon && it.id == LIKELY_AREA_OVERLAY_ID }
  if (area == null) return
  val density = resources.displayMetrics.density
  overlays.add(
      // First, so the pins are drawn over it
      0,
      Polygon(this).apply {
        id = LIKELY_AREA_OVERLAY_ID
        // In metres, so the circle keeps its real size when the user zooms
        points =
            Polygon.pointsAsCircle(
                GeoPoint(area.center.latitude, area.center.longitude),
                area.radiusMeters,
            )
        fillPaint.color = color.copy(alpha = LIKELY_AREA_FILL_ALPHA).toArgb()
        outlinePaint.color = color.toArgb()
        outlinePaint.strokeWidth = RING_WIDTH_DP * density
        outlinePaint.pathEffect =
            DashPathEffect(floatArrayOf(DASH_DP * density, GAP_DP * density), 0f)
        // Not tappable: a tap on the area would open an empty info window
        infoWindow = null
      },
  )
}

/** The id of the likely-area overlay, so it can be found among the map's overlays. */
const val LIKELY_AREA_OVERLAY_ID = "likelyArea"

/** Opacity of the area's fill: light enough to read the streets under it. */
const val LIKELY_AREA_FILL_ALPHA = 0.15f

private const val METERS_PER_KM = 1000.0
private const val RING_WIDTH_DP = 2f
private const val DASH_DP = 6f
private const val GAP_DP = 4f
