// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The Spotted palette for one appearance, light or dark. Screens read it through
 * [SpottedTheme.colors], so they follow the system dark mode instead of using fixed light colours.
 *
 * The values are the Figma variables ("Spotted — App Screens", Local variables > Theme).
 * [screenBackground] is behind every screen and [surface] behind cards and dialogs.
 *
 * Blue and red each have a colour to fill with and one to write with, as the first is too dark to
 * read on a dark card: [blue] fills buttons and [blueText] is for text and links; [lostRed] fills
 * buttons, dots and borders and [error] is for text. [blueTint] and [errorTint] are the pale
 * backgrounds behind that text.
 *
 * [greyTint] is behind what can't be tapped: read-only tags, locked badges and the steps still to
 * do. [warning] and [warningTint] are the amber of notices (offline, pet found), and [success] the
 * green of confirmed sightings; it is also written with, so in light mode it is the darker green of
 * the Figma (onSuccessContainer). [onAccent] is the white of text and icons on blue or red buttons
 * and on photos, in both modes; on [success], which is pale in dark mode, use [surface].
 *
 * The pet cards of Home's "Your pets" carousel: [petCardBackground] and [petCardBorder] for a safe
 * pet, [missingCardBackground] for a missing one, the "Missing" and "Safe" chips, and the dashed
 * border of "Add a pet" ([addPetBorder]).
 */
@Immutable
data class SpottedColors(
    val blue: Color,
    val blueText: Color,
    val blueTint: Color,
    val mapBackground: Color,
    val ink: Color,
    val inkSoft: Color,
    val textSecondary: Color,
    val textLabel: Color,
    val inputBackground: Color,
    val buttonBorder: Color,
    val screenBackground: Color,
    val avatarBackground: Color,
    val greyTint: Color,
    val error: Color,
    val lostRed: Color,
    val featuredPhotoBackground: Color,
    val tabBarBorder: Color,
    val profileAvatar: Color,
    val profileInitial: Color,
    val statText: Color,
    val badgeEarned: Color,
    val badgeLockedIcon: Color,
    val textMuted: Color,
    val textFaint: Color,
    val surface: Color,
    val warning: Color,
    val warningTint: Color,
    val errorTint: Color,
    val onAccent: Color,
    val success: Color,
    val petCardBackground: Color,
    val petCardBorder: Color,
    val missingCardBackground: Color,
    val missingChipBackground: Color,
    val missingChipText: Color,
    val safeChipBackground: Color,
    val safeChipText: Color,
    val addPetBorder: Color,
    /** Smart location (AI suggestion): its pin and button border. */
    val smartAccent: Color,
    /** Smart location: background of its button and card. */
    val smartTint: Color,
    /** Smart location: text and icons on [smartTint]. */
    val onSmartTint: Color,
)

/** The light colours of the Figma ("Bleu ciel"). */
val LightSpottedColors =
    SpottedColors(
        blue = Color(0xFF1B5BD7),
        blueText = Color(0xFF1B4FC0),
        blueTint = Color(0xFFE8EEFC),
        mapBackground = Color(0xFFE9EEF7),
        ink = Color(0xFF14161A),
        inkSoft = Color(0xFF14161A),
        textSecondary = Color(0xFF5F6672),
        textLabel = Color(0xFF5F6672),
        inputBackground = Color(0xFFF0F4FB),
        buttonBorder = Color(0xFFD9E2F4),
        screenBackground = Color(0xFFF6F8FC),
        avatarBackground = Color(0xFFDAE1EE),
        greyTint = Color(0xFFDAE1EE),
        error = Color(0xFFB3261E),
        lostRed = Color(0xFFE5122A),
        featuredPhotoBackground = Color(0xFFDAE1EE),
        tabBarBorder = Color(0xFFD9E2F4),
        profileAvatar = Color(0xFFDDE3EE),
        profileInitial = Color(0xFF30415F),
        statText = Color(0xFFD5E1FA),
        badgeEarned = Color(0xFFE8EEFC),
        badgeLockedIcon = Color(0xFF8A8F98),
        textMuted = Color(0xFF8A8F98),
        textFaint = Color(0xFF5F6672),
        surface = Color(0xFFFFFFFF),
        warning = Color(0xFF7A5312),
        warningTint = Color(0xFFFBF0D9),
        errorTint = Color(0xFFFFE4E1),
        onAccent = Color(0xFFFFFFFF),
        success = Color(0xFF1B6B42),
        petCardBackground = Color(0xFFF0F4FB),
        petCardBorder = Color(0xFFD9E2F4),
        missingCardBackground = Color(0xFFFDF3F3),
        missingChipBackground = Color(0xFFFFE4E1),
        missingChipText = Color(0xFFB3261E),
        safeChipBackground = Color(0xFFDDF5E6),
        safeChipText = Color(0xFF1B6B42),
        addPetBorder = Color(0xFF8A8F98),
        // Figma M3 "Smart location": the tertiary purple and its container
        smartAccent = Color(0xFF7B5CD6),
        smartTint = Color(0xFFEFEAFD),
        onSmartTint = Color(0xFF5B3FB8),
    )

