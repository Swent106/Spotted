// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.android.spotted.R
import com.android.spotted.model.trust.TrustLevel
import com.android.spotted.model.trust.TrustScore
import com.android.spotted.ui.components.AvatarKind
import com.android.spotted.ui.components.DefaultAvatar
import com.android.spotted.ui.home.TabBar
import com.android.spotted.ui.home.TabIndex
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/** Test tags used by UI tests to find the elements of the [HelperProfileContent]. */
object HelperProfileTestTags {
  const val SCREEN = "helperProfile_screen"
  const val NAME = "helperProfile_name"
  const val USERNAME = "helperProfile_username"
  const val AREA = "helperProfile_area"
  const val PETS_BROUGHT_HOME = "helperProfile_petsBroughtHome"
  const val TRUST_LEVEL = "helperProfile_trustLevel"
  const val TRUST_JUDGED = "helperProfile_trustJudged"
  const val THANKS_COUNT = "helperProfile_thanksCount"
  const val EDIT_PROFILE = "helperProfile_editProfile"
  const val ERROR = "helperProfile_error"

  fun badge(name: String) = "helperProfile_badge_$name"
}

/** Where the Helper profile can send the user: the other tabs and the profile form. */
data class HelperProfileNavigation(
    val onHomeClick: () -> Unit = {},
    val onMapClick: () -> Unit = {},
    val onCameraClick: () -> Unit = {},
    val onEditProfileClick: () -> Unit = {},
)

/**
 * Helper profile (Figma "13 · Helper profile"), wired to its [HelperProfileViewModel]. Signing out
 * and deleting the account live in Settings.
 */
@Composable
fun HelperProfileScreen(
    viewModel: HelperProfileViewModel = viewModel(factory = HelperProfileViewModel.Factory),
    navigation: HelperProfileNavigation = HelperProfileNavigation(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  // Runs again when coming back from the profile form, so the changes are shown
  LaunchedEffect(Unit) { viewModel.load() }

  HelperProfileContent(state = state, navigation = navigation)
}

/** Stateless Helper profile, the part UI tests target. */
@Composable
fun HelperProfileContent(
    state: HelperProfileUiState,
    navigation: HelperProfileNavigation = HelperProfileNavigation(),
) {
  Box(
      Modifier.fillMaxSize()
          .background(SpottedTheme.colors.profileBackground)
          .testTag(HelperProfileTestTags.SCREEN)
  ) {
    Image(
        painterResource(R.drawable.background_textures),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize().alpha(0.4f),
    )
    Column(Modifier.fillMaxSize()) {
      Column(
          verticalArrangement = Arrangement.spacedBy(14.dp),
          modifier =
              Modifier.weight(1f)
                  .verticalScroll(rememberScrollState())
                  .statusBarsPadding()
                  .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
      ) {
        Header(state)
        state.errorMessage?.let { message ->
          Text(
              message,
              style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.error),
              modifier = Modifier.testTag(HelperProfileTestTags.ERROR),
          )
        }
        state.trust?.let { TrustLevelCard(it, state.thanksCount) }
        PetsBroughtHome(state.petsBroughtHome)
        SectionLabel("BADGES")
        Badges(state)
        SectionLabel("HELPERS AROUND YOU THIS YEAR")
        Leaderboard(state.petsBroughtHome)
        EditProfile(state, navigation.onEditProfileClick)
      }
      Box(Modifier.fillMaxWidth().navigationBarsPadding(), Alignment.Center) {
        TabBar(
            onClicks =
                listOf(navigation.onHomeClick, navigation.onMapClick, navigation.onCameraClick, {}),
            selectedIndex = TabIndex.PROFILE,
        )
      }
    }
  }
}

