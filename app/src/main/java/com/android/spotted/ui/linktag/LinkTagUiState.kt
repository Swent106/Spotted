// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.linktag

import androidx.annotation.StringRes
import com.android.spotted.R

/**
 * Where the owner is in linking an NFC tag to their pet. The normal flow is Idle → WaitingForTag →
 * Writing → Success; any failure ends in Error, from which the owner can retry.
 */
enum class LinkTagStep {
  /** Not started: the owner chooses which contacts finders can see. */
  Idle,
  /** Waiting for the owner to tap a tag on the phone. */
  WaitingForTag,
  /** The tag was tapped: its link and the chosen contacts are being saved. */
  Writing,
  /** The tag is linked to the pet with the chosen contacts. */
  Success,
  /** Nothing was linked; [LinkTagUiState.errorMessage] says why and the owner can retry. */
  Error,
}

/**
 * State of the link tag screen. Finders can only be shown the owner's phone and email: the address
 * is never one of the choices.
 */
data class LinkTagUiState(
    val step: LinkTagStep = LinkTagStep.Idle,
    /** The pet's name, or blank until the pet is loaded. */
    val petName: String = "",
    /** Finders who scan the tag see the owner's phone number. On by default, like `linkTag`. */
    val showPhone: Boolean = true,
    /** Finders who scan the tag see the owner's email. On by default, like `linkTag`. */
    val showEmail: Boolean = true,
    /**
     * The phone number in the owner's profile: `null` until the profile is loaded, blank when the
     * owner has none (it is optional, added in Edit profile).
     */
    val ownerPhone: String? = null,
    /**
     * The owner's profile couldn't be read, so [ownerPhone] is unknown: the phone row says so and
     * offers to read it again.
     */
    val phoneLoadFailed: Boolean = false,
    /** Why linking failed, shown while [step] is [LinkTagStep.Error]; `null` otherwise. */
    @StringRes val errorMessage: Int? = null,
    /**
     * The phone has no connection: the server checks that the tag is free, so linking can't start
     * ([canStart]) and [offlineReason] says why.
     */
    val isOffline: Boolean = false,
) {
  /** True when the owner has a phone number, so the phone switch can be turned on. */
  val hasPhone: Boolean
    get() = !ownerPhone.isNullOrBlank()

  /** Whether finders will see the phone: never without a number, whatever [showPhone] says. */
  val isPhoneShown: Boolean
    get() = showPhone && hasPhone

  /**
   * True when linking can start or be retried: online, the pet is loaded and one contact is shown.
   */
  val canStart: Boolean
    get() =
        (step == LinkTagStep.Idle || step == LinkTagStep.Error) &&
            !isOffline &&
            petName.isNotBlank() &&
            (isPhoneShown || showEmail)

  /** Why linking can't start; null online, or once a tag is being linked or is linked. */
  @get:StringRes
  val offlineReason: Int?
    get() =
        if (isOffline && (step == LinkTagStep.Idle || step == LinkTagStep.Error))
            R.string.link_tag_offline
        else null
}
