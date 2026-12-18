// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.sitting.AlreadyOfferedException
import com.android.spotted.model.sitting.SitOffer
import com.android.spotted.model.sitting.SitRepository
import com.android.spotted.model.sitting.SitRequest
import com.android.spotted.model.sitting.SitStatus

/**
 * In-memory [SitRepository] for ViewModel tests. Like the Firestore rules, it refuses an offer on
 * your own request or on one that isn't open, a second offer by the same sitter
 * ([AlreadyOfferedException]), and accepting someone who didn't offer. Unlike them, it doesn't
 * check who is signed in nor the sitter's trust level: the ViewModels own those rules.
 * - [failure]: set it to make every call fail with it.
 */
class FakeSitRepository : SitRepository {
  private val requests = linkedMapOf<String, SitRequest>()
  private val offers = linkedMapOf<Pair<String, String>, SitOffer>()
  private var nextId = 0

  var failure: Throwable? = null

  override fun getNewId(): String = "sit-request-${nextId++}"

  override suspend fun createRequest(request: SitRequest): Result<Unit> = call {
    require(request.status == SitStatus.OPEN) { "A new request must be open" }
    require(request.toMillis > request.fromMillis) { "The sitting must end after it starts" }
    requests[request.id] = request
  }

  override suspend fun getRequest(requestId: String): Result<SitRequest?> = call {
    requests[requestId]
  }

  override suspend fun getOpenRequests(): Result<List<SitRequest>> = call {
    requests.values.filter { it.status == SitStatus.OPEN }.newestFirst()
  }

  override suspend fun getRequestsByOwner(ownerId: String): Result<List<SitRequest>> = call {
    requests.values.filter { it.ownerId == ownerId }.newestFirst()
  }

  override suspend fun offer(offer: SitOffer): Result<Unit> = call {
    val request = requireNotNull(requests[offer.requestId]) { "No request ${offer.requestId}" }
    require(request.ownerId != offer.sitterId) { "No offer on your own request" }
    require(request.status == SitStatus.OPEN) { "The request is no longer open" }
    if (offer.requestId to offer.sitterId in offers) {
      throw AlreadyOfferedException(offer.requestId, offer.sitterId)
    }
    offers[offer.requestId to offer.sitterId] = offer
  }

  override suspend fun hasOffered(requestId: String, sitterId: String): Result<Boolean> = call {
    requestId to sitterId in offers
  }

  override suspend fun getOffers(requestId: String): Result<List<SitOffer>> = call {
    offers.values.filter { it.requestId == requestId }.sortedBy { it.createdAtMillis }
  }

  override suspend fun accept(requestId: String, sitterId: String): Result<Unit> = call {
    val request = requireNotNull(requests[requestId]) { "No request $requestId" }
    require(request.status == SitStatus.OPEN) { "Only an open request can be accepted" }
    require(requestId to sitterId in offers) { "$sitterId didn't offer to help" }
    requests[requestId] = request.copy(status = SitStatus.ACCEPTED, sitterId = sitterId)
  }

  override suspend fun cancel(requestId: String): Result<Unit> = call {
    val request = requireNotNull(requests[requestId]) { "No request $requestId" }
    require(request.status != SitStatus.CANCELLED) { "The request is already cancelled" }
    requests[requestId] = request.copy(status = SitStatus.CANCELLED)
  }

  private fun Collection<SitRequest>.newestFirst(): List<SitRequest> =
      sortedWith(compareByDescending<SitRequest> { it.createdAtMillis }.thenBy { it.id })

  /** Fails with [failure] when set, else runs [block], turning what it throws into a failure. */
  private inline fun <T> call(block: () -> T): Result<T> {
    failure?.let {
      return Result.failure(it)
    }
    return runCatching(block)
  }
}