/** Avatar, name and area on a white card. */
@Composable
private fun Header(state: HelperProfileUiState) {
  Box(Modifier.fillMaxWidth()) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier.align(Alignment.CenterStart)
                // Half the avatar's height: the round photo fits the card's rounded end
                .clip(RoundedCornerShape(28.dp))
                .background(SpottedTheme.colors.surface)
                .padding(end = 16.dp),
    ) {
      Box(modifier = Modifier.size(56.dp).clip(CircleShape)) {
        // The default avatar (#546): covered by the photo once loaded, alone without one
        DefaultAvatar(AvatarKind.USER, Modifier.matchParentSize())
        state.photoUrl?.let { url ->
          AsyncImage(
              model = url,
              contentDescription = "Profile photo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.matchParentSize().clip(CircleShape),
          )
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            state.name,
            style = jakarta(22, 29f, FontWeight.ExtraBold, SpottedTheme.colors.ink),
            maxLines = 1,
            modifier = Modifier.testTag(HelperProfileTestTags.NAME),
        )
        if (state.username.isNotBlank()) {
          Text(
              "@${state.username}",
              style = jakarta(12, 16f, FontWeight.SemiBold, SpottedTheme.colors.blue),
              maxLines = 1,
              modifier = Modifier.testTag(HelperProfileTestTags.USERNAME),
          )
        }
        Text(
            if (state.homeArea.isBlank()) "Helping out nearby"
            else "Helping out in ${state.homeArea}",
            style = jakarta(10, 17f, FontWeight.Medium, SpottedTheme.colors.textSecondary),
            maxLines = 1,
            modifier = Modifier.testTag(HelperProfileTestTags.AREA),
        )
      }
    }
  }
}

/**
 * Blue card (Figma "13b · Helper profile · Trust level"): the user's trust level, how many of their
 * sightings it is based on, and, once they were thanked, how many times owners thanked them (Figma
 * "7 · Profile & settings"). Shown only once the trust is loaded.
 */
@Composable
private fun TrustLevelCard(trust: TrustScore, thanksCount: Int?) {
  val label =
      when (trust.level) {
        TrustLevel.NEW -> "New"
        TrustLevel.LOW -> "Low"
        TrustLevel.TRUSTED -> "Trusted"
        TrustLevel.VERY_TRUSTED -> "Very trusted"
      }
  Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(SpottedTheme.colors.blue)
              .padding(18.dp),
  ) {
    Text(
        "TRUST LEVEL",
        style = jakarta(11, 14f, FontWeight.Bold, SpottedTheme.colors.textLabel),
    )
    Text(
        "★ $label",
        style = jakarta(25, 33f, FontWeight.ExtraBold, SpottedTheme.colors.onAccent),
        modifier = Modifier.testTag(HelperProfileTestTags.TRUST_LEVEL),
    )
    Text(
        if (trust.judged == 1) "Based on 1 judged sighting"
        else "Based on ${trust.judged} judged sightings",
        style = jakarta(13, 17f, FontWeight.Medium, SpottedTheme.colors.statText),
        modifier = Modifier.testTag(HelperProfileTestTags.TRUST_JUDGED),
    )
    if (thanksCount != null && thanksCount > 0) {
      Text(
          thanksLabel(thanksCount),
          style = jakarta(15, 20f, FontWeight.Medium, SpottedTheme.colors.onAccent),
          modifier = Modifier.testTag(HelperProfileTestTags.THANKS_COUNT),
      )
    }
  }
}

/** "♥ Thanked once by owners", or "♥ Thanked 4 times by owners". */
internal fun thanksLabel(count: Int): String =
    if (count == 1) "♥ Thanked once by owners" else "♥ Thanked $count times by owners"

