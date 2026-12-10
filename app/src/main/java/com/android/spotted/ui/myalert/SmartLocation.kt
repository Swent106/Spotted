// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.util.TypedValue
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.smartlocation.Confidence
import com.android.spotted.model.smartlocation.SmartLocationSuggestion
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import org.osmdroid.views.MapView

/** Test tags of Smart location on My alert (Figma M3 "20 · My alert · Smart location"). */
object SmartLocationTestTags {
  const val BUTTON = "myAlert_smartLocationButton"
  const val CARD = "myAlert_smartLocationReason"
  const val FAILED = "myAlert_smartLocationFailed"
  const val RETRY = "myAlert_smartLocationRetry"
}

/** What the Smart location button over the map shows, see [smartLocationButtonOf]. */
data class SmartLocationButton(
    val label: String,
    val mode: Mode,
) {
  enum class Mode {
    /** ✦ and the label; tapping asks. */
    ASK,
    /** A spinner; tapping does nothing. */
    LOADING,
    /** ↻ "Update": the suggestion is out of date. */
    UPDATE,
  }
}

/**
 * The button for [state], or null when it is hidden: no likely area (no confirmed sighting yet), or
 * an alert that can't be asked about any more (closed) and has no request running.
 */
fun smartLocationButtonOf(state: MyAlertUiState): SmartLocationButton? {
  if (state.likelyArea == null) return null
  val smartLocation = state.smartLocation
  if (smartLocation is SmartLocationState.Loading) {
    return SmartLocationButton("Finding a likely spot…", SmartLocationButton.Mode.LOADING)
  }
  if (!state.canAskSmartLocation) return null
  return when {
    state.isSmartLocationStale -> SmartLocationButton("Update", SmartLocationButton.Mode.UPDATE)
    smartLocation is SmartLocationState.Suggested ->
        SmartLocationButton("Ask again", SmartLocationButton.Mode.ASK)
    else -> SmartLocationButton("Smart location", SmartLocationButton.Mode.ASK)
  }
}

/**
 * Where to draw the "Likely spot" pin, and whether it is out of date; null without a suggestion.
 */
data class SmartSpot(val location: Location, val isStale: Boolean)

fun smartSpotOf(state: MyAlertUiState): SmartSpot? =
    (state.smartLocation as? SmartLocationState.Suggested)?.let {
      SmartSpot(it.suggestion.place.location, state.isSmartLocationStale)
    }

/** The card's title: the place's name, or what it is when it has none ("A field"). */
fun smartLocationTitle(place: Place): String =
    place.name
        ?: when (place.kind) {
          PlaceKind.PARK -> "A park"
          PlaceKind.GARDEN -> "A garden"
          PlaceKind.FIELD -> "A field"
          PlaceKind.WOOD -> "A wood"
          PlaceKind.WATER -> "Water"
          PlaceKind.BUSY_ROAD -> "A busy road"
          PlaceKind.RESIDENTIAL -> "A residential area"
        }

/** "Medium confidence". */
fun confidenceLabel(confidence: Confidence): String =
    "${confidence.name.lowercase().replaceFirstChar { it.uppercase() }} confidence"

/** The purple pill over the map (Figma "Button · Smart location"). */
@Composable
internal fun SmartLocationButtonPill(
    button: SmartLocationButton,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
  val colors = SpottedTheme.colors
  val shape = RoundedCornerShape(22.dp)
  Row(
      modifier =
          modifier
              .height(44.dp)
              .shadow(4.dp, shape)
              .clip(shape)
              .background(colors.smartTint)
              .border(1.dp, colors.smartAccent, shape)
              .clickable(
                  enabled = button.mode != SmartLocationButton.Mode.LOADING,
                  role = Role.Button,
                  onClick = onClick,
              )
              .padding(horizontal = 16.dp)
              .testTag(SmartLocationTestTags.BUTTON),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    when (button.mode) {
      SmartLocationButton.Mode.LOADING ->
          CircularProgressIndicator(
              modifier = Modifier.size(16.dp).padding(2.dp),
              color = colors.onSmartTint,
              trackColor = colors.onSmartTint.copy(alpha = 0.25f),
              strokeWidth = 2.dp,
          )
      SmartLocationButton.Mode.UPDATE -> SmartIcon(R.drawable.ic_refresh, 16)
      SmartLocationButton.Mode.ASK -> SmartIcon(R.drawable.ic_sparkle, 16)
    }
    Text(button.label, style = jakarta(14, 20f, 600, colors.onSmartTint))
  }
}

