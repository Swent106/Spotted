// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object OfflineBannerTestTags {
  const val BANNER = "app_offlineBanner"
  const val WARNING_ICON = "app_offlineBanner_warningIcon"
  const val PROGRESS = "app_offlineBanner_progress"
}

/** How an [OfflineBanner] looks: what it says decides how much it should catch the eye. */
enum class BannerStyle {
  /** Amber, with a warning sign: offline, changes waiting, or a change the server refused. */
  Warning,

  /** The colours of a card, with a spinner: the phone is back online and sends what waited. */
  Neutral,
}

/**
 * The app-wide banner, from the Figma frames "14b · Offline · App-wide banner"
 * ([BannerStyle.Warning]) and "14c · Sync · Sending changes" ([BannerStyle.Neutral]). It only
 * informs: it has no click, so taps go through to the screen below it. At least 32 dp high, as in
 * the Figma, and taller when a large font size wraps the text.
 */
@Composable
fun OfflineBanner(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.offline_banner_text),
    style: BannerStyle = BannerStyle.Warning,
) {
  val colors = SpottedTheme.colors
  val shape = RoundedCornerShape(10.dp)
  val (background, textColor) =
      when (style) {
        BannerStyle.Warning -> colors.warningTint to colors.warning
        BannerStyle.Neutral -> colors.surface to colors.textSecondary
      }
  // A white card on the light screen background needs an edge, like the tab bar
  val edge =
      if (style == BannerStyle.Neutral) Modifier.border(1.dp, colors.tabBarBorder, shape)
      else Modifier
  Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          modifier
              .fillMaxWidth()
              .heightIn(min = 32.dp)
              .background(background, shape)
              .then(edge)
              .padding(horizontal = 14.dp, vertical = 6.dp)
              .testTag(OfflineBannerTestTags.BANNER),
  ) {
    when (style) {
      BannerStyle.Warning ->
          Image(
              painterResource(R.drawable.ic_warning),
              contentDescription = null,
              modifier = Modifier.size(16.dp).testTag(OfflineBannerTestTags.WARNING_ICON),
          )
      BannerStyle.Neutral ->
          // The text already says what happens, so the spinner has no label of its own
          CircularProgressIndicator(
              color = colors.blue,
              strokeWidth = 2.dp,
              modifier = Modifier.size(16.dp).testTag(OfflineBannerTestTags.PROGRESS),
          )
    }
    Spacer(Modifier.width(10.dp))
    Text(text, style = jakarta(12, 16f, FontWeight.SemiBold, textColor))
  }
}
