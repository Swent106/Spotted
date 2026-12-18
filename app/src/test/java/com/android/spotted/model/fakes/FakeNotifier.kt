// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.alert.Alert
import com.android.spotted.model.notification.Notifier
import com.android.spotted.model.notification.SightingNotification
import com.android.spotted.model.thanks.Thanks

/**
 * [Notifier] that records what would have been posted, in [sightings], [nearbyAlerts] and [thanks],
 * and the ids of the ones posted silently in [silentIds].
 */
class FakeNotifier : Notifier {
  val sightings = mutableListOf<SightingNotification>()
  val nearbyAlerts = mutableListOf<Pair<Alert, Double>>()
  val thanks = mutableListOf<Thanks>()
  /** Sighting, alert and thanks ids of the notifications posted silently. */
  val silentIds = mutableListOf<String>()

  override fun notifySighting(notification: SightingNotification, silent: Boolean) {
    sightings += notification
    if (silent) silentIds += notification.sightingId
  }

  override fun notifyNearbyAlert(alert: Alert, distanceKm: Double, silent: Boolean) {
    nearbyAlerts += alert to distanceKm
    if (silent) silentIds += alert.id
  }

  override fun notifyThanks(thanks: Thanks, silent: Boolean) {
    this.thanks += thanks
    if (silent) silentIds += thanks.id
  }
}
