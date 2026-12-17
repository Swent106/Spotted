// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.model.alert.Alert
import com.android.spotted.ui.components.avatarKind
import com.android.spotted.ui.components.labelRes
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/**
 * Horizontal carousel of lost pets, from the Figma frame "05 · Home". Tapping a card calls
 * [onAlertClick] with its alert id; its "I have seen this pet" button calls [onSeenPetClick].
 *
 * @param alerts the cards, in the order to show them.
 * @param nowMillis time used for "Lost 2 h ago" and the pet's age.
 * @param distanceTexts "600 m away" of each alert, by alert id; a card without one shows no
 *   distance.
 * @param sightingCounts number of sightings of each alert, by alert id; a card without one shows no
 *   count.
 * @param contentPadding space before the first card and after the last one, so the carousel can run
 *   to the screen edges.
 */
@Composable
fun AlertCarousel(
    alerts: List<Alert>,
    nowMillis: Long,
    distanceTexts: Map<String, String>,
    sightingCounts: Map<String, Int>,
    onAlertClick: (alertId: String) -> Unit,
    onSeenPetClick: (alertId: String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
  val resources = LocalResources.current
  LazyRow(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      contentPadding = contentPadding,
      modifier = modifier.fillMaxWidth().testTag(HomeScreenTestTags.ALERT_CAROUSEL),
  ) {
    items(alerts, key = { it.id }) { alert ->
      AlertCarouselCard(
          alert,
          nowMillis,
          whereText(distanceTexts[alert.id], sightingCounts[alert.id], resources),
          onAlertClick,
          onSeenPetClick,
      )
    }
  }
}

/**
 * One card: the photo across the top, the name and "Lost 2 h ago", "Cat · 3 yrs · Male", "600 m
 * away · 3 sightings" when known, and "I have seen this pet".
 */
@Composable
private fun AlertCarouselCard(
    alert: Alert,
    nowMillis: Long,
    whereText: String?,
    onAlertClick: (alertId: String) -> Unit,
    onSeenPetClick: (alertId: String) -> Unit,
) {
  val colors = SpottedTheme.colors
  val shape = RoundedCornerShape(24.dp)
  Column(
      modifier =
          // Minimum height only: with a larger font the card grows instead of clipping the button
          Modifier.width(240.dp)
              .heightIn(min = 316.dp)
              .clip(shape)
              .background(colors.surface)
              .border(1.5.dp, colors.tabBarBorder, shape)
              .clickable(onClickLabel = stringResource(R.string.home_see_alert, alert.petName)) {
                onAlertClick(alert.id)
              }
              .testTag(HomeScreenTestTags.alertCard(alert.id)),
  ) {
    PetPhoto(
        alert.petPhotoUrl,
        Modifier.fillMaxWidth().height(150.dp).background(colors.featuredPhotoBackground),
        kind = alert.petSpecies.avatarKind(),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp),
    ) {
      Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
            alert.petName,
            style = jakarta(18, 23f, FontWeight.Bold, colors.ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        StatusPill(
            stringResource(
                R.string.home_lost_since,
                timeAgo(alert.lostAtMillis, nowMillis, LocalResources.current),
            ),
            colors.missingChipBackground,
            colors.missingChipText,
        )
      }
      Text(
          petSummary(alert, nowMillis, LocalResources.current),
          style = jakarta(13, 17f, FontWeight.Normal, colors.textSecondary),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
      whereText?.let {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.size(16.dp)) {
            Image(
                painterResource(R.drawable.ic_pin),
                contentDescription = null,
                colorFilter = ColorFilter.tint(colors.blue),
            )
          }
          Text(
              it,
              style = jakarta(13, 17f, FontWeight.SemiBold, colors.ink),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag(HomeScreenTestTags.alertDistance(alert.id)),
          )
        }
      }
    }
    Spacer(Modifier.weight(1f).heightIn(min = 14.dp))
    SeenPetButton(alert, onSeenPetClick)
  }
}

/** "I have seen this pet", at the bottom of a card: reports a sighting of this alert's pet. */
@Composable
private fun ColumnScope.SeenPetButton(alert: Alert, onSeenPetClick: (alertId: String) -> Unit) {
  val blue = SpottedTheme.colors.blue
  Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          Modifier.align(Alignment.CenterHorizontally)
              .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
              .fillMaxWidth()
              .heightIn(min = 36.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(SpottedTheme.colors.blueTint)
              .clickable(
                  onClickLabel = stringResource(R.string.home_report_sighting_of, alert.petName)
              ) {
                onSeenPetClick(alert.id)
              }
              .padding(horizontal = 8.dp, vertical = 6.dp)
              .testTag(HomeScreenTestTags.seenPetButton(alert.id)),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(18.dp)) {
      Image(
          painterResource(R.drawable.ic_nav_camera),
          contentDescription = null,
          colorFilter = ColorFilter.tint(blue),
          modifier = Modifier.size(15.dp),
      )
    }
    Text(
        stringResource(HomeScreenTexts.SEEN_PET),
        style = jakarta(14, 18f, FontWeight.Bold, blue),
        maxLines = 1,
    )
  }
}

/**
 * Name, species and [lostText] ("Lost 2 h ago") of [alert]: the alert cards of Home and the sheet
 * of the Map tab.
 */
@Composable
internal fun AlertTitle(alert: Alert, lostText: String) {
  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Text(
        alert.petName,
        style = jakarta(20, 26f, FontWeight.Bold, SpottedTheme.colors.ink),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        stringResource(alert.petSpecies.labelRes()),
        style = jakarta(14, 18f, FontWeight.Medium, SpottedTheme.colors.textSecondary),
    )
    Text(lostText, style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.error))
  }
}

/** "600 m away" in a small pill. */
@Composable
internal fun DistancePill(text: String, modifier: Modifier = Modifier) {
  Text(
      text,
      style = jakarta(12, 16f, FontWeight.SemiBold, SpottedTheme.colors.inkSoft),
      modifier =
          modifier
              .clip(RoundedCornerShape(100.dp))
              .background(SpottedTheme.colors.inputBackground)
              .padding(horizontal = 11.dp, vertical = 7.dp),
  )
}
