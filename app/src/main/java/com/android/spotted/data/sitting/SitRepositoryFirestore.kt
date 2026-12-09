// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sitting

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.sitting.AlreadyOfferedException
import com.android.spotted.model.sitting.SitOffer
import com.android.spotted.model.sitting.SitRepository
import com.android.spotted.model.sitting.SitRequest
import com.android.spotted.model.sitting.SitStatus
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * [SitRepository] on Firestore: requests in `sitRequests/{id}`, and each offer in
 * `sitRequests/{requestId}/offers/{sitterId}`, so a sitter offers at most once per request. Lists
 * are sorted here rather than in the queries, which would need composite indexes.
 */
class SitRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : SitRepository {

  private val requests
    get() = firestore.collection(REQUESTS)

  private fun offersOf(requestId: String) = requests.document(requestId).collection(OFFERS)

  override fun getNewId(): String = requests.document().id

  override suspend fun createRequest(request: SitRequest): Result<Unit> = firestoreResult {
    requests.document(request.id).set(request.toMap()).await()
    Unit
  }

  override suspend fun getRequest(requestId: String): Result<SitRequest?> = firestoreResult {
    val snapshot = requests.document(requestId).get().await()
    if (snapshot.exists()) snapshot.toSitRequest() else null
  }

  override suspend fun getOpenRequests(): Result<List<SitRequest>> = firestoreResult {
    requests
        .whereEqualTo(STATUS, SitStatus.OPEN.name)
        .limit(SitRepository.MAX_REQUESTS.toLong())
        .get()
        .await()
        .documents
        .mapNotNull { it.toSitRequest() }
        .newestFirst()
  }

  override suspend fun getRequestsByOwner(ownerId: String): Result<List<SitRequest>> =
      firestoreResult {
        requests
            .whereEqualTo(OWNER_ID, ownerId)
            .limit(SitRepository.MAX_REQUESTS.toLong())
            .get()
            .await()
            .documents
            .mapNotNull { it.toSitRequest() }
            .newestFirst()
      }

  override suspend fun offer(offer: SitOffer): Result<Unit> = firestoreResult {
    val ref = offersOf(offer.requestId).document(offer.sitterId)
    // Read and write in one transaction, so a second offer gets AlreadyOfferedException instead
    // of a rules refusal (an offer is never updated)
    firestore
        .runTransaction { transaction ->
          if (transaction.get(ref).exists()) {
            throw AlreadyOfferedException(offer.requestId, offer.sitterId)
          }
          transaction.set(ref, offer.toMap())
        }
        .await()
    Unit
  }

  override suspend fun hasOffered(requestId: String, sitterId: String): Result<Boolean> =
      firestoreResult {
        offersOf(requestId).document(sitterId).get().await().exists()
      }

  override suspend fun getOffers(requestId: String): Result<List<SitOffer>> = firestoreResult {
    offersOf(requestId)
        .get()
        .await()
        .documents
        .mapNotNull { it.toSitOffer() }
        .sortedWith(compareBy<SitOffer> { it.createdAtMillis }.thenBy { it.sitterId })
  }

  override suspend fun accept(requestId: String, sitterId: String): Result<Unit> = firestoreResult {
    requests
        .document(requestId)
        .update(mapOf(STATUS to SitStatus.ACCEPTED.name, SITTER_ID to sitterId))
        .await()
    Unit
  }

  override suspend fun cancel(requestId: String): Result<Unit> = firestoreResult {
    requests.document(requestId).update(STATUS, SitStatus.CANCELLED.name).await()
    Unit
  }

  private fun List<SitRequest>.newestFirst(): List<SitRequest> =
      sortedWith(compareByDescending<SitRequest> { it.createdAtMillis }.thenBy { it.id })

  /** Runs [block] on the IO dispatcher and returns its outcome as a [Result]; never throws. */
  private suspend fun <T> firestoreResult(block: suspend () -> T): Result<T> =
      try {
        Result.success(withContext(Dispatchers.IO) { block() })
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        // Firestore may wrap what the transaction throws: give back the refusal as it is
        val alreadyOffered =
            generateSequence<Throwable>(exception) { it.cause }
                .filterIsInstance<AlreadyOfferedException>()
                .firstOrNull()
        Result.failure(alreadyOffered ?: exception)
      }

