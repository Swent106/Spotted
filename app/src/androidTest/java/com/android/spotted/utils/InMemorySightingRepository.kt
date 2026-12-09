// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.utils

import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.sighting.SightingStatus
import kotlinx.coroutines.flow.flowOf

/**
 * [SightingRepository] for UI tests: keeps the reported sightings in memory, so a test can check
 * what was sent (the unit test fake is not visible from androidTest).
 */
class InMemorySightingRepository : SightingRepository {
  private val sightings = mutableListOf<Sighting>()

  /** The sightings reported so far, oldest first. */
  val reported: List<Sighting>
    get() = sightings.toList()

  override fun getNewId() = "sighting-${sightings.size + 1}"

  override suspend fun reportSighting(sighting: Sighting): Result<Unit> {
    sightings.add(sighting)
    return Result.success(Unit)
  }

  override suspend fun getSightingsForAlert(alertId: String) =
      Result.success(sightings.filter { it.alertId == alertId })

  override fun observeSightingsForAlert(alertId: String) =
      flowOf(Result.success(sightings.filter { it.alertId == alertId }))

  override fun observeSightingsByReporter(reporterId: String) =
      flowOf(Result.success(sightings.filter { it.reporterId == reporterId }))

  override suspend fun setSightingStatus(sightingId: String, status: SightingStatus) =
      Result.success(Unit)
}
