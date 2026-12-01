// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks [showsAppOfflineBanner]: on which screens the app-wide offline banner shows. */
class AppOfflineBannerRuleTest {

  @Test
  fun offline_onAScreenWithoutItsOwnBanner_shows() {
    assertTrue(showsAppOfflineBanner(isOnline = false, route = Route.MAP))
    assertTrue(showsAppOfflineBanner(isOnline = false, route = Route.PROFILE))
    assertTrue(showsAppOfflineBanner(isOnline = false, route = Route.ALERT_DETAIL))
  }

  @Test
  fun online_neverShows() {
    assertFalse(showsAppOfflineBanner(isOnline = true, route = Route.MAP))
  }

  @Test
  fun offline_onHomeAndReportSighting_doesNotShow_theyHaveTheirOwnBanner() {
    assertFalse(showsAppOfflineBanner(isOnline = false, route = Route.HOME))
    assertFalse(showsAppOfflineBanner(isOnline = false, route = Route.REPORT_SIGHTING))
    assertFalse(showsAppOfflineBanner(isOnline = false, route = Route.NEW_SIGHTING))
  }

  @Test
  fun offline_beforeSignInIsDone_doesNotShow() {
    assertFalse(showsAppOfflineBanner(isOnline = false, route = Route.SIGNIN))
    assertFalse(showsAppOfflineBanner(isOnline = false, route = Route.PERSONAL_INFO))
    assertFalse(showsAppOfflineBanner(isOnline = false, route = Route.ADD_PETS))
  }

  @Test
  fun offline_beforeTheFirstScreenIsOpen_doesNotShow() {
    assertFalse(showsAppOfflineBanner(isOnline = false, route = null))
  }
}
