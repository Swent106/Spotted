// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.ui.components.MapPickerTestTags
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoundFormContentTest {
  @get:Rule val composeTestRule = createComposeRule()

  private val location = Location(46.01, 6.02)
  private val alert =
      Alert(
          id = "alert-1",
          petId = "pet-1",
          ownerId = "owner",
          petName = "Milo",
          petSpecies = Species.CAT,
          lostLocation = Location(46.0, 6.0),
          lastKnownLocation = location,
          lostAtMillis = 1L,
          status = AlertStatus.OPEN,
      )

  private fun setContent(
      state: FoundFormUiState =
          FoundFormUiState(
              alert = alert,
              foundLocation = location,
              isLoading = false,
          ),
      darkTheme: Boolean = false,
      onHowChange: (FoundHow) -> Unit = {},
      onConditionChange: (FoundCondition) -> Unit = {},
      onLocationChange: (Location) -> Unit = {},
      onSend: () -> Unit = {},
      onSkip: () -> Unit = {},
      onBack: () -> Unit = {},
  ) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) {
        FoundFormContent(
            state = state,
            petName = "Milo",
            onLocationChange = onLocationChange,
            onHowChange = onHowChange,
            onConditionChange = onConditionChange,
            onSend = onSend,
            onSkip = onSkip,
            onBack = onBack,
        )
      }
    }
  }

  @Test
  fun prefilledMapAndChips_areDisplayed() {
    setContent(
        state =
            FoundFormUiState(
                alert = alert,
                foundLocation = location,
                how = FoundHow.CAME_HOME_ALONE,
                condition = FoundCondition.INJURED,
                isLoading = false,
            ),
    )

    composeTestRule.onNodeWithTag(FoundFormScreenTestTags.SCREEN).assertIsDisplayed()
    composeTestRule.onNodeWithTag(MapPickerTestTags.MAP).performScrollTo().assertIsDisplayed()
    composeTestRule
        .onNodeWithTag(FoundFormScreenTestTags.howChip(FoundHow.CAME_HOME_ALONE))
        .assertIsSelected()
    composeTestRule
        .onNodeWithTag(FoundFormScreenTestTags.conditionChip(FoundCondition.INJURED))
        .assertIsSelected()
  }

  @Test
  fun fillAndSend_reportsSelectionsAndLocation() {
    var how: FoundHow? = null
    var condition: FoundCondition? = null
    var sendClicks = 0
    setContent(
        onHowChange = { how = it },
        onConditionChange = { condition = it },
        onSend = { sendClicks++ },
    )

    composeTestRule
        .onNodeWithTag(FoundFormScreenTestTags.howChip(FoundHow.APP_SIGHTING))
        .performScrollTo()
        .performClick()
    composeTestRule
        .onNodeWithTag(FoundFormScreenTestTags.conditionChip(FoundCondition.FINE))
        .performScrollTo()
        .performClick()
    composeTestRule.onNodeWithTag(FoundFormScreenTestTags.SEND).performScrollTo().performClick()

    assertEquals(FoundHow.APP_SIGHTING, how)
    assertEquals(FoundCondition.FINE, condition)
    assertEquals(1, sendClicks)
  }

  @Test
  fun skip_reportsOnlyItsCallbackAndDarkThemeRenders() {
    var sendClicks = 0
    var skipClicks = 0
    setContent(darkTheme = true, onSend = { sendClicks++ }, onSkip = { skipClicks++ })

    composeTestRule.onNodeWithTag(FoundFormScreenTestTags.SKIP).performScrollTo().performClick()

    assertEquals(0, sendClicks)
    assertEquals(1, skipClicks)
  }

  @Test
  fun back_leavesTheForm() {
    var backs = 0
    setContent(onBack = { backs++ })

    composeTestRule.onNodeWithTag(FoundFormScreenTestTags.BACK).performClick()

    assertEquals(1, backs)
  }

  @Test
  fun backWhileSending_isIgnored_soTheSaveIsNotLeftBehind() {
    var backs = 0
    setContent(
        state =
            FoundFormUiState(
                alert = alert,
                foundLocation = location,
                isLoading = false,
                isSubmitting = true,
            ),
        onBack = { backs++ },
    )

    composeTestRule.onNodeWithTag(FoundFormScreenTestTags.BACK).performClick()
    Espresso.pressBack()
    composeTestRule.waitForIdle()

    // Leaving mid-save would lose the "details saved" signal for "Milo is home!"
    assertEquals(0, backs)
  }
}
