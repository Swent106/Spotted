// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.ui.components.UiText

data class FoundFormUiState(
    val alert: Alert? = null,
    val foundLocation: Location? = null,
    val how: FoundHow = FoundHow.UNKNOWN,
    val condition: FoundCondition = FoundCondition.UNKNOWN,
    val distanceKm: Double? = null,
    val durationMillis: Long? = null,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    /**
     * True when nothing can be saved here: the alert is still open, or its found details were
     * already saved (once only). [errorMessage] says which.
     */
    val isLocked: Boolean = false,
    /** True once Send saved the details on the closed alert. */
    val sent: Boolean = false,
    val errorMessage: UiText? = null,
) {
  val canSubmit: Boolean
    get() = alert != null && !isLoading && !isSubmitting && !isLocked && !sent

  /** Skip and Back write nothing, so they only wait for a running Send. */
  val canSkip: Boolean
    get() = !isSubmitting
}
