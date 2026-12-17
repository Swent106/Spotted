// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import android.content.res.Resources
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.model.Pet.ageInYears
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.ui.components.asString
import com.android.spotted.ui.components.labelRes
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/** "12 min ago", "2 h ago", "yesterday", "3 days ago". A time in the future counts as now. */
internal fun timeAgo(pastMillis: Long, nowMillis: Long, resources: Resources): String {
  val minutes = ((nowMillis - pastMillis) / 60_000).coerceAtLeast(0)
  return when {
    minutes < 60 -> resources.getString(R.string.time_ago_minutes, minutes)
    minutes < 24 * 60 -> resources.getString(R.string.time_ago_hours, minutes / 60)
    minutes < 48 * 60 -> resources.getString(R.string.time_ago_yesterday)
    else ->
        (minutes / (24 * 60)).toInt().let {
          resources.getQuantityString(R.plurals.time_ago_days, it, it)
        }
  }
}

/**
 * "Cat · 3 yrs · Male" under a lost pet's name: its species, then its age and its sex when known.
 * The age is the shared [ageInYears], so it matches Pet profile and Alert detail.
 */
internal fun petSummary(alert: Alert, nowMillis: Long, resources: Resources): String {
  val species = resources.getString(alert.petSpecies.labelRes())
  val age =
      ageInYears(alert.petBirthYear, nowMillis)?.let { years ->
        if (years == 0) resources.getString(R.string.pet_age_under_one_year_short)
        else resources.getQuantityString(R.plurals.pet_age_years_short, years, years)
      }
  val sex = alert.petSex.labelRes()?.let(resources::getString)
  return listOfNotNull(species, age, sex).joinToString(" · ")
}

/**
 * "600 m away · 3 sightings" on an alert card: the distance and the count when known, or null when
 * neither is. No more than [SightingRepository.MAX_RESULTS] sightings can be read, so a count at
 * that cap shows as "100+ sightings".
 */
internal fun whereText(distanceText: String?, sightingCount: Int?, resources: Resources): String? {
  val sightings = sightingCount?.let {
    if (it >= SightingRepository.MAX_RESULTS)
        resources.getString(R.string.home_alert_sightings_at_least, SightingRepository.MAX_RESULTS)
    else resources.getQuantityString(R.plurals.home_alert_sightings, it, it)
  }
  return listOfNotNull(distanceText, sightings).joinToString(" · ").ifEmpty { null }
}

/** Label above the lost pets, e.g. "PLAINPALAIS, GENEVA · 3 KM AROUND YOU". */
internal fun areaLabel(
    homeArea: String,
    resources: Resources,
    radiusKm: Int = HomeViewModel.DEFAULT_RADIUS_KM.toInt(),
): String {
  val radius = resources.getString(R.string.home_area_radius, radiusKm)
  return if (homeArea.isBlank()) radius
  else resources.getString(R.string.home_area_with_radius, homeArea.trim().uppercase(), radius)
}

/**
 * "Lost near you": title with the number of nearby alerts ([HomeUiState.lostPetsCount], not only
 * the cards), then the [AlertCarousel] of [HomeUiState.carouselAlerts], nearest first (Figma "05f ·
 * Home · Lost pets carousel").
 */
internal fun LazyListScope.lostPetsSection(
    state: HomeUiState,
    onAlertClick: (String) -> Unit,
    onSeenPetClick: (String) -> Unit,
    onRetryClick: () -> Unit,
) {
  val lostPets = state.carouselAlerts
  val error = lostPets.errorMessage

  item(key = "alertsTitle") {
    LostPetsTitle(state.homeArea, state.alertRadiusKm, state.lostPetsCount)
  }
  when {
    lostPets.isLoading && lostPets.items.isEmpty() ->
        item(key = "alertsLoader") { SectionLoader(HomeScreenTestTags.ALERTS_LOADER) }
    error != null && lostPets.items.isEmpty() ->
        item(key = "alertsError") { AlertsError(error.asString(), onRetryClick) }
    lostPets.isEmpty ->
        item(key = "alertsEmpty") {
          SectionMessage(
              stringResource(HomeScreenTexts.NO_LOST_PETS),
              SpottedTheme.colors.textSecondary,
              HomeScreenTestTags.ALERTS_EMPTY,
          )
        }
  }

  if (state.isOffline) {
    item(key = "alertsOfflineBanner") { OfflineBanner(onRetryClick) }
  }

  if (lostPets.items.isNotEmpty()) {
    item(key = "alertCarousel") {
      // Edge to edge, as in the Figma: the next card peeks out of the right edge of the screen
      AlertCarousel(
          lostPets.items,
          state.nowMillis,
          state.distanceTexts,
          state.sightingCounts,
          onAlertClick,
          onSeenPetClick,
          Modifier.padding(top = 14.dp).fullBleed(LIST_SIDE_PADDING),
          contentPadding = PaddingValues(horizontal = LIST_SIDE_PADDING),
      )
    }
  }
  if (error != null && lostPets.items.isNotEmpty()) {
    item(key = "alertsError") { AlertsError(error.asString(), onRetryClick) }
  }
}

@Composable
private fun OfflineBanner(onRetryClick: () -> Unit) {
  Row(
      modifier =
          Modifier.padding(top = 10.dp)
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(SpottedTheme.colors.surface)
              .padding(horizontal = 12.dp, vertical = 4.dp)
              .testTag(HomeScreenTestTags.OFFLINE_BANNER),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
        stringResource(HomeScreenTexts.OFFLINE_ALERTS),
        style = jakarta(12, 16f, FontWeight.Medium, SpottedTheme.colors.ink),
    )
    TextButton(
        onClick = onRetryClick,
        modifier = Modifier.testTag(HomeScreenTestTags.OFFLINE_RETRY),
    ) {
      Text(stringResource(HomeScreenTexts.RETRY), color = SpottedTheme.colors.blueText)
    }
  }
}

@Composable
private fun AlertsError(message: String, onRetryClick: () -> Unit) {
  SectionError(
      message,
      HomeScreenTestTags.ALERTS_ERROR,
      HomeScreenTestTags.ALERTS_RETRY,
      onRetryClick,
  )
}

/** "📍 GENEVA · 3 KM AROUND YOU" above "2 pets missing near you", as in the Figma. */
@Composable
private fun LostPetsTitle(homeArea: String, alertRadiusKm: Int, count: Int) {
  Column(
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.padding(top = 24.dp).fillMaxWidth(),
  ) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
      Image(
          painterResource(R.drawable.ic_pin),
          contentDescription = null,
          colorFilter = ColorFilter.tint(SpottedTheme.colors.blue),
          modifier = Modifier.size(width = 10.dp, height = 13.dp),
      )
      Text(
          areaLabel(homeArea, LocalResources.current, alertRadiusKm),
          style =
              jakarta(
                  11,
                  14f,
                  FontWeight.SemiBold,
                  SpottedTheme.colors.textSecondary,
                  spacing = 0.66f,
              ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
    }
    Text(
        pluralStringResource(R.plurals.home_pets_missing_near_you, count, count),
        style = jakarta(20, 25f, FontWeight.Bold, SpottedTheme.colors.ink),
        modifier = Modifier.testTag(HomeScreenTestTags.ALERTS_TITLE),
    )
  }
}
