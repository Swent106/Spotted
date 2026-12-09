// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Unit tests for [SpottedTheme]: the palette it provides in light and dark mode. */
@RunWith(AndroidJUnit4::class)
class SpottedThemeTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var colors: SpottedColors
  private lateinit var scheme: ColorScheme
  private lateinit var typography: Typography

  private fun showTheme(darkTheme: Boolean) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        colors = SpottedTheme.colors
        scheme = MaterialTheme.colorScheme
        typography = MaterialTheme.typography
      }
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun lightTheme_providesTheFigmaColors() {
    showTheme(darkTheme = false)

    assertEquals(LightSpottedColors, colors)
    assertEquals(LightSpottedColors.blue, scheme.primary)
    assertEquals(LightSpottedColors.screenBackground, scheme.background)
    assertEquals(LightSpottedColors.ink, scheme.onSurface)
  }

  @Test
  fun darkTheme_providesTheDarkPalette() {
    showTheme(darkTheme = true)

    assertEquals(DarkSpottedColors, colors)
    assertEquals(DarkSpottedColors.blue, scheme.primary)
    assertEquals(DarkSpottedColors.surface, scheme.surface)
    assertEquals(DarkSpottedColors.ink, scheme.onSurface)
  }

  @Test
  fun darkTheme_dialogsUseTheDarkSurface() {
    showTheme(darkTheme = true)

    // AlertDialog's default background: it must match the cards, not Material's own dark grey
    assertEquals(DarkSpottedColors.surface, scheme.surfaceContainerHigh)
  }

  @Test
  fun darkPalette_keepsTextReadable() {
    // Light text on dark backgrounds, the reverse of the light palette
    with(DarkSpottedColors) {
      assertTrue(ink.luminance() > 0.7f)
      assertTrue(screenBackground.luminance() < 0.05f)
      assertTrue(surface.luminance() < 0.05f)
    }
    with(LightSpottedColors) {
      assertTrue(ink.luminance() < 0.05f)
      assertTrue(screenBackground.luminance() > 0.7f)
    }
  }

  @Test
  fun textColours_areReadable_inBothPalettes() {
    for ((name, palette) in mapOf("light" to LightSpottedColors, "dark" to DarkSpottedColors)) {
      with(palette) {
        val pairs =
            mapOf(
                "blue text on a card" to (blueText to surface),
                "blue text on its tint" to (blueText to blueTint),
                "red text on a card" to (error to surface),
                "red text on the screen" to (error to screenBackground),
                "red text on its tint" to (error to errorTint),
                "amber text on its tint" to (warning to warningTint),
                "green text on a card" to (success to surface),
                "green text on its tint in My alert" to (success to success.tintOn(surface, 0.12f)),
                "green text on its tint in Link tag" to (success to success.tintOn(surface, 0.14f)),
                "Missing chip" to (missingChipText to missingChipBackground),
                "Safe chip" to (safeChipText to safeChipBackground),
                "secondary text on a card" to (textSecondary to surface),
                "read-only tag" to (inkSoft to greyTint),
                "blue button" to (onAccent to blue),
                "red button" to (onAccent to lostRed),
            )
        for ((what, colours) in pairs) {
          val contrast = contrast(colours.first, colours.second)
          assertTrue("$what, $name: $contrast", contrast >= MIN_TEXT_CONTRAST)
        }
      }
    }
  }

  /** What is seen when this colour, at [alpha], is drawn on [background]. */
  private fun Color.tintOn(background: Color, alpha: Float) =
      copy(alpha = alpha).compositeOver(background)

  /** Contrast ratio of the WCAG, from 1 (same colour) to 21 (black on white). */
  private fun contrast(a: Color, b: Color): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
  }

  @Test
  fun isDark_followsTheThemeOfTheApp() {
    var darkTheme by mutableStateOf(false)
    var isDark: Boolean? = null
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) { isDark = SpottedTheme.isDark }
    }
    composeTestRule.runOnIdle { assertEquals(false, isDark) }

    darkTheme = true
    composeTestRule.runOnIdle { assertEquals(true, isDark) }
  }

  @Test
  fun materialTypography_usesPlusJakartaSans() {
    showTheme(darkTheme = false)

    assertEquals(PlusJakartaSans, typography.bodyLarge.fontFamily)
    assertEquals(PlusJakartaSans, typography.titleLarge.fontFamily)
    assertEquals(PlusJakartaSans, typography.labelLarge.fontFamily)
  }

  // ===================== ThemeMode.isDarkTheme =====================

  @Test
  fun systemTheme_followsThePhone() {
    assertTrue(ThemeMode.SYSTEM.isDarkTheme(systemInDarkTheme = true))
    assertFalse(ThemeMode.SYSTEM.isDarkTheme(systemInDarkTheme = false))
  }

  @Test
  fun lightTheme_isLight_whateverThePhoneSetting() {
    assertFalse(ThemeMode.LIGHT.isDarkTheme(systemInDarkTheme = true))
    assertFalse(ThemeMode.LIGHT.isDarkTheme(systemInDarkTheme = false))
  }

  @Test
  fun darkTheme_isDark_whateverThePhoneSetting() {
    assertTrue(ThemeMode.DARK.isDarkTheme(systemInDarkTheme = true))
    assertTrue(ThemeMode.DARK.isDarkTheme(systemInDarkTheme = false))
  }

  private companion object {
    /** Lowest contrast of normal text in the WCAG (level AA). */
    const val MIN_TEXT_CONTRAST = 4.5f
  }
}
