// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPreferencesTest {

  @Test
  fun defaults_turnEveryTypeOn_withoutQuietHours() {
    val preferences = NotificationPreferences()

    assertTrue(preferences.newSightingOnMyAlert)
    assertTrue(preferences.lostPetNearHome)
    assertTrue(preferences.thanksReceived)
    assertNull(preferences.quietHours)
  }

  @Test
  fun quietHours_acrossMidnight_areAccepted() {
    val night = QuietHours(startMinute = 22 * 60, endMinute = 7 * 60)

    assertEquals(1320, night.startMinute)
    assertEquals(420, night.endMinute)
  }

  @Test
  fun quietHours_atTheBoundsOfTheDay_areAccepted() {
    val wholeDayButOneMinute = QuietHours(startMinute = 0, endMinute = 1439)

    assertEquals(0, wholeDayButOneMinute.startMinute)
    assertEquals(1439, wholeDayButOneMinute.endMinute)
  }

  @Test
  fun quietHours_withAMinuteOutsideTheDay_areRefused() {
    assertThrows(IllegalArgumentException::class.java) { QuietHours(-1, 420) }
    assertThrows(IllegalArgumentException::class.java) { QuietHours(1320, 1440) }
  }

  @Test
  fun quietHours_startingAndEndingAtTheSameMinute_areRefused() {
    assertThrows(IllegalArgumentException::class.java) { QuietHours(600, 600) }
  }
}
