// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.buildAlertLink
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeAddressRepository
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.FakeSightingRepository
import com.android.spotted.model.fakes.FakeTrustRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** [MyAlertScreen] connects the ViewModel to the screen and leaves once the alert is closed. */
@RunWith(AndroidJUnit4::class)
class MyAlertScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val alertRepository = FakeAlertRepository()
  private val authRepository = FakeAuthRepository()
  private lateinit var viewModel: MyAlertViewModel
  private lateinit var viewModelState: androidx.compose.runtime.MutableState<MyAlertViewModel>
  private var backs = 0

  @Before
  fun setUp() = runBlocking {
    authRepository.signInWithGoogle("token")
    alertRepository.publishAlert(ALERT)
    viewModel =
        MyAlertViewModel(
            alertId = ALERT.id,
            alertRepository = alertRepository,
            sightingRepository = FakeSightingRepository(),
            trustRepository = FakeTrustRepository(),
            authRepository = authRepository,
            addressRepository = FakeAddressRepository(name = "Ouchy, Lausanne"),
        )
    viewModelState = mutableStateOf(viewModel)
    composeTestRule.setContent {
      MyAlertScreen(viewModel = viewModelState.value, onBack = { backs++ })
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun openAlert_staysOnTheScreen() {
    assertEquals(ALERT, viewModel.uiState.value.alert)
    assertEquals(0, backs)
  }

  @Test
  fun alreadyClosedAlert_goesBackWithoutShowingNextSteps() = runBlocking {
    alertRepository.closeAlert(ALERT.id).getOrThrow()
    viewModel =
        MyAlertViewModel(
            alertId = ALERT.id,
            alertRepository = alertRepository,
            sightingRepository = FakeSightingRepository(),
            trustRepository = FakeTrustRepository(),
            authRepository = authRepository,
            addressRepository = FakeAddressRepository(name = "Ouchy, Lausanne"),
        )
    viewModelState.value = viewModel
    composeTestRule.waitForIdle()

    assertEquals(1, backs)
    assertFalse(viewModel.uiState.value.showFoundNextSteps)
    composeTestRule
        .onNodeWithTag(MyAlertScreenTestTags.FOUND_NEXT_STEPS_DIALOG, useUnmergedTree = true)
        .assertDoesNotExist()
  }

  @Test
  fun petHome_closesTheAlert_andShowsNextSteps() {
    viewModel.markFound()
    composeTestRule.waitForIdle()

    assertEquals(true, viewModel.uiState.value.isClosed)
    assertEquals(0, backs)
    composeTestRule
        .onNodeWithTag(MyAlertScreenTestTags.FOUND_NEXT_STEPS_DIALOG, useUnmergedTree = true)
        .assertIsDisplayed()

    composeTestRule
        .onNodeWithTag(MyAlertScreenTestTags.FOUND_SKIP, useUnmergedTree = true)
        .performClick()
    assertEquals(1, backs)
  }

  @Test
  fun share_opensTheShareSheetWithTheAlertLink() {
    composeTestRule
        .onNodeWithTag(MyAlertScreenTestTags.SHARE_BUTTON, useUnmergedTree = true)
        .performScrollTo()
        .performClick()

    val chooser =
        shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
            .nextStartedActivity
    assertEquals(Intent.ACTION_CHOOSER, chooser.action)
    @Suppress("DEPRECATION") val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
    assertEquals(
        "Luna is missing near Ouchy, Lausanne. Have you seen them? " +
            buildAlertLink(ALERT.id).getOrThrow(),
        send?.getStringExtra(Intent.EXTRA_TEXT),
    )
  }

  private companion object {
    val ALERT =
        Alert(
            id = "alert-1",
            petId = "pet-1",
            // FakeAuthRepository signs in this user
            ownerId = "fake_uid_from_token",
            lastKnownLocation = Location(46.2, 6.1),
            lostAtMillis = 1_700_000_000_000L,
            petName = "Luna",
            petSpecies = Species.CAT,
        )
  }
}
