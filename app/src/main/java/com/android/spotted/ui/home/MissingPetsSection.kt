// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import android.content.res.Resources
import com.android.spotted.R

/**
 * Status line of a missing pet's card in "Your pets": "Lost 2 h ago", or only "Missing" when the
 * time is unknown ([nowMillis] is 0 until Home has loaded).
 */
internal fun missingDetail(lostAtMillis: Long, nowMillis: Long, resources: Resources): String =
    if (nowMillis <= 0L) resources.getString(R.string.home_pet_missing)
    else resources.getString(R.string.home_lost_since, timeAgo(lostAtMillis, nowMillis, resources))
