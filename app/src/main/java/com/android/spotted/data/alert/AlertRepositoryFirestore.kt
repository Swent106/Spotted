// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.data.alert

import android.util.Log
import com.android.spotted.model.Location
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertAlreadyOpenException
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.distanceKm
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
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

class AlertRepositoryFirestore(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val now: () -> Long = System::currentTimeMillis,
) : AlertRepository {

  // The name of the collection in Firestore where all alerts will be stored
  private val collectionPath = "alerts"

  override fun getNewId(): String {
    // We get a reference to the collection and ask Firestore to generate a random Document ID
    return db.collection(collectionPath).document().id
  }

  override suspend fun publishAlert(alert: Alert): Result<Unit> {
    return try {
      // Alerts opened before the locks existed have none: find them with a query first. The
      // transaction below is what stops two publishes made at the same time.
      val alreadyOpen =
          getOpenAlertsByOwner(alert.ownerId).getOrThrow().firstOrNull {
            it.petId == alert.petId && it.id != alert.id
          }
      if (alreadyOpen != null) return Result.failure(AlertAlreadyOpenException(alreadyOpen.id))
      val alertRef = db.collection(collectionPath).document(alert.id)
      // A transaction cannot run a query, so each pet has one lock document (its id is the pet id)
      // naming its latest alert. Reading and writing it in the same transaction means two
      // concurrent publishes conflict on it: Firestore retries the second one, which then sees the
      // first alert open and refuses.
      val lockRef = db.collection(LOCK_COLLECTION).document(alert.petId)
      db.runTransaction { transaction ->
            val lockedAlertId = transaction.get(lockRef).getString(LOCK_ALERT_ID)
            if (lockedAlertId != null && lockedAlertId != alert.id) {
              val locked = transaction.get(db.collection(collectionPath).document(lockedAlertId))
              // Closed or deleted alerts free the pet, so closeAlert needs no change
              if (locked.exists() && locked.getString("status") == AlertStatus.OPEN.name) {
                throw AlertAlreadyOpenException(lockedAlertId)
              }
            }
            transaction.set(alertRef, alert.toDto())
            transaction.set(lockRef, mapOf(LOCK_ALERT_ID to alert.id, "ownerId" to alert.ownerId))
          }
          .await()
      Result.success(Unit)
    } catch (e: Exception) {
      // Check if it's a coroutine cancellation
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      // Firestore may wrap what the transaction throws: give back the refusal as it is
      val alreadyOpen =
          generateSequence<Throwable>(e) { it.cause }
              .firstOrNull { it is AlertAlreadyOpenException }
      Result.failure(alreadyOpen ?: e)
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

  override suspend fun closeAlert(alertId: String, found: FoundDetails): Result<Unit> {
    return try {
      val ref = db.collection(collectionPath).document(alertId)
      // Read and write in one transaction so two concurrent closes keep the first closing time
      // and the first found details
      // Transactions allow you to run a series of operations that do not change any data until the
      // transaction is committed.
      db.runTransaction { transaction ->
            val snapshot = transaction.get(ref)
            if (!snapshot.exists()) throw NoSuchElementException("No alert with id $alertId")
            // Closing is one-way: an already closed alert is left untouched
            if (snapshot.getString("status") != AlertStatus.CLOSED.name) {
              transaction.update(
                  ref,
                  mapOf(
                      "status" to AlertStatus.CLOSED.name,
                      "closedAtMillis" to now(),
                      "found" to found.toDto(),
                  ),
              )
            }
          }
          .await()
      Result.success(Unit)
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      // Firestore may wrap what the transaction throws: give back the missing alert as it is
      val missing =
          generateSequence<Throwable>(e) { it.cause }.firstOrNull { it is NoSuchElementException }
      Result.failure(missing ?: e)
    }
  }

  override suspend fun updateLastSeen(
      alertId: String,
      location: Location,
      seenAtMillis: Long,
  ): Result<Boolean> {
    return try {
      val ref = db.collection(collectionPath).document(alertId)
      // Read and write in one transaction, so an older sighting confirmed at the same time can't
      // overwrite a newer one
      val moved =
          db.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                if (!snapshot.exists()) throw NoSuchElementException("No alert with id $alertId")
                val lastSeenAt =
                    snapshot.getLong("lastSeenAtMillis") ?: snapshot.getLong("lostAtMillis") ?: 0L
                val isOpen = snapshot.getString("status") != AlertStatus.CLOSED.name
                if (isOpen && seenAtMillis > lastSeenAt) {
                  transaction.update(
                      ref,
                      mapOf(
                          "lastKnownLocation" to
                              mapOf(
                                  "latitude" to location.latitude,
                                  "longitude" to location.longitude,
                              ),
                          "lastSeenAtMillis" to seenAtMillis,
                      ),
                  )
                  true
                } else {
                  false
                }
              }
              .await()
      Result.success(moved)
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      // Firestore may wrap what the transaction throws: give back the missing alert as it is
      val missing =
          generateSequence<Throwable>(e) { it.cause }.firstOrNull { it is NoSuchElementException }
      Result.failure(missing ?: e)
    }
  }

  override suspend fun updatePetPhotos(alertId: String, photoUrls: List<String>): Result<Unit> {
    return try {
      val ref = db.collection(collectionPath).document(alertId)
      // Read and write in one transaction, so an alert closed at the same time is left as it is
      db.runTransaction { transaction ->
            val snapshot = transaction.get(ref)
            if (!snapshot.exists()) throw NoSuchElementException("No alert with id $alertId")
            if (snapshot.getString("status") != AlertStatus.CLOSED.name) {
              transaction.update(ref, mapOf("petPhotoUrls" to photoUrls))
            }
          }
          .await()
      Result.success(Unit)
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) {
        throw e
      }
      // Firestore may wrap what the transaction throws: give back the missing alert as it is
      val missing =
          generateSequence<Throwable>(e) { it.cause }.firstOrNull { it is NoSuchElementException }
      Result.failure(missing ?: e)
    }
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
