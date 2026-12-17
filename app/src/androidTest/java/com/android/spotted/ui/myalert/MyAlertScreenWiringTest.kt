// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.trust.TrustRepository
import com.android.spotted.model.trust.TrustScore
import com.android.spotted.utils.FakeOpenAlertsRepository
import com.android.spotted.utils.InMemorySightingRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * #666 regression tests: [MyAlertScreen] wired to a real [MyAlertViewModel].
 * - "Yes, Milo is home" closes the alert and shows "Milo is home!" right away; it never opens the
 *   found form first.
 * - "How was Milo found?" on that screen opens the form (it used to do nothing).
 * - Once the form saved its details, that button is gone: they are saved only once.
 */
@RunWith(AndroidJUnit4::class)
class MyAlertScreenWiringTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val alertRepository = InMemoryAlertRepository()
  private val authRepository = FakeAuthRepository()
  private val reloadAfterFound = mutableStateOf(false)
  private var howFoundClicks = 0
  private var reloadsHandled = 0

  @Before
  fun setUp() {
    runBlocking { authRepository.signInWithGoogle("token") }
    alertRepository.alert = ALERT
    val viewModel =
        MyAlertViewModel(
            alertId = ALERT.id,
            alertRepository = alertRepository,
            sightingRepository = InMemorySightingRepository(),
            trustRepository = UnusedTrustRepository,
            authRepository = authRepository,
        )
    composeTestRule.setContent {
      MyAlertScreen(
          viewModel = viewModel,
          onBack = {},
          onHowFound = { howFoundClicks++ },
          reloadAfterFound = reloadAfterFound.value,
          onReloadAfterFoundHandled = {
            reloadsHandled++
            reloadAfterFound.value = false
          },
      )
    }
    composeTestRule.waitForIdle()
  }

  private fun click(tag: String) {
    composeTestRule.onNodeWithTag(tag).performScrollTo().performClick()
    composeTestRule.waitForIdle()
  }

  private fun confirmPetIsHome() {
    click(MyAlertScreenTestTags.PET_HOME_BUTTON)
    composeTestRule.onNodeWithTag(MyAlertScreenTestTags.PET_HOME_DIALOG).assertIsDisplayed()
    composeTestRule.onNodeWithTag(MyAlertScreenTestTags.PET_HOME_CONFIRM).performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun yesPetIsHome_closesTheAlertAndShowsPetIsHome_beforeAnyForm() {
    confirmPetIsHome()

    composeTestRule.onNodeWithTag(MyAlertScreenTestTags.FOUND_SCREEN).assertIsDisplayed()
    assertEquals(1, alertRepository.closeCalls)
    assertEquals(AlertStatus.CLOSED, alertRepository.alert.status)
    // Closing writes no details: the form adds them later, if the owner wants to
    assertEquals(FoundDetails(), alertRepository.alert.found)
    // Bug 1: confirming used to open the found form instead of closing the alert
    assertEquals(0, howFoundClicks)
  }

  @Test
  fun howWasMiloFound_onPetIsHome_opensTheFoundForm() {
    confirmPetIsHome()

    // The actions stay on screen, outside the scrolling text
    composeTestRule.onNodeWithTag(MyAlertScreenTestTags.FOUND_HOW_FOUND).performClick()
    composeTestRule.waitForIdle()

    // Bug 2: the button was left with an empty default and did nothing
    assertEquals(1, howFoundClicks)
    assertEquals(0, alertRepository.addCalls)
  }

  @Test
  fun afterTheFormSavedItsDetails_petIsHomeStays_withoutTheFormButton() {
    confirmPetIsHome()
    composeTestRule.onNodeWithTag(MyAlertScreenTestTags.FOUND_HOW_FOUND).assertIsDisplayed()
    runBlocking {
      alertRepository.addFoundDetails(ALERT.id, FoundDetails(how = FoundHow.TAG_SCAN)).getOrThrow()
    }

    // What the found form's Send sets on the way back to My alert
    composeTestRule.runOnIdle { reloadAfterFound.value = true }
    composeTestRule.waitForIdle()

    assertEquals(1, reloadsHandled)
    composeTestRule.onNodeWithTag(MyAlertScreenTestTags.FOUND_SCREEN).assertIsDisplayed()
    composeTestRule.onNodeWithTag(MyAlertScreenTestTags.FOUND_HOW_FOUND).assertDoesNotExist()
  }

  /** One alert in memory: closing and adding details change it, as the real repository does. */
  private class InMemoryAlertRepository(
      private val delegate: AlertRepository = FakeOpenAlertsRepository()
  ) : AlertRepository by delegate {
    lateinit var alert: Alert
    var closeCalls = 0
    var addCalls = 0

    override suspend fun getAlertById(id: String) = Result.success(alert.takeIf { it.id == id })

    override suspend fun closeAlert(alertId: String, found: FoundDetails): Result<Unit> {
      closeCalls++
      if (alert.status == AlertStatus.OPEN) {
        alert = alert.copy(status = AlertStatus.CLOSED, closedAtMillis = 1L, found = found)
      }
      return Result.success(Unit)
    }

    override suspend fun addFoundDetails(alertId: String, found: FoundDetails): Result<Unit> {
      addCalls++
      if (alert.status != AlertStatus.CLOSED) return Result.failure(IllegalStateException())
      if (alert.found == FoundDetails()) alert = alert.copy(found = found)
      return Result.success(Unit)
    }
  }

  /** No sightings here, so no trust is ever read or changed. */
  private object UnusedTrustRepository : TrustRepository {
    override suspend fun getTrust(uid: String): Result<TrustScore> = error("unused")

    override suspend fun confirmSighting(sightingId: String): Result<Unit> = error("unused")

    override suspend fun restoreSighting(sightingId: String): Result<Unit> = error("unused")
  }

  private companion object {
    val ALERT =
        Alert(
            id = "alert-milo",
            petId = "pet-milo",
            ownerId = "fake_uid_from_token",
            lastKnownLocation = Location(46.52, 6.63),
            lostAtMillis = 0L,
            petName = "Milo",
            petSpecies = Species.CAT,
        )
  }
}