  private fun SitRequest.toMap(): Map<String, Any> = buildMap {
    put(OWNER_ID, ownerId)
    put(PET_ID, petId)
    put(PET_NAME, petName)
    put(PET_SPECIES, petSpecies.name)
    put(FROM_MILLIS, fromMillis)
    put(TO_MILLIS, toMillis)
    put(AREA, area)
    put(LOCATION, mapOf(LATITUDE to location.latitude, LONGITUDE to location.longitude))
    put(NOTE, note)
    put(STATUS, status.name)
    // Only stored once the owner chose a sitter
    sitterId?.let { put(SITTER_ID, it) }
    put(CREATED_AT_MILLIS, createdAtMillis)
  }

  private fun SitOffer.toMap(): Map<String, Any> =
      mapOf(
          REQUEST_ID to requestId,
          SITTER_ID to sitterId,
          SITTER_NAME to sitterName,
          MESSAGE to message,
          CONTACT to contact,
          CREATED_AT_MILLIS to createdAtMillis,
      )

  /**
   * The request in this document, or null if a field is missing or has the wrong type (it is then
   * left out). getString, getLong and getDouble throw on a wrong type, which would otherwise crash
   * the app.
   */
  private fun DocumentSnapshot.toSitRequest(): SitRequest? =
      try {
        SitRequest(
            id = id,
            ownerId = getString(OWNER_ID) ?: return null,
            petId = getString(PET_ID) ?: return null,
            petName = getString(PET_NAME) ?: return null,
            petSpecies = enumOrNull<Species>(getString(PET_SPECIES)) ?: return null,
            fromMillis = getLong(FROM_MILLIS) ?: return null,
            toMillis = getLong(TO_MILLIS) ?: return null,
            area = getString(AREA) ?: return null,
            location =
                Location(
                    getDouble("$LOCATION.$LATITUDE") ?: return null,
                    getDouble("$LOCATION.$LONGITUDE") ?: return null,
                ),
            note = getString(NOTE).orEmpty(),
            status = enumOrNull<SitStatus>(getString(STATUS)) ?: return null,
            sitterId = getString(SITTER_ID),
            createdAtMillis = getLong(CREATED_AT_MILLIS) ?: return null,
        )
      } catch (exception: RuntimeException) {
        null
      }

  /** The offer in this document, or null if a field is missing or has the wrong type. */
  private fun DocumentSnapshot.toSitOffer(): SitOffer? =
      try {
        SitOffer(
            requestId = getString(REQUEST_ID) ?: return null,
            sitterId = getString(SITTER_ID) ?: return null,
            sitterName = getString(SITTER_NAME) ?: return null,
            message = getString(MESSAGE).orEmpty(),
            contact = getString(CONTACT) ?: return null,
            createdAtMillis = getLong(CREATED_AT_MILLIS) ?: return null,
        )
      } catch (exception: RuntimeException) {
        null
      }

  private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
      enumValues<T>().firstOrNull { it.name == name }

  private companion object {
    const val REQUESTS = "sitRequests"
    const val OFFERS = "offers"
    const val OWNER_ID = "ownerId"
    const val PET_ID = "petId"
    const val PET_NAME = "petName"
    const val PET_SPECIES = "petSpecies"
    const val FROM_MILLIS = "fromMillis"
    const val TO_MILLIS = "toMillis"
    const val AREA = "area"
    const val LOCATION = "location"
    const val LATITUDE = "latitude"
    const val LONGITUDE = "longitude"
    const val NOTE = "note"
    const val STATUS = "status"
    const val SITTER_ID = "sitterId"
    const val CREATED_AT_MILLIS = "createdAtMillis"
    const val REQUEST_ID = "requestId"
    const val SITTER_NAME = "sitterName"
    const val MESSAGE = "message"
    const val CONTACT = "contact"
  }
}
