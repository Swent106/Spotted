// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.ui.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.android.spotted.R
import com.android.spotted.model.trust.TrustLevel
import com.android.spotted.model.trust.TrustScore
import com.android.spotted.ui.components.AvatarKind
import com.android.spotted.ui.components.DefaultAvatar
import com.android.spotted.ui.components.asString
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
  const val MY_SIGHTINGS = "helperProfile_mySightings"
  const val ERROR = "helperProfile_error"

  fun badge(name: String) = "helperProfile_badge_$name"
}

/** Where the Helper profile can send the user: the other tabs, the profile form, My sightings. */
data class HelperProfileNavigation(
    val onHomeClick: () -> Unit = {},
    val onMapClick: () -> Unit = {},
    val onCameraClick: () -> Unit = {},
    val onEditProfileClick: () -> Unit = {},
    val onMySightingsClick: () -> Unit = {},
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
          .background(SpottedTheme.colors.screenBackground)
          .testTag(HelperProfileTestTags.SCREEN)
  ) {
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
              message.asString(),
              style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.error),
              modifier = Modifier.testTag(HelperProfileTestTags.ERROR),
          )
        }
        state.trust?.let { TrustLevelCard(it, state.thanksCount) }
        PetsBroughtHome(state.petsBroughtHome)
        Shortcuts(state.sightingsCount, navigation)
        SectionLabel(stringResource(R.string.helper_profile_badges))
        Badges(state)
        SectionLabel(stringResource(R.string.helper_profile_leaderboard))
        Leaderboard(state.petsBroughtHome)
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
              contentDescription = stringResource(R.string.helper_profile_photo),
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
              style = jakarta(12, 16f, FontWeight.SemiBold, SpottedTheme.colors.blueText),
              maxLines = 1,
              modifier = Modifier.testTag(HelperProfileTestTags.USERNAME),
          )
        }
        Text(
            if (state.homeArea.isBlank()) stringResource(R.string.helper_profile_helping_nearby)
            else stringResource(R.string.helper_profile_helping_in, state.homeArea),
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
  val label = stringResource(trust.level.labelRes())
  Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(SpottedTheme.colors.blue)
              .padding(18.dp),
  ) {
    Text(
        stringResource(R.string.helper_profile_trust_level),
        style = jakarta(11, 14f, FontWeight.Bold, SpottedTheme.colors.textLabel),
    )
    Text(
        stringResource(R.string.helper_profile_trust_level_value, label),
        style = jakarta(25, 33f, FontWeight.ExtraBold, SpottedTheme.colors.onAccent),
        modifier = Modifier.testTag(HelperProfileTestTags.TRUST_LEVEL),
    )
    Text(
        pluralStringResource(R.plurals.helper_profile_judged, trust.judged, trust.judged),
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
@Composable
internal fun thanksLabel(count: Int): String =
    pluralStringResource(R.plurals.helper_profile_thanked, count, count)

/** Label of a trust level: "New", "Low", "Trusted" or "Very trusted". */
@StringRes
internal fun TrustLevel.labelRes(): Int =
    when (this) {
      TrustLevel.NEW -> R.string.trust_level_new
      TrustLevel.LOW -> R.string.trust_level_low
      TrustLevel.TRUSTED -> R.string.trust_level_trusted
      TrustLevel.VERY_TRUSTED -> R.string.trust_level_very_trusted
    }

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
        pluralStringResource(R.plurals.helper_profile_pets_brought_home, count, count),
        style = jakarta(25, 33f, FontWeight.ExtraBold, SpottedTheme.colors.onAccent),
        modifier = Modifier.testTag(HelperProfileTestTags.PETS_BROUGHT_HOME),
    )
    Text(
        stringResource(R.string.helper_profile_pets_brought_home_detail),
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
    Badge(
        R.string.helper_profile_badge_first_find,
        "first_find",
        R.drawable.ic_badge_first_find,
        earned = state.hasFirstFind,
    )
    Badge(
        R.string.helper_profile_badge_five_confirmed,
        "five_confirmed",
        R.drawable.ic_badge_confirmed,
        earned = state.hasFiveConfirmed,
    )
    // Not tracked yet: sightings don't record the time of day
    Badge(
        R.string.helper_profile_badge_night_walker,
        "night_walker",
        R.drawable.ic_badge_night_walker,
        earned = false,
    )
  }
}

/** A badge; not earned yet, it is greyed out. */
@Composable
private fun RowScope.Badge(@StringRes labelRes: Int, name: String, icon: Int, earned: Boolean) {
  val label = stringResource(labelRes)
  Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
          Modifier.weight(1f)
              .clip(RoundedCornerShape(18.dp))
              .background(SpottedTheme.colors.surface)
              .padding(vertical = 14.dp)
              .testTag(HelperProfileTestTags.badge(name)),
  ) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.size(44.dp)
                .clip(CircleShape)
                .background(
                    if (earned) SpottedTheme.colors.badgeEarned else SpottedTheme.colors.greyTint
                ),
    ) {
      Image(
          painterResource(icon),
          contentDescription = null,
          // Tinted from the theme: the drawables' own blue is too dark on the dark badge
          colorFilter =
              ColorFilter.tint(
                  if (earned) SpottedTheme.colors.blueText else SpottedTheme.colors.badgeLockedIcon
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
      Text("1", style = jakarta(13, 17f, FontWeight.ExtraBold, SpottedTheme.colors.blueText))
      Text(
          stringResource(R.string.helper_profile_you),
          style = jakarta(15, 20f, FontWeight.ExtraBold, SpottedTheme.colors.ink),
          modifier = Modifier.weight(1f),
      )
      Text(
          pluralStringResource(R.plurals.helper_profile_pets, petsBroughtHome, petsBroughtHome),
          style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.textSecondary),
      )
    }
  }
}

/** "5 · My sightings" and "Edit · Your profile", side by side (Figma 13). */
@Composable
private fun Shortcuts(sightingsCount: Int?, navigation: HelperProfileNavigation) {
  Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
  ) {
    Shortcut(
        icon = R.drawable.ic_eye,
        value = sightingsCount?.toString(),
        label = stringResource(R.string.my_sightings_title),
        tag = HelperProfileTestTags.MY_SIGHTINGS,
        onClick = navigation.onMySightingsClick,
    )
    Shortcut(
        icon = R.drawable.ic_edit,
        value = stringResource(R.string.profile_edit),
        label = stringResource(R.string.profile_your_profile),
        tag = HelperProfileTestTags.EDIT_PROFILE,
        onClick = navigation.onEditProfileClick,
    )
  }
}

/** A white card that opens a screen: an icon, a big [value] when known, and a [label]. */
@Composable
private fun RowScope.Shortcut(
    icon: Int,
    value: String?,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
  Column(
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier =
          Modifier.weight(1f)
              .fillMaxHeight()
              .clip(RoundedCornerShape(18.dp))
              .background(SpottedTheme.colors.surface)
              .clickable(role = Role.Button, onClick = onClick)
              .padding(horizontal = 12.dp, vertical = 14.dp)
              .testTag(tag),
  ) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        tint = SpottedTheme.colors.blue,
        modifier = Modifier.size(22.dp),
    )
    value?.let { Text(it, style = jakarta(20, 25f, FontWeight.ExtraBold, SpottedTheme.colors.ink)) }
    Text(
        label,
        style = jakarta(13, 16f, FontWeight.Medium, SpottedTheme.colors.textSecondary),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
  }
}
