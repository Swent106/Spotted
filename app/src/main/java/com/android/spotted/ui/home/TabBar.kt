// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/**
 * One tab of the [TabBar].
 *
 * @property icon line icon from the Figma, drawn in black and tinted by the bar.
 * @property label name shown in the selected tab's pill.
 * @property description what accessibility services read for the tab. It can say more than [label]:
 *   the camera tab is "Report" in the Figma, read "Report a sighting" so it isn't confused with
 *   Home's "Report my pet missing".
 * @property tag test tag of the tab.
 */
private class Tab(
    @DrawableRes val icon: Int,
    val label: String,
    val description: String,
    val tag: String,
)

private val TABS =
    listOf(
        Tab(R.drawable.ic_nav_home, "Home", "Home", HomeScreenTestTags.TAB_HOME),
        Tab(R.drawable.ic_nav_map, "Map", "Map", HomeScreenTestTags.TAB_MAP),
        Tab(R.drawable.ic_nav_camera, "Report", "Report a sighting", HomeScreenTestTags.TAB_CAMERA),
        Tab(R.drawable.ic_nav_profile, "Profile", "Profile", HomeScreenTestTags.TAB_PROFILE),
    )

/** Index of each tab in the [TabBar], to pass as its `selectedIndex`. */
internal object TabIndex {
  const val HOME = 0
  const val PROFILE = 3
}

/**
 * Floating tab bar from the Figma component "Navigation / Floating tab bar" (S9): a white bar where
 * the tab at [selectedIndex] is a blue pill with its name, so the user always sees where they are;
 * the other tabs are icons. [onClicks] has one callback per tab, in the order Home, Map, Report,
 * Profile. Each tab tells accessibility services whether it is the selected one. Used by Home and
 * the Helper profile.
 */
@Composable
internal fun TabBar(
    onClicks: List<() -> Unit>,
    modifier: Modifier = Modifier,
    selectedIndex: Int = TabIndex.HOME,
) {
  val shape = RoundedCornerShape(32.dp)
  Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
          modifier
              // 350 dp wide on a 390 dp screen as in the Figma: 20 dp from each side, never wider
              .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
              .widthIn(max = 350.dp)
              .fillMaxWidth()
              .height(64.dp)
              .shadow(12.dp, shape, ambientColor = TAB_BAR_SHADOW, spotColor = TAB_BAR_SHADOW)
              .clip(shape)
              .background(SpottedTheme.colors.surface)
              .border(1.dp, SpottedTheme.colors.tabBarBorder, shape)
              .padding(horizontal = 8.dp)
              .testTag(HomeScreenTestTags.TAB_BAR),
  ) {
    TABS.forEachIndexed { index, tab ->
      TabItem(tab, selected = index == selectedIndex, onClick = onClicks[index])
    }
  }
}

/** A tab: a blue pill with the icon and the name when [selected], else the icon alone. */
@Composable
private fun TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
  val colors = SpottedTheme.colors
  // The whole tab is one node for accessibility services: its description, role and selection
  val tabModifier =
      Modifier.clip(RoundedCornerShape(24.dp))
          .selectable(selected = selected, role = Role.Tab, onClick = onClick)
          .semantics(mergeDescendants = true) { contentDescription = tab.description }
          .testTag(tab.tag)
  if (selected) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            tabModifier.background(colors.blue).padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
      TabIcon(tab.icon, 20.dp, colors.onAccent)
      Text(tab.label, style = jakarta(14, 18f, FontWeight.Bold, colors.onAccent))
    }
  } else {
    Box(contentAlignment = Alignment.Center, modifier = tabModifier.size(48.dp)) {
      TabIcon(tab.icon, 22.dp, colors.textSecondary)
    }
  }
}

/** The tab's line icon, in a [boxSize] box as in the Figma, tinted with [tint]. */
@Composable
private fun TabIcon(@DrawableRes icon: Int, boxSize: Dp, tint: Color) {
  Box(contentAlignment = Alignment.Center, modifier = Modifier.size(boxSize)) {
    // The label or the tab's description already says what it is
    Image(painterResource(icon), contentDescription = null, colorFilter = ColorFilter.tint(tint))
  }
}

/** The Figma's drop shadow colour (#14161A at 16 %). */
private val TAB_BAR_SHADOW = Color(0x2914161A)

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun TabBarHomePreview() {
  TabBar(onClicks = List(4) { {} })
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun TabBarProfilePreview() {
  TabBar(onClicks = List(4) { {} }, selectedIndex = TabIndex.PROFILE)
}
