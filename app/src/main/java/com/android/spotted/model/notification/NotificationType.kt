// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

/** The kinds of notification a user can turn on or off in [NotificationPreferences]. */
enum class NotificationType {
  /** A sighting was sent on one of my lost-pet alerts. */
  NEW_SIGHTING_ON_MY_ALERT,
  /** A pet was reported lost near my home. */
  LOST_PET_NEAR_HOME,
  /** Someone thanked me for a sighting. */
  THANKS_RECEIVED,
}

/** How a notification reaches the user. */
enum class NotificationDelivery {
  /** Not posted: the user turned this type off. */
  NONE,
  /** Posted without sound or pop-up: it is quiet hours. */
  SILENT,
  /** Posted as usual. */
  NORMAL,
}
