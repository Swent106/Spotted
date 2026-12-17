// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.ui.theme.SpottedTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The stateless Notifications section of Settings, drawn from a hand-built state. */
@RunWith(AndroidJUnit4::class)
class NotificationsSectionTest {
  private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

  @get:Rule val composeTestRule = createComposeRule()

  private val loaded =
      NotificationPreferencesUiState(
          preferences =
              NotificationPreferences(
                  thanksReceived = false,
                  quietHours = QuietHours(22 * 60 + 30, 7 * 60 + 15),
              ),
          isLoading = false,
      )

  private val changes = mutableListOf<Pair<String, Any>>()

  private val callbacks =
      NotificationsCallbacks(
          onLostPetNearHomeChanged = { changes += "lost" to it },
          onNewSightingOnMyAlertChanged = { changes += "sighting" to it },
          onThanksReceivedChanged = { changes += "thanks" to it },
          onQuietHoursEnabledChanged = { changes += "quiet" to it },
          onQuietHoursStartChanged = { changes += "start" to it },
          onQuietHoursEndChanged = { changes += "end" to it },
      )

  private fun setContent(state: NotificationPreferencesUiState, darkTheme: Boolean = false) {
    composeTestRule.setContent {
      SpottedTheme(darkTheme = darkTheme) { NotificationsSection(state, callbacks) }
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag)

  @Test
  fun switches_showTheSavedPreferences() {
    setContent(loaded)

    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).assertIsOn()
    node(NotificationsSectionTestTags.NEW_SIGHTING_ON_MY_ALERT).assertIsOn()
    node(NotificationsSectionTestTags.THANKS_RECEIVED).assertIsOff()
    node(NotificationsSectionTestTags.QUIET_HOURS).assertIsOn()
    node(NotificationsSectionTestTags.QUIET_HOURS_START).assertTextContains("22:30")
    node(NotificationsSectionTestTags.QUIET_HOURS_END).assertTextContains("07:15")
  }

  @Test
  fun tappingEachSwitch_asksForTheOtherValue() {
    setContent(loaded)

    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).performClick()
    node(NotificationsSectionTestTags.NEW_SIGHTING_ON_MY_ALERT).performClick()
    node(NotificationsSectionTestTags.THANKS_RECEIVED).performClick()
    node(NotificationsSectionTestTags.QUIET_HOURS).performClick()

    assertEquals(
        listOf("lost" to false, "sighting" to false, "thanks" to true, "quiet" to false),
        changes,
    )
  }

  @Test
  fun quietHoursOff_hidesTheTimes() {
    setContent(loaded.copy(preferences = loaded.preferences.copy(quietHours = null)))

    node(NotificationsSectionTestTags.QUIET_HOURS).assertIsOff()
    node(NotificationsSectionTestTags.QUIET_HOURS_START).assertDoesNotExist()
    node(NotificationsSectionTestTags.QUIET_HOURS_END).assertDoesNotExist()
  }

  @Test
  fun whileLoading_theSwitchesAreDisabled() {
    setContent(NotificationPreferencesUiState())

    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).assertIsNotEnabled()
    node(NotificationsSectionTestTags.QUIET_HOURS).assertIsNotEnabled()
    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).performClick()
    assertTrue(changes.isEmpty())
  }

  @Test
  fun loadError_replacesTheSwitches() {
    setContent(
        NotificationPreferencesUiState(
            isLoading = false,
            loadErrorMessage = NotificationPreferencesViewModel.LOAD_FAILED,
        )
    )

    node(NotificationsSectionTestTags.LOAD_ERROR)
        .assertIsDisplayed()
        .assertTextEquals(NotificationPreferencesViewModel.LOAD_FAILED.asString(resources))
    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).assertDoesNotExist()
  }

  @Test
  fun saveAndQuietHoursErrors_areShown() {
    setContent(
        loaded.copy(
            saveErrorMessage = NotificationPreferencesViewModel.SAVE_FAILED,
            quietHoursErrorMessage = NotificationPreferencesViewModel.QUIET_HOURS_SAME_TIME,
        )
    )

    node(NotificationsSectionTestTags.SAVE_ERROR)
        .assertTextEquals(NotificationPreferencesViewModel.SAVE_FAILED.asString(resources))
    node(NotificationsSectionTestTags.QUIET_HOURS_ERROR)
        .assertTextEquals(
            NotificationPreferencesViewModel.QUIET_HOURS_SAME_TIME.asString(resources)
        )
  }

  @Test
  fun timePicker_okGivesTheTime_andCancelChangesNothing() {
    setContent(loaded)

    // OK without moving the dial keeps the time shown, minutes included: 22:30 is minute 1350
    node(NotificationsSectionTestTags.QUIET_HOURS_START).performClick()
    node(NotificationsSectionTestTags.TIME_PICKER_DIALOG).assertIsDisplayed()
    node(NotificationsSectionTestTags.TIME_PICKER_CONFIRM).performClick()
    node(NotificationsSectionTestTags.TIME_PICKER_DIALOG).assertDoesNotExist()
    assertEquals(listOf("start" to 22 * 60 + 30), changes)

    node(NotificationsSectionTestTags.QUIET_HOURS_END).performClick()
    node(NotificationsSectionTestTags.TIME_PICKER_CANCEL).performClick()
    node(NotificationsSectionTestTags.TIME_PICKER_DIALOG).assertDoesNotExist()
    assertEquals(listOf("start" to 22 * 60 + 30), changes)

    node(NotificationsSectionTestTags.QUIET_HOURS_END).performClick()
    node(NotificationsSectionTestTags.TIME_PICKER_CONFIRM).performClick()
    assertEquals(listOf("start" to 22 * 60 + 30, "end" to 7 * 60 + 15), changes)
  }

  @Test
  fun quietHoursTurnedOffWhilePicking_closesThePicker_andTurningThemBackOnKeepsItClosed() {
    val state = mutableStateOf(loaded)
    composeTestRule.setContent {
      SpottedTheme(darkTheme = false) { NotificationsSection(state.value, callbacks) }
    }

    node(NotificationsSectionTestTags.QUIET_HOURS_START).performClick()
    composeTestRule.runOnIdle {
      state.value = loaded.copy(preferences = loaded.preferences.copy(quietHours = null))
    }

    node(NotificationsSectionTestTags.TIME_PICKER_DIALOG).assertDoesNotExist()

    composeTestRule.runOnIdle { state.value = loaded }

    node(NotificationsSectionTestTags.QUIET_HOURS_START).assertIsDisplayed()
    node(NotificationsSectionTestTags.TIME_PICKER_DIALOG).assertDoesNotExist()
  }

  // Only checks that the dark theme draws the section and its state; colours are not checked
  @Test
  fun darkTheme_drawsTheSectionAndItsState() {
    setContent(loaded, darkTheme = true)

    node(NotificationsSectionTestTags.SECTION).assertIsDisplayed()
    node(NotificationsSectionTestTags.THANKS_RECEIVED).assertIsEnabled().assertIsOff()
    node(NotificationsSectionTestTags.QUIET_HOURS_START).assertIsDisplayed()
  }

  @Test
  fun formatMinute_padsHoursAndMinutes() {
    assertEquals("00:00", formatMinute(0))
    assertEquals("07:05", formatMinute(7 * 60 + 5))
    assertEquals("23:59", formatMinute(23 * 60 + 59))
  }
}
