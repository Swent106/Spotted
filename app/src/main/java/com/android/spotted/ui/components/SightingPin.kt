// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.util.TypedValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import org.osmdroid.views.MapView

// A sighting's number, on the map and in the list, the same on My alert and Alert detail.

/**
 * The sighting's number, in the same blue ring as its pin on the map ([sightingPin]). [testTag] is
 * on the number, so tests can read it.
 */
@Composable
internal fun NumberPin(number: Int, testTag: String? = null) {
  Box(
      Modifier.size(30.dp)
          .clip(CircleShape)
          .background(SpottedTheme.colors.surface)
          .border(2.dp, SpottedTheme.colors.blue, CircleShape),
      contentAlignment = Alignment.Center,
  ) {
    Text(
        "$number",
        style = jakarta(12, 16f, 800, SpottedTheme.colors.blueText),
        modifier = testTag?.let { Modifier.testTag(it) } ?: Modifier,
    )
  }
}

/**
 * Figma "Pin 1": the number in a [fill] circle with a [blue] ring, and a blue badge at the top
 * right with an arrow turned to [heading] when it is known. Returns the icon and where its circle's
 * centre is (the point on the map), as fractions of its size.
 */
internal fun MapView.sightingPin(
    number: Int,
    heading: Int?,
    blue: Int,
    fill: Int,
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

  canvas.drawCircle(cx, cy, radius - ring / 2, paint.apply { color = fill })
  paint.apply {
    style = Paint.Style.STROKE
    strokeWidth = ring
    color = blue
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
    canvas.drawCircle(bx, by, badgeRadius, paint.apply { color = blue })
    // An arrow pointing north, then turned to the heading
    canvas.rotate(it.toFloat(), bx, by)
    paint.apply {
      style = Paint.Style.STROKE
      strokeWidth = 1.5f * dp
      strokeCap = Paint.Cap.ROUND
      color = fill
    }
    val arm = badgeRadius / 2
    canvas.drawLine(bx, by + arm, bx, by - arm, paint)
    canvas.drawLine(bx - arm * 0.6f, by - arm * 0.4f, bx, by - arm, paint)
    canvas.drawLine(bx + arm * 0.6f, by - arm * 0.4f, bx, by - arm, paint)
  }
  return Triple(BitmapDrawable(resources, bitmap), cx / width, cy / height)
}

private const val PIN_DP = 30f
private const val BADGE_DP = 20f
private const val BADGE_LEFT_DP = 28f
private const val BADGE_ABOVE_DP = 14f
