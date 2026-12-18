// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.alertdetail

import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus

/**
 * State for loading and presenting one alert. It intentionally contains no owner address.
 *
 * @property distanceText "600 m away" from the device position, else from the home; null when
 *   neither is known.
 * @property placeName where the pet was last seen, e.g. "Ouchy, Lausanne"; null while unknown.
 * @property ageYears the pet's age in whole years, from the birth year copied on the alert; null
 *   when unknown.
 * @property isOwnAlert true when the signed-in user published [alert], e.g. opened from a link they
 *   shared.
 * @property shareErrorMessage failure while preparing the alert share text; null otherwise.
 * @property sightings the alert's sightings that anyone can see, newest first: not the ones the
 *   owner dismissed nor the ones hidden by the votes.
 * @property sightingsErrorMessage failure while loading [sightings]; null otherwise.
 * @property ownerBlocked true once the signed-in user blocked the alert's owner: the screen then
 *   goes back, since their alert is hidden from now on.
 * @property isReported true once the alert was reported from this screen; it can't be again.
 * @property moderationMessage confirmation of a report ("Reported. Thank you."), shown once: the
 *   screen calls [AlertDetailViewModel.clearModerationMessage] after showing it.
 * @property moderationErrorMessage failure of a block or a report; null otherwise.
 * @property likelyArea where the pet most likely is, from the confirmed [sightings]; null until the
 *   owner confirms one.
 * @property reporterNames the short name of each reporter ("Marc D."), by reporter ID; absent while
 *   unknown, when the read fails or when they have none: the card then says "A Spotted user".
 * @property sightingPlaces where each sighting was seen, e.g. "Ouchy, Lausanne", by sighting ID;
 *   absent while unknown or when the place can't be named.
 */
data class AlertDetailUiState(
    val alert: Alert? = null,
    val isLoading: Boolean = false,
    val notFound: Boolean = false,
    val errorMessage: String? = null,
    val distanceText: String? = null,
    val placeName: String? = null,
    val ageYears: Int? = null,
    val isOwnAlert: Boolean = false,
    val shareErrorMessage: String? = null,
    val sightings: List<Sighting> = emptyList(),
    val sightingsErrorMessage: String? = null,
    val ownerBlocked: Boolean = false,
    val isReported: Boolean = false,
    val moderationMessage: String? = null,
    val moderationErrorMessage: String? = null,
    val likelyArea: LikelyArea? = null,
    val sightingPlaces: Map<String, String> = emptyMap(),
    val reporterNames: Map<String, String> = emptyMap(),
) {
  /** Someone else's alert can be reported, and its owner blocked. */
  val canModerate: Boolean
    get() = alert != null && !isOwnAlert

  /** Only an open alert of someone else: the rules refuse a sighting on your own alert. */
  val canReportSighting: Boolean
    get() = alert?.status == AlertStatus.OPEN && !isOwnAlert

  /** How many sightings the owner confirmed: the ones the [likelyArea] is based on. */
  val confirmedSightingCount: Int
    get() = sightings.count { it.status == SightingStatus.CONFIRMED }

  /**
   * The number of each sighting on the map and in the list, by sighting ID: 1 for the oldest, so
   * the numbers follow the pet's path (Figma 07).
   */
  val sightingNumbers: Map<String, Int>
    get() =
        sightings.sortedBy(Sighting::seenAtMillis).withIndex().associate { (index, sighting) ->
          sighting.id to index + 1
        }
}
