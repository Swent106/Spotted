// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.settings.FakeSettingsRepository
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import com.android.spotted.ui.MainViewModel
import com.android.spotted.ui.components.OfflineBannerTestTags
import com.android.spotted.ui.theme.SpottedTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The whole app wiring: [SpottedApp] shows the offline banner from what its [MainViewModel] reads
 * from the [NetworkMonitor], and hides it when the connection comes back, on the start screen
 * (Home) of a signed-in user.
 */
@RunWith(AndroidJUnit4::class)
class SpottedAppOfflineBannerTest {

  @get:Rule val composeTestRule = createComposeRule()

  /** The phone's connection, changed by the tests. */
  private val online = MutableStateFlow(false)

  private val network =
      object : NetworkMonitor {
        override fun isOnline() = online.value

        override val onlineChanges = online
      }

  /** Granted beforehand, so no system dialog covers Home. */
  @Before
  fun grantPermissions() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val packageName = instrumentation.targetContext.packageName
    val permissions =
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) +
            if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS)
            else emptyList()
    permissions.forEach { instrumentation.uiAutomation.grantRuntimePermission(packageName, it) }
  }

  /** A signed-in user with a profile, so the app starts on Home. */
  private fun startApp() {
    val auth = FakeAuthRepository()
    val users = FakeUserRepository()
    runBlocking {
      val user = auth.signInWithGoogle("token").getOrThrow()
      users.saveUser(UserProfile(uid = user.uid, name = "Rayen", email = "rayen@example.com"))
    }
    val viewModel = MainViewModel(auth, users, network, FakeSettingsRepository())
    composeTestRule.setContent { SpottedTheme { SpottedApp(viewModel = viewModel) } }
  }

  private fun bannerShown() =
      composeTestRule
          .onAllNodes(hasTestTag(OfflineBannerTestTags.BANNER))
          .fetchSemanticsNodes()
          .isNotEmpty()

  @Test
  fun offline_theAppShowsTheBanner_andHidesItWhenTheConnectionIsBack() {
    startApp()

    composeTestRule.waitUntil(TIMEOUT_MILLIS) { bannerShown() }

    online.value = true

    composeTestRule.waitUntil(TIMEOUT_MILLIS) { !bannerShown() }
  }

  @Test
  fun online_theAppShowsNoBanner_untilTheConnectionIsLost() {
    online.value = true
    startApp()
    composeTestRule.waitForIdle()
    check(!bannerShown()) { "No banner expected while online" }

    online.value = false

    composeTestRule.waitUntil(TIMEOUT_MILLIS) { bannerShown() }
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
  }
}