/** The suggestion in the sheet (Figma "Card · Smart location"), with a note when out of date. */
@Composable
internal fun SmartLocationCard(suggestion: SmartLocationSuggestion, isStale: Boolean) {
  val colors = SpottedTheme.colors
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.smartTint)
              .padding(14.dp)
              .testTag(SmartLocationTestTags.CARD),
      verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (isStale) {
      Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SmartIcon(R.drawable.ic_refresh, 14)
        Text(
            "New sighting since this suggestion",
            style = jakarta(12, 17f, 500, colors.onSmartTint),
        )
      }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      SmartIcon(R.drawable.ic_sparkle, 16)
      Text(
          "Smart location",
          style = jakarta(13, 18f, 600, colors.onSmartTint),
          modifier = Modifier.weight(1f),
      )
      Text(
          confidenceLabel(suggestion.confidence),
          style = jakarta(11, 15f, 500, colors.onSmartTint),
          modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                  .background(colors.surface)
                  .padding(horizontal = 8.dp, vertical = 3.dp),
      )
    }
    Text(smartLocationTitle(suggestion.place), style = jakarta(15, 21f, 600, colors.ink))
    Text(suggestion.reason, style = jakarta(13, 18f, 400, colors.textSecondary))
    Text("AI suggestion, not a certainty", style = jakarta(12, 17f, 400, colors.textSecondary))
  }
}

/** Figma "Card · Smart location failed": the message and "Try again". */
@Composable
internal fun SmartLocationFailedCard(message: String, onRetry: () -> Unit) {
  val colors = SpottedTheme.colors
  Row(
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.errorTint)
              .padding(horizontal = 14.dp, vertical = 12.dp)
              .testTag(SmartLocationTestTags.FAILED),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(colors.error),
        contentAlignment = Alignment.Center,
    ) {
      Icon(
          painterResource(R.drawable.ic_exclamation),
          contentDescription = null,
          tint = colors.onAccent,
          modifier = Modifier.size(20.dp),
      )
    }
    Text(message, style = jakarta(13, 18f, 500, colors.error), modifier = Modifier.weight(1f))
    Text(
        "Try again",
        style = jakarta(13, 18f, 600, colors.error),
        modifier =
            Modifier.clickable(role = Role.Button, onClick = onRetry)
                .testTag(SmartLocationTestTags.RETRY),
    )
  }
}

@Composable
private fun SmartIcon(@DrawableRes icon: Int, sizeDp: Int) {
  Icon(
      painterResource(icon),
      contentDescription = null,
      tint = SpottedTheme.colors.onSmartTint,
      modifier = Modifier.size(sizeDp.dp),
  )
}

/** Colours of the "Likely spot" pin, read from the theme (osmdroid draws outside of Compose). */
internal data class SmartPinColors(
    val accent: Int,
    val onTint: Int,
    val surface: Int,
    val white: Int,
)

/**
 * Figma "Marker · Likely spot": a purple circle with a ring and white sparkles, and its label under
 * it ("Likely spot", or "Out of date", faded). Returns the icon and where the circle's centre is
 * (the point on the map), as fractions of its size.
 */
internal fun MapView.smartSpotPin(
    isStale: Boolean,
    colors: SmartPinColors,
): Triple<BitmapDrawable, Float, Float> {
  val dp = resources.displayMetrics.density
  val label = if (isStale) "Out of date" else "Likely spot"
  val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics)
        typeface = Typeface.DEFAULT_BOLD
        color = colors.onTint
        textAlign = Paint.Align.CENTER
      }
  val labelWidth = textPaint.measureText(label) + 16 * dp
  val labelHeight = 21 * dp
  // Room for the shadow around the 40 dp circle (Figma: blur 3, offset 2)
  val circleBox = 52 * dp
  val width = maxOf(circleBox, labelWidth)
  val height = 46 * dp + labelHeight + 4 * dp
  val bitmap = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val cx = width / 2
  val cy = 20 * dp + 4 * dp
  val paint = Paint(Paint.ANTI_ALIAS_FLAG)

  paint.color = colors.accent
  paint.setShadowLayer(6 * dp, 0f, 2 * dp, SHADOW_COLOR)
  canvas.drawCircle(cx, cy, 18.5f * dp, paint)
  paint.clearShadowLayer()
  paint.style = Paint.Style.STROKE
  paint.strokeWidth = 3 * dp
  paint.color = colors.surface
  canvas.drawCircle(cx, cy, 18.5f * dp, paint)

  ContextCompat.getDrawable(context, R.drawable.ic_sparkle)?.mutate()?.let { sparkle ->
    sparkle.setTint(colors.white)
    val half = 10 * dp
    sparkle.setBounds(
        (cx - half).toInt(),
        (cy - half).toInt(),
        (cx + half).toInt(),
        (cy + half).toInt(),
    )
    sparkle.draw(canvas)
  }

  val top = cy + 22 * dp
  paint.style = Paint.Style.FILL
  paint.color = colors.surface
  canvas.drawRoundRect(
      RectF(cx - labelWidth / 2, top, cx + labelWidth / 2, top + labelHeight),
      10 * dp,
      10 * dp,
      paint,
  )
  canvas.drawText(
      label,
      cx,
      top + labelHeight / 2 - (textPaint.descent() + textPaint.ascent()) / 2,
      textPaint,
  )

  val drawable = BitmapDrawable(resources, bitmap)
  if (isStale) drawable.alpha = STALE_ALPHA
  return Triple(drawable, cx / width, cy / height)
}

/** 25 % black, the Figma drop shadow. */
private const val SHADOW_COLOR = 0x40000000
/** 55 % of 255: the out-of-date pin is faded (Figma opacity 55 %). */
private const val STALE_ALPHA = 140
