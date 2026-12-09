// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundHow

data class FoundFormUiState(
    val alert: Alert? = null,
    val foundLocation: Location? = null,
    val how: FoundHow = FoundHow.UNKNOWN,
    val condition: FoundCondition = FoundCondition.UNKNOWN,
    val distanceKm: Double? = null,
    val durationMillis: Long? = null,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val isClosed: Boolean = false,
    /** True once this screen closed the alert (Send or Skip), not when it was already closed. */
    val sent: Boolean = false,
    val errorMessage: String? = null,
) {
  val canSubmit: Boolean
    get() = alert != null && !isLoading && !isSubmitting && !isClosed

  val canSkip: Boolean
    get() = alert != null && !isLoading && !isSubmitting && !isClosed
}
