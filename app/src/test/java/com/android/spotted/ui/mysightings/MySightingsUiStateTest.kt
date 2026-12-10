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
      seenAfterFound: Boolean = false,
  ) =
      MySightingRow(
          "s",
          petName,
          0L,
          "Carouge",
          status,
          alertId,
          isAlertOpen,
          seenAfterFound = seenAfterFound,
      )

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

  @Test
  fun outcome_ofASightingSeenAfterThePetWasFound_saysSo_unlessTheOwnerDecided() {
    val closed = { status: SightingStatus ->
      row(status = status, isAlertOpen = false, seenAfterFound = true).outcome
    }

    assertEquals(SightingOutcome.AFTER_FOUND, closed(SightingStatus.PENDING))
    // The owner's decision, or the votes, still come first
    assertEquals(SightingOutcome.HOME, closed(SightingStatus.CONFIRMED))
    assertEquals(SightingOutcome.NOT_YOUR_PET, closed(SightingStatus.DISMISSED))
    assertEquals(SightingOutcome.HIDDEN, closed(SightingStatus.VOTED_FALSE))
  }

  @Test
  fun outcome_ofAnOpenAlert_isNeverAfterFound() {
    // The flag comes from a closing time: should an alert be open again, it is still waiting
    val row = row(isAlertOpen = true, seenAfterFound = true)

    assertEquals(SightingOutcome.WAITING, row.outcome)
  }

  @Test
  fun outcome_ofAStrayOrUnavailableSighting_isNeverAfterFound() {
    assertEquals(
        SightingOutcome.STRAY,
        row(alertId = null, petName = null, isAlertOpen = false, seenAfterFound = true).outcome,
    )
    assertEquals(
        SightingOutcome.UNAVAILABLE,
        row(petName = null, isAlertOpen = false, seenAfterFound = true).outcome,
    )
  }
}