/** The dark colours of the Figma: the same roles on near-black backgrounds. */
val DarkSpottedColors =
    SpottedColors(
        blue = Color(0xFF3571E6),
        blueText = Color(0xFF82A4ED),
        blueTint = Color(0xFF17284F),
        mapBackground = Color(0xFF24272E),
        ink = Color(0xFFE3E5E9),
        inkSoft = Color(0xFFE3E5E9),
        textSecondary = Color(0xFFA3A9B3),
        textLabel = Color(0xFFA3A9B3),
        inputBackground = Color(0xFF2A303C),
        buttonBorder = Color(0xFF2C3650),
        screenBackground = Color(0xFF0E1013),
        avatarBackground = Color(0xFF263640),
        greyTint = Color(0xFF263640),
        error = Color(0xFFEAAEAE),
        lostRed = Color(0xFFE5122A),
        featuredPhotoBackground = Color(0xFF263640),
        tabBarBorder = Color(0xFF2C3650),
        profileAvatar = Color(0xFF2A3140),
        profileInitial = Color(0xFFC9D6F0),
        statText = Color(0xFFD5E1FA),
        badgeEarned = Color(0xFF17284F),
        badgeLockedIcon = Color(0xFF7A7E84),
        textMuted = Color(0xFF7A7E84),
        textFaint = Color(0xFFA3A9B3),
        surface = Color(0xFF1B1E24),
        warning = Color(0xFFE7CB9D),
        warningTint = Color(0xFF433519),
        errorTint = Color(0xFF4F1717),
        onAccent = Color(0xFFFFFFFF),
        success = Color(0xFF8AE5B0),
        petCardBackground = Color(0xFF2A303C),
        petCardBorder = Color(0xFF2C3650),
        missingCardBackground = Color(0xFF4F1717),
        missingChipBackground = Color(0xFF4F1717),
        missingChipText = Color(0xFFEAAEAE),
        safeChipBackground = Color(0xFF23432C),
        safeChipText = Color(0xFFAEEACB),
        addPetBorder = Color(0xFF7A7E84),
        // Figma S9 "20h dark": the same purple, lighter on dark
        smartAccent = Color(0xFFB9A4F5),
        smartTint = Color(0xFF2D2547),
        onSmartTint = Color(0xFFCDBDFB),
    )

/**
 * Colours of drawings rather than of the interface (the Sign in hero, the photo placeholder): they
 * stay the same in light and dark mode, like a picture.
 */
object SpottedIllustration {
  val bubbleGreen = Color(0xFFDEE9DC)
  val bubblePurple = Color(0xFFE7DCEC)
  val bubbleBeige = Color(0xFFF0E0CE)
  val bubbleBlue = Color(0xFFE8EEFC)
  val bubbleGrey = Color(0xFFDDE3EE)
  val bubbleSlate = Color(0xFFD9E2E8)
  val ring = Color(0xFFD3DBF5)
  val photoBorder = Color.White
  // Behind the camera preview and the photo just taken: dark in both modes, like a viewfinder
  val cameraBackground = Color(0xFF14161A)
  val photoPlaceholderStart = Color(0xFFA88D71)
  val photoPlaceholderEnd = Color(0xFFE3B88F)
}
