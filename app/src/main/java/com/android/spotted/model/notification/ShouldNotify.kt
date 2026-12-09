// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

import java.time.Instant
import java.time.ZoneId

/**
 * How a notification of [type] reaches a user with [preferences] at [nowMinutes] (minutes since
 * midnight, local time): [NotificationDelivery.NONE] if they turned the type off,
 * [NotificationDelivery.SILENT] during their quiet hours, else [NotificationDelivery.NORMAL].
 *
 * Null [preferences] (never saved, or unreadable) mean everything on and no quiet hours.
 */
fun shouldNotify(
    type: NotificationType,
    preferences: NotificationPreferences?,
    nowMinutes: Int,
): NotificationDelivery {
  val prefs = preferences ?: NotificationPreferences()
  val isOn =
      when (type) {
        NotificationType.NEW_SIGHTING_ON_MY_ALERT -> prefs.newSightingOnMyAlert
        NotificationType.LOST_PET_NEAR_HOME -> prefs.lostPetNearHome
        NotificationType.THANKS_RECEIVED -> prefs.thanksReceived
      }
  return when {
    !isOn -> NotificationDelivery.NONE
    prefs.quietHours?.contains(nowMinutes) == true -> NotificationDelivery.SILENT
    else -> NotificationDelivery.NORMAL
  }
}

/** The minutes since midnight in [zone] at [epochMillis]: 0 at 00:00, 1439 at 23:59. */
fun minuteOfDay(epochMillis: Long, zone: ZoneId): Int {
  val time = Instant.ofEpochMilli(epochMillis).atZone(zone)
  return time.hour * 60 + time.minute
}

/** Whether [minute] is in these quiet hours: the start is included, the end is not. */
private fun QuietHours.contains(minute: Int): Boolean =
    if (startMinute < endMinute) {
      minute in startMinute until endMinute
    } else {
      // Across midnight (22:00–07:00): from the start to midnight, or from midnight to the end
      minute >= startMinute || minute < endMinute
    }
