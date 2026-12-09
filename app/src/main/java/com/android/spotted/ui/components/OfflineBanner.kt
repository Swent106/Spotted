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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.ui.SyncBanner
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object OfflineBannerTestTags {
  const val BANNER = "app_offlineBanner"
}

/**
 * The app-wide banner, from the Figma frame "14b · Offline · App-wide banner", saying what [banner]
 * says: offline (with the changes that will be sent later), the changes being sent once back
 * online, then that everything is synced. [SyncBanner.Hidden] draws nothing.
 *
 * It only informs: it has no click, so taps go through to the screen below it. At least 32 dp high,
 * as in the Figma, and taller when a large font size wraps the text.
 */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier, banner: SyncBanner = SyncBanner.Offline(0)) {
  val colors = SpottedTheme.colors
  val (background, textColor) =
      when (banner) {
        is SyncBanner.Offline -> colors.warningTint to colors.warning
        is SyncBanner.Sending -> colors.blueTint to colors.blue
        SyncBanner.Synced -> colors.safeChipBackground to colors.safeChipText
        SyncBanner.Hidden -> return
      }
  Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          modifier
              .fillMaxWidth()
              .heightIn(min = 32.dp)
              .background(background, RoundedCornerShape(10.dp))
              .padding(horizontal = 14.dp, vertical = 6.dp)
              .testTag(OfflineBannerTestTags.BANNER),
  ) {
    when (banner) {
      is SyncBanner.Offline ->
          Image(
              painterResource(R.drawable.ic_warning),
              contentDescription = null,
              modifier = Modifier.size(16.dp),
          )
      is SyncBanner.Sending ->
          CircularProgressIndicator(
              color = textColor,
              strokeWidth = 2.dp,
              modifier = Modifier.size(14.dp),
          )
      else -> Unit
    }
    if (banner !is SyncBanner.Synced) Spacer(Modifier.width(10.dp))
    Text(
        syncBannerText(banner),
        style = jakarta(12, 16f, FontWeight.SemiBold, textColor),
    )
  }
}

@Composable
private fun syncBannerText(banner: SyncBanner): String =
    when (banner) {
      is SyncBanner.Offline ->
          if (banner.pendingChanges == 0) stringResource(R.string.offline_banner_text)
          else
              pluralStringResource(
                  R.plurals.offline_banner_pending,
                  banner.pendingChanges,
                  banner.pendingChanges,
              )
      is SyncBanner.Sending ->
          pluralStringResource(
              R.plurals.sync_banner_sending,
              banner.pendingChanges,
              banner.pendingChanges,
          )
      SyncBanner.Synced -> stringResource(R.string.sync_banner_synced)
      SyncBanner.Hidden -> ""
    }
