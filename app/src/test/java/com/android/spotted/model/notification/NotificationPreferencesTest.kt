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
  fun quietHours_acrossMidnight_andAtTheBoundsOfTheDay_areAccepted() {
    // Not throwing is the check
    QuietHours(startMinute = 22 * 60, endMinute = 7 * 60)
    QuietHours(startMinute = 0, endMinute = 1439)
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

  @Test
  fun of_withValidMinutes_returnsThoseQuietHours() {
    assertEquals(QuietHours(1320, 420), QuietHours.of(1320, 420))
    assertEquals(QuietHours(0, 1439), QuietHours.of(0, 1439))
  }

  @Test
  fun of_withInvalidMinutes_returnsNull_insteadOfThrowing() {
    assertNull("before 00:00", QuietHours.of(-1, 420))
    assertNull("start at 24:00", QuietHours.of(1440, 420))
    assertNull("end at 24:00", QuietHours.of(1320, 1440))
    assertNull("equal bounds", QuietHours.of(600, 600))
  }
}
