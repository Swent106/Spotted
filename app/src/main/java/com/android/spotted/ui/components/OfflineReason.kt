// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/**
 * Why an action is disabled while the phone is offline, e.g. "Needs a connection: votes are counted
 * on the server". Shown next to the disabled button, the same way on every screen.
 */
@Composable
fun OfflineReason(text: String, testTag: String, modifier: Modifier = Modifier) {
  Text(
      text,
      style = jakarta(12, 16f, 600, SpottedTheme.colors.warning),
      modifier =
          modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(SpottedTheme.colors.warningTint)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag(testTag),
  )
}
