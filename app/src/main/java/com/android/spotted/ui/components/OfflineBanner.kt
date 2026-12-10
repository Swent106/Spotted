// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
}

/**
 * The app-wide "You're offline" banner, from the Figma frame "14b · Offline · App-wide banner". It
 * only informs: it has no click, so taps go through to the screen below it. At least 32 dp high, as
 * in the Figma, and taller when a large font size wraps the text.
 */
@Composable
fun OfflineBanner(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.offline_banner_text),
) {
  Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          modifier
              .fillMaxWidth()
              .heightIn(min = 32.dp)
              .background(SpottedTheme.colors.warningTint, RoundedCornerShape(10.dp))
              .padding(horizontal = 14.dp, vertical = 6.dp)
              .testTag(OfflineBannerTestTags.BANNER),
  ) {
    Image(
        painterResource(R.drawable.ic_warning),
        contentDescription = null,
        modifier = Modifier.size(16.dp),
    )
    Spacer(Modifier.width(10.dp))
    Text(
        text,
        style = jakarta(12, 16f, FontWeight.SemiBold, SpottedTheme.colors.warning),
    )
  }
}
