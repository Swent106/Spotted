// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.data.alert

import android.util.Log
import com.android.spotted.data.sync.SERVER_ANSWER_TIMEOUT_MILLIS
import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.data.sync.writeAndWaitBriefly
import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertAlreadyOpenException
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.distanceKm
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Alerts in Firestore. They work offline (#624): Firestore keeps the writes on the phone and sends
 * them when it can, and the rules decide then (one open alert per pet, a closed alert stays closed,
 * the last seen time only moves forward). Publishing waits briefly for the server's answer, so a
 * refusal made online comes back to the form; closing and moving an alert don't wait. A refusal
 * that comes later goes to [rejections].
 */
class AlertRepositoryFirestore(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val now: () -> Long = System::currentTimeMillis,
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
    /** How long [publishAlert] waits for the server's answer. */
    private val serverAnswerTimeoutMillis: Long = SERVER_ANSWER_TIMEOUT_MILLIS,
) : AlertRepository {

  // The name of the collection in Firestore where all alerts will be stored
  private val collectionPath = "alerts"

  override fun getNewId(): String {
    // We get a reference to the collection and ask Firestore to generate a random Document ID
    return db.collection(collectionPath).document().id
  }

  override suspend fun publishAlert(alert: Alert): Result<Unit> {
    return try {
      // Alerts opened before the locks existed have none, so the rules can't refuse a second one:
      // find them first, and fail if the query does. Offline, it and the reads below come from the
      // phone's cache, so an alert the user already opened is still caught here.
      val alreadyOpen =
          getOpenAlertsByOwner(alert.ownerId).getOrThrow().firstOrNull {
            it.petId == alert.petId && it.id != alert.id
          }
      if (alreadyOpen != null) return Result.failure(AlertAlreadyOpenException(alreadyOpen.id))
      val lockRef = db.collection(LOCK_COLLECTION).document(alert.petId)
      val lockedAlertId = readOrNull(lockRef)?.getString(LOCK_ALERT_ID)
      if (lockedAlertId != null && lockedAlertId != alert.id) {
        val locked = readOrNull(db.collection(collectionPath).document(lockedAlertId))
        if (locked?.getString("status") == AlertStatus.OPEN.name) {
          return Result.failure(AlertAlreadyOpenException(lockedAlertId))
        }
      }
      // One batch, so it is kept offline (a transaction needs the server). The rules check at sync
      // that the lock names the new alert and that the alert it named before is not open: of two
      // alerts published offline for the same pet, the first to reach the server wins.
      // Online, the answer comes back to the form, so a refused alert never looks published;
      // offline, it returns after the time limit and the refusal, if any, is reported at sync.
      val alertRef = db.collection(collectionPath).document(alert.id)
      // On IO, so the time limit is real time whatever the caller's dispatcher
      withContext(Dispatchers.IO) {
        writeAndWaitBriefly(rejections, alertRef, WriteKind.ALERT, serverAnswerTimeoutMillis) {
          db.batch()
              .set(it, alert.toDto())
              .set(lockRef, mapOf(LOCK_ALERT_ID to alert.id, "ownerId" to alert.ownerId))
              .commit()
        }
      }
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) throw e
      Result.failure(e)
    }
  }

  override suspend fun getAlertById(id: String): Result<Alert?> {
    return try {
      val snapshot = db.collection(collectionPath).document(id).get().await()
      if (!snapshot.exists()) {
        Result.success(null)
      } else {
        val alert =
            snapshot.toObject(AlertDto::class.java)?.toDomain()
                ?: throw IllegalStateException("Alert $id contains invalid data")
        Result.success(alert)
      }
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      Result.failure(e)
    }
  }

  override suspend fun getMyAlerts(ownerId: String): Result<List<Alert>> {
    return try {
      // Sorted by Firestore before the limit, so the newest alerts are the ones kept. Needs the
      // composite index (ownerId, lostAtMillis desc, __name__) of firestore.indexes.json
      val snapshot =
          db.collection(collectionPath)
              .whereEqualTo("ownerId", ownerId)
              .orderBy("lostAtMillis", Query.Direction.DESCENDING)
              .orderBy(FieldPath.documentId())
              .limit(AlertRepository.MY_ALERTS_LIMIT.toLong())
              .get()
              .await()
      Result.success(snapshot.toAlerts())
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      Result.failure(e)
    }
  }

  override suspend fun closeAlert(alertId: String, found: FoundDetails): Result<Unit> =
      updateOpenAlert(alertId) { ref, _ ->
        // A second close is refused by the rules (a closed alert is frozen), so the first closing
        // time and found details are kept
        // Empty details leave `found` out, so the found form can add it once later (#666)
        val closing =
            mapOf("status" to AlertStatus.CLOSED.name, "closedAtMillis" to now()) +
                if (found == FoundDetails()) emptyMap() else mapOf("found" to found.toDto())
        startWrite(rejections, ref, WriteKind.ALERT) { it.update(closing) }
      }

  override suspend fun addFoundDetails(alertId: String, found: FoundDetails): Result<Unit> =
      try {
        val ref = db.collection(collectionPath).document(alertId)
        val snapshot = readOrNull(ref)
        when {
          snapshot != null && !snapshot.exists() ->
              Result.failure(NoSuchElementException("No alert with id $alertId"))
          // Alerts written before the status field existed count as open, as in the rules
          snapshot != null && snapshot.getString("status") != AlertStatus.CLOSED.name ->
              Result.failure(IllegalStateException("Alert $alertId is still open"))
          // Saved once: the rules refuse a second write, so the first details are kept
          snapshot?.get("found") != null || found == FoundDetails() -> Result.success(Unit)
          // Offline and never read (snapshot null): the rules decide when it syncs
          else ->
              startWrite(rejections, ref, WriteKind.ALERT) {
                it.update(mapOf("found" to found.toDto()))
              }
        }
      } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(e)
      }

  override suspend fun updateLastSeen(
      alertId: String,
      location: Location,
      seenAtMillis: Long,
  ): Result<Boolean> =
      try {
        val ref = db.collection(collectionPath).document(alertId)
        val snapshot = readOrNull(ref)
        if (snapshot != null && !snapshot.exists()) {
          Result.failure(NoSuchElementException("No alert with id $alertId"))
        } else {
          val lastSeenAt =
              snapshot?.getLong("lastSeenAtMillis") ?: snapshot?.getLong("lostAtMillis") ?: 0L
          val isOpen = snapshot?.getString("status") != AlertStatus.CLOSED.name
          if (isOpen && seenAtMillis > lastSeenAt) {
            // The rules refuse an older time at sync, so a newer sighting confirmed on another
            // phone is not overwritten
            startWrite(rejections, ref, WriteKind.ALERT) {
                  it.update(
                      mapOf(
                          "lastKnownLocation" to
                              mapOf(
                                  "latitude" to location.latitude,
                                  "longitude" to location.longitude,
                              ),
                          "lastSeenAtMillis" to seenAtMillis,
                      )
                  )
                }
                .map { true }
          } else {
            Result.success(false)
          }
        }
      } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(e)
      }

  override suspend fun updatePetPhotos(alertId: String, photoUrls: List<String>): Result<Unit> =
      updateOpenAlert(alertId) { ref, _ ->
        startWrite(rejections, ref, WriteKind.ALERT) {
          it.update(mapOf("petPhotoUrls" to photoUrls))
        }
      }

  /**
   * Runs [write] on the alert unless it is known to be closed (then it succeeds and writes
   * nothing). Fails with [NoSuchElementException] if the alert is known not to exist. Offline, what
   * is known comes from the cache; an alert missing from it is written anyway, and the rules decide
   * at sync.
   */
  private suspend fun updateOpenAlert(
      alertId: String,
      write: (DocumentReference, DocumentSnapshot?) -> Result<Unit>,
  ): Result<Unit> =
      try {
        val ref = db.collection(collectionPath).document(alertId)
        val snapshot = readOrNull(ref)
        when {
          snapshot != null && !snapshot.exists() ->
              Result.failure(NoSuchElementException("No alert with id $alertId"))
          snapshot?.getString("status") == AlertStatus.CLOSED.name -> Result.success(Unit)
          else -> write(ref, snapshot)
        }
      } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(e)
      }

  /**
   * The document from the server, or from the cache when offline; null if neither has it (offline
   * and never read), so the caller can leave the decision to the rules.
   */
  private suspend fun readOrNull(ref: DocumentReference): DocumentSnapshot? =
      try {
        ref.get().await()
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) null else throw e
      }

  override suspend fun getOpenAlertsByOwner(ownerId: String): Result<List<Alert>> {
    return try {
      // Two equality filters: served by Firestore's single-field indexes, no composite index
      val snapshot =
          db.collection(collectionPath)
              .whereEqualTo("ownerId", ownerId)
              .whereEqualTo("status", "OPEN")
              .limit(100)
              .get()
              .await()
      val alerts =
          snapshot
              .toAlerts()
              .sortedWith(compareByDescending<Alert> { it.lostAtMillis }.thenBy { it.id })
      Result.success(alerts)
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      Result.failure(e)
    }
  }

  override suspend fun deleteAlertsByOwner(ownerId: String): Result<Unit> {
    return try {
      // The rules only allow listing up to 100 alerts at a time
      val snapshot =
          db.collection(collectionPath).whereEqualTo("ownerId", ownerId).limit(100).get().await()
      snapshot.documents.forEach { it.reference.delete().await() }
      val locks =
          db.collection(LOCK_COLLECTION).whereEqualTo("ownerId", ownerId).limit(100).get().await()
      locks.documents.forEach { it.reference.delete().await() }
      Result.success(Unit)
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      Result.failure(e)
    }
  }

  override suspend fun getOpenAlertsNear(center: Location, radiusKm: Double): Result<List<Alert>> {
    return try {
      val snapshot =
          db.collection(collectionPath)
              .whereEqualTo("status", "OPEN")
              .limit(100)
              .get(Source.SERVER)
              .await()

      Result.success(snapshot.toAlerts().nearNewestFirst(center, radiusKm))
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      Result.failure(e)
    }
  }

  override suspend fun getCachedOpenAlertsNear(
      center: Location,
      radiusKm: Double,
      limit: Int,
  ): Result<List<Alert>> {
    return try {
      require(limit > 0) { "limit must be positive" }
      val snapshot =
          db.collection(collectionPath)
              .whereEqualTo("status", "OPEN")
              .limit(100)
              .get(Source.CACHE)
              .await()

      Result.success(snapshot.toAlerts().nearNewestFirst(center, radiusKm).take(limit))
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      Result.failure(e)
    }
  }

  override fun observeOpenAlertsNear(
      center: Location,
      radiusKm: Double,
  ): Flow<Result<List<Alert>>> = callbackFlow {
    val openAlerts = db.collection(collectionPath).whereEqualTo("status", "OPEN").limit(100)
    // Firestore calls the listener with the current alerts, then after every change.
    // It runs on a background thread, so parsing the documents never blocks the UI.
    // Lists from the local cache can miss alerts published while the app was closed,
    // so they are skipped. Metadata changes are included so that a cached list the
    // server confirms unchanged is still emitted once it comes from the server.
    val registration =
        openAlerts.addSnapshotListener(Dispatchers.Default.asExecutor(), MetadataChanges.INCLUDE) {
            snapshot,
            error ->
          if (error != null) {
            trySend(Result.failure(error))
            close()
          } else if (snapshot != null && !snapshot.metadata.isFromCache) {
            trySend(Result.success(snapshot.toAlerts().nearNewestFirst(center, radiusKm)))
          }
        }
    // Runs when the collector is cancelled, so the listener does not leak
    awaitClose { registration.remove() }
  }
      // Each emission is the full list, so a slow collector only needs the latest one
      .conflate()

  /** The alerts within the inclusive [radiusKm] of [center], newest first, ties by id. */
  private fun List<Alert>.nearNewestFirst(center: Location, radiusKm: Double): List<Alert> {
    val nearby = filter { center.distanceKm(it.lastKnownLocation) <= radiusKm }
    return nearby.sortedWith(compareByDescending<Alert> { it.lostAtMillis }.thenBy { it.id })
  }

  /** The alerts of this snapshot, in order. Documents that aren't valid alerts are logged. */
  private fun QuerySnapshot.toAlerts(): List<Alert> = documents.mapNotNull { document ->
    val alert = document.toObject(AlertDto::class.java)?.toDomain()
    if (alert == null) Log.w(TAG, "Ignoring invalid alert ${document.id}")
    alert
  }

  private companion object {
    const val TAG = "AlertRepositoryFirestore"
    /** openPetAlerts/{petId}: alertId of the pet's latest alert, and its ownerId. */
    const val LOCK_COLLECTION = "openPetAlerts"
    const val LOCK_ALERT_ID = "alertId"
  }
}
