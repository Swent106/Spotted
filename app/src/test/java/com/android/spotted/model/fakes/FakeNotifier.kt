// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.alert.Alert
import com.android.spotted.model.notification.Notifier
import com.android.spotted.model.notification.SightingNotification

/**
 * [Notifier] that records what would have been posted, in [sightings] and [nearbyAlerts], and the
 * ids of the ones posted silently in [silentIds].
 */
class FakeNotifier : Notifier {
  val sightings = mutableListOf<SightingNotification>()
  val nearbyAlerts = mutableListOf<Pair<Alert, Double>>()
  /** Sighting ids and alert ids of the notifications posted silently. */
  val silentIds = mutableListOf<String>()

  override fun notifySighting(notification: SightingNotification, silent: Boolean) {
    sightings += notification
    if (silent) silentIds += notification.sightingId
  }

  override fun notifyNearbyAlert(alert: Alert, distanceKm: Double, silent: Boolean) {
    nearbyAlerts += alert to distanceKm
    if (silent) silentIds += alert.id
  }
}
