// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.ui.components.avatarKind
import com.android.spotted.ui.home.PetPhoto
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/**
 * The line under "Milo is home!": how many people helped (when anyone did), then the optional steps
 * left. With no helper there is nobody to thank, so only "How was it found?" is left.
 *
 * @param sex Picks "him", "her" or, when unknown, "them".
 */
fun petHomeMessage(helperCount: Int, sex: Sex, resources: Resources): String {
  if (helperCount <= 0) return resources.getString(R.string.pet_home_no_helper)
  // One sentence per pronoun: other languages change more than the pronoun
  val sentence =
      when (sex) {
        Sex.MALE -> R.plurals.pet_home_helpers_him
        Sex.FEMALE -> R.plurals.pet_home_helpers_her
        Sex.UNKNOWN -> R.plurals.pet_home_helpers_them
      }
  return resources.getQuantityString(sentence, helperCount, helperCount)
}

/**
 * Full screen shown once the owner said the pet is home (Figma "20d · Pet is home"): the pet's
 * photo under confetti, "Home safe · alert closed", "Milo is home!", who helped, and the optional
 * next steps. Stateless: every value is a parameter, every tap a callback.
 *
 * "Thank your helpers" only shows when someone helped. Back does the same as "Skip for now". Helper
 * names aren't shown: a user's profile is readable only by that user.
 *
 * @param helperCount How many people helped, see [MyAlertUiState.helperCount].
 */
@Composable
fun PetHomeCelebrationContent(
    petName: String,
    photoUrl: String?,
    species: Species,
    sex: Sex,
    helperCount: Int,
    onThankHelpers: () -> Unit,
    onHowFound: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    /** False once the owner told how the pet was found: the details are saved only once. */
    showHowFound: Boolean = true,
) {
  BackHandler(onBack = onSkip)
  val colors = SpottedTheme.colors
  Column(
      modifier
          .fillMaxSize()
          .background(colors.screenBackground)
          .padding(horizontal = 20.dp, vertical = 24.dp)
          .testTag(MyAlertScreenTestTags.FOUND_SCREEN)
  ) {
    // The text scrolls if a long name needs it; the actions below always stay on screen
    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(Modifier.fillMaxWidth().height(CONFETTI_HEIGHT), contentAlignment = Alignment.Center) {
        Confetti(Modifier.matchParentSize().testTag(MyAlertScreenTestTags.FOUND_CONFETTI))
        PetPhoto(
            url = photoUrl,
            kind = species.avatarKind(),
            modifier =
                Modifier.padding(top = 56.dp)
                    .size(PHOTO_SIZE)
                    .shadow(12.dp, CircleShape)
                    .border(6.dp, colors.surface, CircleShape)
                    .clip(CircleShape)
                    .testTag(MyAlertScreenTestTags.FOUND_PHOTO),
        )
      }
      Text(
          stringResource(R.string.pet_home_chip),
          style = jakarta(13, 18f, 700, colors.safeChipText),
          modifier =
              Modifier.padding(top = 20.dp)
                  .clip(RoundedCornerShape(50))
                  .background(colors.safeChipBackground)
                  .padding(horizontal = 12.dp, vertical = 6.dp)
                  .testTag(MyAlertScreenTestTags.FOUND_CHIP),
      )
      Text(
          stringResource(R.string.pet_home_title, petName),
          style = jakarta(34, 40f, 800, colors.ink, TextAlign.Center),
          modifier =
              Modifier.fillMaxWidth()
                  .padding(top = 16.dp)
                  .testTag(MyAlertScreenTestTags.FOUND_TITLE),
      )
      Text(
          petHomeMessage(helperCount, sex, LocalResources.current),
          style = jakarta(16, 22f, 500, colors.textSecondary, TextAlign.Center),
          modifier =
              Modifier.fillMaxWidth()
                  .padding(top = 8.dp)
                  .testTag(MyAlertScreenTestTags.FOUND_MESSAGE),
      )
      Spacer(Modifier.height(16.dp))
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (helperCount > 0) {
        Button(
            onClick = onThankHelpers,
            colors = ButtonDefaults.buttonColors(containerColor = colors.blue),
            shape = RoundedCornerShape(14.dp),
            modifier =
                Modifier.fillMaxWidth()
                    .height(50.dp)
                    .testTag(MyAlertScreenTestTags.FOUND_THANK_HELPERS),
        ) {
          Text(
              stringResource(R.string.thank_your_helpers),
              style = jakarta(16, 20f, 700, colors.onAccent),
          )
        }
      }
      if (showHowFound) {
        Button(
            onClick = onHowFound,
            colors = ButtonDefaults.buttonColors(containerColor = colors.blueTint),
            shape = RoundedCornerShape(14.dp),
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag(MyAlertScreenTestTags.FOUND_HOW_FOUND),
        ) {
          Text(
              stringResource(R.string.found_form_title, petName),
              style = jakarta(16, 20f, 700, colors.ink, TextAlign.Center),
              modifier = Modifier.fillMaxWidth(),
          )
        }
      }
      TextButton(
          onClick = onSkip,
          modifier =
              Modifier.align(Alignment.CenterHorizontally)
                  .testTag(MyAlertScreenTestTags.FOUND_SKIP),
      ) {
        Text(stringResource(R.string.skip_for_now), style = jakarta(14, 18f, 600, colors.blueText))
      }
    }
  }
}

