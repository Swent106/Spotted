// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.model.Pet.PetRepositoryLocal
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.notification.FakeNotificationPreferencesRepository
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.model.settings.FakeLanguageRepository
import com.android.spotted.model.settings.FakeSettingsRepository
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.utils.FakeOpenAlertsRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [SettingsScreen] wired to a real [NotificationPreferencesViewModel] over the in-memory
 * repository: a switch saves, the quiet hours save their times, and a failed save shows its error.
 */
@RunWith(AndroidJUnit4::class)
class NotificationsSettingsWiringTest {
  private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

  @get:Rule val composeTestRule = createComposeRule()

  private val authRepository = FakeAuthRepository()
  private val preferencesRepository = FakeNotificationPreferencesRepository()
  private lateinit var uid: String

  @Before
  fun setUp() = runTest {
    uid = authRepository.signInWithGoogle("token").getOrThrow().uid
    val settingsViewModel =
        SettingsViewModel(
            authRepository,
            FakeUserRepository(),
            PetRepositoryLocal(),
            FakeOpenAlertsRepository(),
            FakeSettingsRepository(),
            FakeLanguageRepository(),
        )
    val notificationsViewModel =
        NotificationPreferencesViewModel(authRepository, preferencesRepository)
    composeTestRule.setContent {
      SettingsScreen(viewModel = settingsViewModel, notificationsViewModel = notificationsViewModel)
    }
    composeTestRule.waitForIdle()
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag).performScrollTo()

  private fun saved(): NotificationPreferences = runBlocking {
    preferencesRepository.getPreferences(uid).getOrThrow()
  }

  @Test
  fun togglingASwitch_savesIt_andShowsTheSavedValue() {
    // Enabled: the defaults show while loading, and a click then would be ignored
    node(NotificationsSectionTestTags.THANKS_RECEIVED).assertIsEnabled().assertIsOn().performClick()

    composeTestRule.waitForIdle()
    assertEquals(NotificationPreferences(thanksReceived = false), saved())
    node(NotificationsSectionTestTags.THANKS_RECEIVED).assertIsOff()
  }

  @Test
  fun quietHours_turnOnWithTheDefaultTimes_andSaveAPickedTime() {
    node(NotificationsSectionTestTags.QUIET_HOURS).assertIsEnabled().assertIsOff().performClick()

    composeTestRule.waitForIdle()
    assertEquals(NotificationPreferencesViewModel.DEFAULT_QUIET_HOURS, saved().quietHours)
    node(NotificationsSectionTestTags.QUIET_HOURS_START).assertTextContains("22:00")
    node(NotificationsSectionTestTags.QUIET_HOURS_END).assertTextContains("07:00")

    // OK keeps the time shown on the picker; it is the default, so count the saves to see the
    // end time was really sent
    val savesBefore = preferencesRepository.saveCalls
    node(NotificationsSectionTestTags.QUIET_HOURS_END).performClick()
    composeTestRule.onNodeWithTag(NotificationsSectionTestTags.TIME_PICKER_CONFIRM).performClick()
    composeTestRule.waitForIdle()
    assertEquals(savesBefore + 1, preferencesRepository.saveCalls)
    assertEquals(QuietHours(22 * 60, 7 * 60), saved().quietHours)

    node(NotificationsSectionTestTags.QUIET_HOURS).performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, saved().quietHours)
    composeTestRule
        .onNodeWithTag(NotificationsSectionTestTags.QUIET_HOURS_START)
        .assertDoesNotExist()
  }

  @Test
  fun failedSave_showsTheError_andKeepsTheSwitch() {
    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).assertIsOn()

    // Saves fail from now on; reading already happened
    preferencesRepository.failure = RuntimeException("offline")
    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).performClick()
    composeTestRule.waitForIdle()

    node(NotificationsSectionTestTags.SAVE_ERROR)
        .assertIsDisplayed()
        .assertTextEquals(NotificationPreferencesViewModel.SAVE_FAILED.asString(resources))
    node(NotificationsSectionTestTags.LOST_PET_NEAR_HOME).assertIsOn()
  }
}
