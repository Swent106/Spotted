// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.sitting

/**
 * Sitting requests (owners asking for someone to look after their pet) and the offers trusted users
 * make on them. Every call returns a [Result] and never throws.
 *
 * Who may do what is checked by firestore.rules: only the owner creates, accepts or cancels a
 * request, and only a trusted user (TrustLevel.TRUSTED) offers, never on their own request.
 */
interface SitRepository {

  /** A new id for a [SitRequest]. */
  fun getNewId(): String

  /** Publishes [request], which must be [SitStatus.OPEN] and owned by the signed-in user. */
  suspend fun createRequest(request: SitRequest): Result<Unit>

  /** The request [requestId], or null when there is none. */
  suspend fun getRequest(requestId: String): Result<SitRequest?>

  /** Up to [MAX_REQUESTS] open requests, newest first. */
  suspend fun getOpenRequests(): Result<List<SitRequest>>

  /** Up to [MAX_REQUESTS] requests of [ownerId], whatever their status, newest first. */
  suspend fun getRequestsByOwner(ownerId: String): Result<List<SitRequest>>

  /**
   * Offers to help on [SitOffer.requestId] as [SitOffer.sitterId]. Fails with
   * [AlreadyOfferedException] when that sitter already offered on it.
   */
  suspend fun offer(offer: SitOffer): Result<Unit>

  /** Whether [sitterId] already offered to help on [requestId]. */
  suspend fun hasOffered(requestId: String, sitterId: String): Result<Boolean>

  /** The offers on [requestId], oldest first. Only its owner can read them. */
  suspend fun getOffers(requestId: String): Result<List<SitOffer>>

  /** The owner picks [sitterId], who offered on the open request [requestId]. */
  suspend fun accept(requestId: String, sitterId: String): Result<Unit>

  /** The owner withdraws [requestId]. */
  suspend fun cancel(requestId: String): Result<Unit>

  companion object {
    /** Most requests one query returns; firestore.rules refuses larger queries. */
    const val MAX_REQUESTS = 100
  }
}
