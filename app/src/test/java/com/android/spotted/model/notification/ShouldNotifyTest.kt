// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

import com.android.spotted.model.notification.NotificationDelivery.NONE
import com.android.spotted.model.notification.NotificationDelivery.NORMAL
import com.android.spotted.model.notification.NotificationDelivery.SILENT
import com.android.spotted.model.notification.NotificationType.LOST_PET_NEAR_HOME
import com.android.spotted.model.notification.NotificationType.NEW_SIGHTING_ON_MY_ALERT
import com.android.spotted.model.notification.NotificationType.THANKS_RECEIVED
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ShouldNotifyTest {

  @Test
  fun missingPreferences_notifyEveryTypeNormally_atAnyTime() {
    for (type in NotificationType.entries) {
      for (minute in listOf(0, at(3, 0), at(12, 0), 1439)) {
        assertEquals("$type at $minute", NORMAL, shouldNotify(type, null, minute))
      }
    }
  }

  @Test
  fun defaultPreferences_notifyEveryTypeNormally() {
    for (type in NotificationType.entries) {
      assertEquals(type.name, NORMAL, shouldNotify(type, NotificationPreferences(), at(12, 0)))
    }
  }

  @Test
  fun eachTypeTurnedOff_isNotNotified_whileTheOthersStillAre() {
    val turnedOff =
        mapOf(
            NEW_SIGHTING_ON_MY_ALERT to NotificationPreferences(newSightingOnMyAlert = false),
            LOST_PET_NEAR_HOME to NotificationPreferences(lostPetNearHome = false),
            THANKS_RECEIVED to NotificationPreferences(thanksReceived = false),
        )

    for ((off, preferences) in turnedOff) {
      for (type in NotificationType.entries) {
        val expected = if (type == off) NONE else NORMAL
        assertEquals("$type with $off off", expected, shouldNotify(type, preferences, at(12, 0)))
      }
    }
  }

  @Test
  fun quietHoursWithinTheDay_areSilentInside_andNormalOutside() {
    val lunch = withQuietHours(at(12, 0), at(14, 0))

    assertEquals(NORMAL, shouldNotify(NEW_SIGHTING_ON_MY_ALERT, lunch, at(11, 59)))
    assertEquals(SILENT, shouldNotify(NEW_SIGHTING_ON_MY_ALERT, lunch, at(12, 0)))
    assertEquals(SILENT, shouldNotify(NEW_SIGHTING_ON_MY_ALERT, lunch, at(13, 0)))
    assertEquals(SILENT, shouldNotify(NEW_SIGHTING_ON_MY_ALERT, lunch, at(13, 59)))
    assertEquals(NORMAL, shouldNotify(NEW_SIGHTING_ON_MY_ALERT, lunch, at(14, 0)))
  }

  @Test
  fun quietHoursAcrossMidnight_areSilentOnBothSidesOfMidnight_andNormalDuringTheDay() {
    val night = withQuietHours(at(22, 0), at(7, 0))

    assertEquals(NORMAL, shouldNotify(LOST_PET_NEAR_HOME, night, at(21, 59)))
    assertEquals(SILENT, shouldNotify(LOST_PET_NEAR_HOME, night, at(22, 0)))
    assertEquals(SILENT, shouldNotify(LOST_PET_NEAR_HOME, night, at(23, 59)))
    assertEquals(SILENT, shouldNotify(LOST_PET_NEAR_HOME, night, at(0, 0)))
    assertEquals(SILENT, shouldNotify(LOST_PET_NEAR_HOME, night, at(6, 59)))
    assertEquals(NORMAL, shouldNotify(LOST_PET_NEAR_HOME, night, at(7, 0)))
    assertEquals(NORMAL, shouldNotify(LOST_PET_NEAR_HOME, night, at(12, 0)))
  }

  @Test
  fun quietHoursCoveringAlmostTheWholeDay_leaveOnlyTheLastMinuteNormal() {
    val allDay = withQuietHours(0, 1439)

    assertEquals(SILENT, shouldNotify(THANKS_RECEIVED, allDay, 0))
    assertEquals(SILENT, shouldNotify(THANKS_RECEIVED, allDay, 1438))
    assertEquals(NORMAL, shouldNotify(THANKS_RECEIVED, allDay, 1439))
  }

  @Test
  fun aTypeTurnedOff_staysOff_duringQuietHoursToo() {
    val offAtNight = withQuietHours(at(22, 0), at(7, 0)).copy(newSightingOnMyAlert = false)

    assertEquals(NONE, shouldNotify(NEW_SIGHTING_ON_MY_ALERT, offAtNight, at(23, 0)))
    assertEquals(NONE, shouldNotify(NEW_SIGHTING_ON_MY_ALERT, offAtNight, at(12, 0)))
    assertEquals(SILENT, shouldNotify(LOST_PET_NEAR_HOME, offAtNight, at(23, 0)))
  }

  @Test
  fun minuteOfDay_countsMinutesSinceMidnight_inTheGivenZone() {
    val utc = ZoneOffset.UTC
    val zurich = ZoneId.of("Europe/Zurich")
    val tenPastTen = LocalDateTime.of(2026, 11, 30, 22, 10).toInstant(utc).toEpochMilli()

    assertEquals(at(22, 10), minuteOfDay(tenPastTen, utc))
    // Zurich is UTC+1 in winter: one hour later there
    assertEquals(at(23, 10), minuteOfDay(tenPastTen, zurich))
    assertEquals(
        0,
        minuteOfDay(LocalDateTime.of(2026, 1, 1, 0, 0).toInstant(utc).toEpochMilli(), utc),
    )
  }

  private fun at(hour: Int, minute: Int) = hour * 60 + minute

  private fun withQuietHours(start: Int, end: Int) =
      NotificationPreferences(quietHours = QuietHours(start, end))
}
