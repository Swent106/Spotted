// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.sitting

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species

/** Where a sitting request stands. */
enum class SitStatus {
  /** Waiting for a sitter: trusted users can offer to help. */
  OPEN,

  /** The owner chose a sitter among the offers ([SitRequest.sitterId]). */
  ACCEPTED,

  /** The owner withdrew the request. */
  CANCELLED,
}

/**
 * An owner asking trusted users to look after their pet while they are away.
 *
 * @property id The request's id, from [SitRepository.getNewId].
 * @property ownerId The owner asking for a sitter.
 * @property petId The owner's pet to look after.
 * @property petName The pet's name, copied so sitters see it without reading the pet.
 * @property petSpecies The pet's species, copied for the same reason.
 * @property fromMillis First day of the sitting, in epoch milliseconds.
 * @property toMillis Last day of the sitting, in epoch milliseconds; after [fromMillis].
 * @property area Where the pet is, as the owner's home area, e.g. "Ouchy, Lausanne".
 * @property location The position of [area], so sitters can see how far it is.
 * @property note Anything the sitter should know, at most [MAX_NOTE_LENGTH] characters.
 * @property status Where the request stands.
 * @property sitterId The chosen sitter once [status] is [SitStatus.ACCEPTED]; null before.
 * @property createdAtMillis When the owner published the request, in epoch milliseconds.
 */
data class SitRequest(
    val id: String,
    val ownerId: String,
    val petId: String,
    val petName: String,
    val petSpecies: Species,
    val fromMillis: Long,
    val toMillis: Long,
    val area: String,
    val location: Location,
    val note: String = "",
    val status: SitStatus = SitStatus.OPEN,
    val sitterId: String? = null,
    val createdAtMillis: Long,
) {
  companion object {
    /** Longest [note]; firestore.rules checks the same limit. */
    const val MAX_NOTE_LENGTH = 500

    /** Longest [area]; firestore.rules checks the same limit. */
    const val MAX_AREA_LENGTH = 200
  }
}

/**
 * A trusted user offering to look after the pet of a [SitRequest]. A user offers at most once per
 * request. Only the request's owner and the sitter can read it, since it holds [contact].
 *
 * @property requestId The request the offer answers.
 * @property sitterId The user offering to help.
 * @property sitterName The sitter's name, as the owner will see it.
 * @property message A few words to the owner, at most [MAX_MESSAGE_LENGTH] characters.
 * @property contact How the owner can reach the sitter (e.g. an email), at most
 *   [MAX_CONTACT_LENGTH] characters.
 * @property createdAtMillis When the sitter offered, in epoch milliseconds.
 */
data class SitOffer(
    val requestId: String,
    val sitterId: String,
    val sitterName: String,
    val message: String,
    val contact: String,
    val createdAtMillis: Long,
) {
  companion object {
    /** Longest [message]; firestore.rules checks the same limit. */
    const val MAX_MESSAGE_LENGTH = 500

    /** Longest [contact]; firestore.rules checks the same limit. */
    const val MAX_CONTACT_LENGTH = 200
  }
}

/** [sitterId] already offered to help on the request [requestId], so nothing new was stored. */
class AlreadyOfferedException(val requestId: String, val sitterId: String) :
    IllegalStateException("$sitterId already offered to help on request $requestId")