/** One confetti piece: where it sits (fractions of the area) and how it is turned. */
private data class ConfettiPiece(val x: Float, val y: Float, val degrees: Float, val color: Color)

// Festive colours, the same in light and dark mode. Fixed positions: no randomness and no endless
// animation, so the screen looks the same every time and UI tests can wait for it to settle.
private val CONFETTI_RED = Color(0xFFE5484D)
private val CONFETTI_BLUE = Color(0xFF1A5CD8)
private val CONFETTI_GREEN = Color(0xFF1E8E3E)
private val CONFETTI_YELLOW = Color(0xFFF5C33B)
private val CONFETTI_PURPLE = Color(0xFF7C5CD6)
private val CONFETTI_ORANGE = Color(0xFFF08A24)

private val CONFETTI =
    listOf(
        ConfettiPiece(0.30f, 0.20f, -60f, CONFETTI_RED),
        ConfettiPiece(0.51f, 0.14f, 75f, CONFETTI_PURPLE),
        ConfettiPiece(0.69f, 0.20f, 40f, CONFETTI_GREEN),
        ConfettiPiece(0.17f, 0.28f, 65f, CONFETTI_BLUE),
        ConfettiPiece(0.06f, 0.43f, -20f, CONFETTI_GREEN),
        ConfettiPiece(0.82f, 0.35f, -70f, CONFETTI_YELLOW),
        ConfettiPiece(0.92f, 0.50f, 45f, CONFETTI_ORANGE),
        ConfettiPiece(0.13f, 0.60f, 30f, CONFETTI_PURPLE),
        ConfettiPiece(0.85f, 0.67f, -40f, CONFETTI_BLUE),
        ConfettiPiece(0.24f, 0.93f, 60f, CONFETTI_YELLOW),
        ConfettiPiece(0.79f, 0.88f, 20f, CONFETTI_RED),
        ConfettiPiece(0.38f, 0.99f, -65f, CONFETTI_GREEN),
    )

/** A few coloured shapes around the pet's photo, drawn without any animation library. */
@Composable
private fun Confetti(modifier: Modifier) {
  Canvas(modifier) {
    val piece = Size(14.dp.toPx(), 6.dp.toPx())
    CONFETTI.forEach { (x, y, degrees, color) ->
      val center = Offset(size.width * x, size.height * y)
      rotate(degrees, pivot = center) {
        drawRoundRect(
            color = color,
            topLeft = center - Offset(piece.width / 2, piece.height / 2),
            size = piece,
            cornerRadius = CornerRadius(piece.height / 2),
        )
      }
    }
  }
}

private val CONFETTI_HEIGHT = 300.dp
private val PHOTO_SIZE = 168.dp

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
@Composable
private fun PetHomeCelebrationPreview() {
  SpottedTheme(darkTheme = false) {
    PetHomeCelebrationContent(
        petName = "Milo",
        photoUrl = "preview://milo",
        species = Species.CAT,
        sex = Sex.MALE,
        helperCount = 3,
        onThankHelpers = {},
        onHowFound = {},
        onSkip = {},
    )
  }
}

@Preview(showBackground = true, heightDp = 844, widthDp = 390)
@Composable
private fun PetHomeCelebrationDarkPreview() {
  SpottedTheme(darkTheme = true) {
    PetHomeCelebrationContent(
        petName = "Milo",
        photoUrl = null,
        species = Species.CAT,
        sex = Sex.MALE,
        helperCount = 3,
        onThankHelpers = {},
        onHowFound = {},
        onSkip = {},
    )
  }
}
