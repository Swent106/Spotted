// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.data.sighting

import com.android.spotted.data.sync.SERVER_ANSWER_TIMEOUT_MILLIS
import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.data.sync.writeAndWaitBriefly
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

class SightingRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
    /** How long [reportSighting] waits for the server's answer. */
    private val serverAnswerTimeoutMillis: Long = SERVER_ANSWER_TIMEOUT_MILLIS,
) : SightingRepository {
  private val sightings = firestore.collection(SIGHTINGS_COLLECTION)

  override fun getNewId(): String {
    return sightings.document().id
  }

  /**
   * Sent only online (offline, sightings wait in the pending queue), so this waits for the server's
   * answer, at most [serverAnswerTimeoutMillis]: a refusal is returned as a failure, which the form
   * shows and the queue counts as dropped. If the network drops before the answer, it returns
   * success: Firestore sends the sighting later, and a refusal then goes to [rejections].
   */
  override suspend fun reportSighting(sighting: Sighting): Result<Unit> =
      // On IO, so the time limit is real time whatever the caller's dispatcher
      withContext(Dispatchers.IO) {
        writeAndWaitBriefly(
            rejections,
            sightings.document(sighting.id),
            WriteKind.SIGHTING,
            serverAnswerTimeoutMillis,
        ) {
          it.set(SightingDocument.from(sighting))
        }
      }

  override suspend fun getSightingsForAlert(alertId: String): Result<List<Sighting>> =
      firestoreResult {
        withContext(Dispatchers.IO) {
          Tasks.await(alertSightingsQuery(alertId).get()).toSightings()
        }
      }

  override fun observeSightingsForAlert(alertId: String): Flow<Result<List<Sighting>>> =
      observe(alertSightingsQuery(alertId))

  override fun observeSightingsByReporter(reporterId: String): Flow<Result<List<Sighting>>> =
      observe(newestFirst(sightings.whereEqualTo(REPORTER_ID_FIELD, reporterId)))

  /** Emits the sightings of [query] right away, then after every change. */
  private fun observe(query: Query): Flow<Result<List<Sighting>>> = callbackFlow {
    // The listener runs on a background thread, so parsing the documents never blocks the UI.
    // trySend only fails once the flow is closed (the buffer is conflated, so it is never full):
    // nobody collects any more, so dropping the emission is what we want.
    val registration =
        query.addSnapshotListener(Dispatchers.Default.asExecutor()) { snapshots, error ->
          if (error != null) {
            trySend(Result.failure(error))
            close()
          } else if (snapshots != null) {
            trySend(Result.success(snapshots.toSightings()))
          }
        }
    // Runs when the collector is cancelled, so the listener does not leak
    awaitClose { registration.remove() }
  }
      // Each emission is the full list, so a slow collector only needs the latest one
      .conflate()

  override suspend fun setSightingStatus(sightingId: String, status: SightingStatus): Result<Unit> {
    // Confirming also counts for the reporter's trust: the rules refuse it without the trust write
    if (status == SightingStatus.CONFIRMED) {
      return Result.failure(IllegalArgumentException(CONFIRM_HERE_REFUSED))
    }
    // Only the votes may hide a sighting as false, not one person (#463)
    if (status == SightingStatus.VOTED_FALSE) {
      return Result.failure(IllegalArgumentException(VOTED_FALSE_HERE_REFUSED))
    }
    // Only the status is sent: the rules let the alert owner change nothing else. Returns once the
    // phone has it (see [startWrite]); a refusal goes to [rejections]
    return startWrite(rejections, sightings.document(sightingId), WriteKind.SIGHTING) {
      it.update(STATUS_FIELD, status.name)
    }
  }

  private fun alertSightingsQuery(alertId: String): Query =
      newestFirst(sightings.whereEqualTo(ALERT_ID_FIELD, alertId))

  /**
   * The [SightingRepository.MAX_RESULTS] most recently seen sightings of [query] (Firestore sorts
   * before the limit), ties broken by id. The rules only allow listing with a limit of at most
   * that, and each filter needs its composite index in firebase/firestore.indexes.json
   */
  private fun newestFirst(query: Query): Query =
      query
          .orderBy(SEEN_AT_MILLIS_FIELD, Query.Direction.DESCENDING)
          .orderBy(FieldPath.documentId())
          .limit(SightingRepository.MAX_RESULTS.toLong())

  /** Invalid documents are skipped instead of being shown with default values. */
  private fun QuerySnapshot.toSightings(): List<Sighting> =
      documents
          .mapNotNull { snapshot ->
            runCatching { snapshot.toObject(SightingDocument::class.java) }
                .getOrNull()
                ?.toSighting(snapshot.id)
          }
          .sortedWith(compareByDescending<Sighting> { it.seenAtMillis }.thenBy { it.id })

  private suspend fun <T> firestoreResult(action: suspend () -> T): Result<T> =
      try {
        Result.success(action())
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  private class LocationDocument {
    var latitude: Double = 0.0
    var longitude: Double = 0.0
  }

  private class SightingDocument {
    var id: String = ""
    var reporterId: String = ""
    var location: LocationDocument? = null
    var seenAtMillis: Long = 0L
    var species: String = ""
    var photoUrl: String? = null
    var alertId: String? = null
    var status: String? = null
    var headingDegrees: Int? = null
    var activities: List<String>? = null
    var conditions: List<String>? = null
    var reactions: List<String>? = null
    var placeType: String? = null
    var collar: String? = null

    /**
     * Returns null when required data or an enum value is invalid. Sightings saved before status or
     * heading were introduced have neither: they count as pending and have no known direction.
     *
     * The animal details are optional, so they never make a sighting invalid. Missing ones count as
     * not reported (empty set or UNKNOWN), and unknown values are dropped (e.g. a value added by a
     * newer version of the app): losing a detail is better than hiding the sighting from the owner.
     */
    fun toSighting(documentId: String): Sighting? {
      val savedLocation = location ?: return null
      val savedSpecies = Species.entries.firstOrNull { it.name == species } ?: return null
      val savedStatus =
          status?.let { name ->
            SightingStatus.entries.firstOrNull { it.name == name } ?: return null
          } ?: SightingStatus.PENDING
      if (reporterId.isBlank()) return null
      return Sighting(
          id = documentId,
          reporterId = reporterId,
          location = Location(savedLocation.latitude, savedLocation.longitude),
          seenAtMillis = seenAtMillis,
          species = savedSpecies,
          photoUrl = photoUrl,
          alertId = alertId,
          status = savedStatus,
          headingDegrees = headingDegrees,
          activities = activities.toEnumSet(AnimalActivity.entries),
          conditions = conditions.toEnumSet(AnimalCondition.entries),
          reactions = reactions.toEnumSet(AnimalReaction.entries),
          placeType = placeType.toEnumOr(PlaceType.entries, PlaceType.UNKNOWN),
          collar = collar.toEnumOr(CollarStatus.entries, CollarStatus.UNKNOWN),
      )
    }

    companion object {
      fun from(sighting: Sighting): SightingDocument =
          SightingDocument().apply {
            id = sighting.id
            reporterId = sighting.reporterId
            location =
                LocationDocument().apply {
                  latitude = sighting.location.latitude
                  longitude = sighting.location.longitude
                }
            seenAtMillis = sighting.seenAtMillis
            species = sighting.species.name
            photoUrl = sighting.photoUrl
            alertId = sighting.alertId
            status = sighting.status.name
            headingDegrees = sighting.headingDegrees
            // Sorted by declaration order, so the stored array does not depend on the set's order
            activities = sighting.activities.sorted().map { it.name }
            conditions = sighting.conditions.sorted().map { it.name }
            reactions = sighting.reactions.sorted().map { it.name }
            placeType = sighting.placeType.name
            collar = sighting.collar.name
          }

      /** The values named in this list; unknown names are dropped. */
      private fun <E : Enum<E>> List<String>?.toEnumSet(entries: List<E>): Set<E> =
          orEmpty().mapNotNullTo(mutableSetOf()) { name -> entries.firstOrNull { it.name == name } }

      /** The value with this name, or [default] if the name is missing or unknown. */
      private fun <E : Enum<E>> String?.toEnumOr(entries: List<E>, default: E): E =
          entries.firstOrNull { it.name == this } ?: default
    }
  }

  private companion object {
    const val SIGHTINGS_COLLECTION = "sightings"
    const val STATUS_FIELD = "status"
    const val SEEN_AT_MILLIS_FIELD = "seenAtMillis"
    const val ALERT_ID_FIELD = "alertId"
    const val REPORTER_ID_FIELD = "reporterId"
    const val CONFIRM_HERE_REFUSED =
        "Confirm a sighting with TrustRepository.confirmSighting, which also updates its " +
            "reporter's trust score"
    const val VOTED_FALSE_HERE_REFUSED =
        "A sighting is marked false only by the votes of other users, not by setting its status"
  }
}
