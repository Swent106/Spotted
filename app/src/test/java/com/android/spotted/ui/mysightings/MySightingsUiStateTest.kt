// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.mysightings

import com.android.spotted.model.sighting.SightingStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class MySightingsUiStateTest {

  private fun row(
      alertId: String? = "alert",
      petName: String? = "Milo",
      status: SightingStatus = SightingStatus.PENDING,
      isAlertOpen: Boolean = true,
  ) = MySightingRow("s", petName, 0L, "Carouge", status, alertId, isAlertOpen)

  @Test
  fun outcome_followsTheAlertAndTheOwnersDecision() {
    val cases =
        listOf(
            row(alertId = null, petName = null, isAlertOpen = false) to SightingOutcome.STRAY,
            row(petName = null, isAlertOpen = false) to SightingOutcome.UNAVAILABLE,
            row(status = SightingStatus.PENDING) to SightingOutcome.WAITING,
            row(status = SightingStatus.CONFIRMED) to SightingOutcome.CONFIRMED,
            row(status = SightingStatus.CONFIRMED, isAlertOpen = false) to SightingOutcome.HOME,
            row(status = SightingStatus.PENDING, isAlertOpen = false) to
                SightingOutcome.NOT_CHECKED,
            row(status = SightingStatus.DISMISSED) to SightingOutcome.NOT_YOUR_PET,
            row(status = SightingStatus.DISMISSED, isAlertOpen = false) to
                SightingOutcome.NOT_YOUR_PET,
            row(status = SightingStatus.VOTED_FALSE) to SightingOutcome.HIDDEN,
        )

    cases.forEach { (row, expected) -> assertEquals("$row", expected, row.outcome) }
  }
}
