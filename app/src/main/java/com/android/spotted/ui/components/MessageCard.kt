// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/**
 * White card with an icon in a tinted circle, a title, a text and an optional Retry button, for an
 * empty list or a failed load. The Retry button is tagged [retryTag], "<tag>_retry" unless given.
 */
@Composable
internal fun MessageCard(
    icon: Int,
    iconColor: Color,
    iconBackground: Color,
    title: String,
    text: String,
    tag: String,
    onRetry: (() -> Unit)? = null,
    retryTag: String = "${tag}_retry",
) {
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(SpottedTheme.colors.surface)
              .padding(horizontal = 20.dp, vertical = 24.dp)
              .testTag(tag),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
        Modifier.size(56.dp).clip(CircleShape).background(iconBackground),
        contentAlignment = Alignment.Center,
    ) {
      Icon(
          painterResource(icon),
          contentDescription = null,
          tint = iconColor,
          modifier = Modifier.size(24.dp),
      )
    }
    Spacer(Modifier.height(4.dp))
    Text(title, style = jakarta(17, 22f, 700, SpottedTheme.colors.ink, TextAlign.Center))
    Text(text, style = jakarta(13, 18f, 500, SpottedTheme.colors.textSecondary, TextAlign.Center))
    onRetry?.let {
      Spacer(Modifier.height(4.dp))
      Button(
          onClick = it,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.blue),
          modifier = Modifier.testTag(retryTag),
      ) {
        Text(
            stringResource(R.string.retry),
            style = jakarta(15, 20f, 700, SpottedTheme.colors.onAccent),
        )
      }
    }
  }
}