/** Blue card: how many pets the user helped bring home. */
@Composable
private fun PetsBroughtHome(count: Int) {
  Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(SpottedTheme.colors.blue)
              .padding(18.dp),
  ) {
    Text(
        if (count == 1) "1 pet brought home" else "$count pets brought home",
        style = jakarta(25, 33f, FontWeight.ExtraBold, SpottedTheme.colors.onAccent),
        modifier = Modifier.testTag(HelperProfileTestTags.PETS_BROUGHT_HOME),
    )
    Text(
        "Thanks to sightings you reported and their owners confirmed",
        style = jakarta(13, 17f, FontWeight.Medium, SpottedTheme.colors.statText),
    )
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
      text,
      style = jakarta(11, 14f, FontWeight.SemiBold, SpottedTheme.colors.textLabel, spacing = 0.66f),
  )
}

@Composable
private fun Badges(state: HelperProfileUiState) {
  Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
    Badge("First find", R.drawable.ic_badge_first_find, earned = state.hasFirstFind)
    Badge("5 confirmed", R.drawable.ic_badge_confirmed, earned = state.hasFiveConfirmed)
    // Not tracked yet: sightings don't record the time of day
    Badge("Night walker", R.drawable.ic_badge_night_walker, earned = false)
  }
}

/** A badge; not earned yet, it is greyed out. */
@Composable
private fun RowScope.Badge(label: String, icon: Int, earned: Boolean) {
  Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
          Modifier.weight(1f)
              .clip(RoundedCornerShape(18.dp))
              .background(SpottedTheme.colors.surface)
              .padding(vertical = 14.dp)
              .testTag(HelperProfileTestTags.badge(label)),
  ) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.size(44.dp)
                .clip(CircleShape)
                .background(
                    if (earned) SpottedTheme.colors.badgeEarned else SpottedTheme.colors.badgeLocked
                ),
    ) {
      Image(
          painterResource(icon),
          contentDescription = null,
          // Tinted from the theme: the drawables' own blue is too dark on the dark badge
          colorFilter =
              ColorFilter.tint(
                  if (earned) SpottedTheme.colors.rankYou else SpottedTheme.colors.badgeLockedIcon
              ),
          modifier = Modifier.size(22.dp),
      )
    }
    Text(
        label,
        style =
            jakarta(
                12,
                16f,
                FontWeight.SemiBold,
                if (earned) SpottedTheme.colors.ink else SpottedTheme.colors.textMuted,
            ),
    )
  }
}

/** Other helpers are not ranked yet, so only the user's own count is listed. */
@Composable
private fun Leaderboard(petsBroughtHome: Int) {
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(SpottedTheme.colors.surface)
              .padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
    ) {
      Text("1", style = jakarta(13, 17f, FontWeight.ExtraBold, SpottedTheme.colors.rankYou))
      Text(
          "You",
          style = jakarta(15, 20f, FontWeight.ExtraBold, SpottedTheme.colors.ink),
          modifier = Modifier.weight(1f),
      )
      Text(
          if (petsBroughtHome == 1) "1 pet" else "$petsBroughtHome pets",
          style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.textSecondary),
      )
    }
  }
}

/** Opens the profile form, to update the name, home area and alert radius. */
@Composable
private fun EditProfile(state: HelperProfileUiState, onClick: () -> Unit) {
  Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(SpottedTheme.colors.surface)
              .clickable(onClickLabel = "Edit your profile", role = Role.Button, onClick = onClick)
              .padding(horizontal = 16.dp, vertical = 14.dp)
              .testTag(HelperProfileTestTags.EDIT_PROFILE),
  ) {
    Image(
        painterResource(R.drawable.ic_tab_profile),
        contentDescription = null,
        modifier = Modifier.size(22.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
      Text(
          "Edit your profile",
          style = jakarta(15, 20f, FontWeight.SemiBold, SpottedTheme.colors.ink),
      )
      Text(
          if (state.homeArea.isBlank()) "Name, home area and alerts"
          else "${state.homeArea} · alerts within ${state.alertRadiusKm} km",
          style = jakarta(12, 16f, FontWeight.Medium, SpottedTheme.colors.textSecondary),
          maxLines = 1,
      )
    }
    Text(">", style = jakarta(16, 21f, FontWeight.SemiBold, SpottedTheme.colors.textFaint))
  }
}
