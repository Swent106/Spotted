// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

/**
 * Which notifications a user wants. Every type is on by default, and there are no quiet hours: a
 * user who never saved preferences gets [NotificationPreferences()][NotificationPreferences].
 *
 * @property newSightingOnMyAlert a sighting was sent on one of my lost-pet alerts.
 * @property lostPetNearHome a pet was reported lost near my home.
 * @property thanksReceived someone thanked me for a sighting.
 * @property quietHours when notifications make no sound or pop-up, or null for never.
 */
data class NotificationPreferences(
    val newSightingOnMyAlert: Boolean = true,
    val lostPetNearHome: Boolean = true,
    val thanksReceived: Boolean = true,
    val quietHours: QuietHours? = null,
)

/**
 * A daily quiet period, from [startMinute] (included) to [endMinute] (excluded), in minutes since
 * midnight. It crosses midnight when [endMinute] is before [startMinute] (22:00–07:00).
 *
 * The two must differ: equal bounds could mean "never quiet" as well as "always quiet". Same checks
 * as the Firestore rules.
 */
data class QuietHours(val startMinute: Int, val endMinute: Int) {
  init {
    require(startMinute in MINUTES_OF_DAY) { "startMinute must be in $MINUTES_OF_DAY" }
    require(endMinute in MINUTES_OF_DAY) { "endMinute must be in $MINUTES_OF_DAY" }
    require(startMinute != endMinute) { "Quiet hours must start and end at different times" }
  }

  companion object {
    /** Minutes since midnight: 0 is 00:00, 1439 is 23:59. */
    val MINUTES_OF_DAY = 0 until 24 * 60

    /**
     * The quiet hours from [startMinute] to [endMinute], or null if they are not valid (a minute
     * outside the day, or equal bounds), so callers can check user input without catching.
     */
    fun of(startMinute: Int, endMinute: Int): QuietHours? =
        if (
            startMinute in MINUTES_OF_DAY && endMinute in MINUTES_OF_DAY && startMinute != endMinute
        ) {
          QuietHours(startMinute, endMinute)
        } else {
          null
        }
  }
}
