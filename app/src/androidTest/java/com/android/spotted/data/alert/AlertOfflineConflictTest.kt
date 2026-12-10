// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.alert

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertAlreadyOpenException
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sync.WriteRejectionReason.PERMISSION_DENIED
import com.android.spotted.utils.FirebaseEmulators
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.isCached
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * #624: publishing, closing and moving an alert work offline, and the conflict rules decide when
 * the writes reach the server. Phone B is a second [FirebaseApp], with its own cache and its own
 * queue of writes, signed in as the same owner as phone A.
 */
@RunWith(AndroidJUnit4::class)
class AlertOfflineConflictTest {
  private val email = "alert-offline-${UUID.randomUUID()}@example.com"
  private val password = "password-${UUID.randomUUID()}"

  private lateinit var authA: FirebaseAuth
  private lateinit var firestoreA: FirebaseFirestore
  private lateinit var authB: FirebaseAuth
  private lateinit var firestoreB: FirebaseFirestore
  private val rejectionsA = FakeWriteRejectionReporter()
  private val rejectionsB = FakeWriteRejectionReporter()
  private lateinit var repositoryA: AlertRepositoryFirestore
  private lateinit var repositoryB: AlertRepositoryFirestore
  private lateinit var ownerId: String
  private val petId = "pet-${UUID.randomUUID()}"
  private val alertIds = mutableListOf<String>()

  @Before
  fun setUp() = runTest {
    authA = FirebaseAuth.getInstance()
    firestoreA = FirebaseFirestore.getInstance()
    authB = FirebaseAuth.getInstance(phoneB)
    firestoreB = FirebaseFirestore.getInstance(phoneB)
    // The rules refuse a closing time before lostAtMillis (1000). Offline, publishing returns once
    // its wait for the server runs out: shortened, so it still returns well within the 5 s check
    repositoryA = AlertRepositoryFirestore(firestoreA, { 5_000L }, rejectionsA, SHORT_WAIT_MILLIS)
    repositoryB = AlertRepositoryFirestore(firestoreB, { 9_000L }, rejectionsB, SHORT_WAIT_MILLIS)
    ownerId =
        withContext(Dispatchers.IO) {
          val uid = Tasks.await(authA.createUserWithEmailAndPassword(email, password)).user!!.uid
          Tasks.await(authB.signInWithEmailAndPassword(email, password))
          val pet = mapOf("id" to petId, "ownerId" to uid, "name" to "Milo", "species" to "DOG")
          Tasks.await(firestoreA.collection("pets").document(petId).set(pet))
          uid
        }
  }

  @After
  fun tearDown() = runTest {
    withContext(Dispatchers.IO) {
      // Both phones back online, whatever the test did, so nothing stays queued
      listOf(firestoreA, firestoreB).forEach {
        Tasks.await(it.enableNetwork())
        Tasks.await(it.waitForPendingWrites())
      }
      // The alerts first: the rules keep the lock of an open alert
      alertIds.forEach { id ->
        runCatching { Tasks.await(firestoreA.collection("alerts").document(id).delete()) }
      }
      runCatching { Tasks.await(firestoreA.collection("openPetAlerts").document(petId).delete()) }
      runCatching { Tasks.await(firestoreA.collection("pets").document(petId).delete()) }
      authB.signOut()
      authA.currentUser?.let { Tasks.await(it.delete()) }
    }
  }

  // One phone, offline

  @Test
  fun publishOffline_showsAtOnce_andIsOnTheServerAfterReconnecting() = runTest {
    val alert = newAlert()

    firestoreA.whileOffline {
      assertTrue(returnsWithoutWaitingForServer { repositoryA.publishAlert(alert) }.isSuccess)
      // What Report missing and My alert read: the alert shows before the server has it
      assertEquals(
          listOf(alert.id),
          repositoryA.getOpenAlertsByOwner(ownerId).getOrThrow().map { it.id },
      )
      assertEquals(alert, repositoryA.getAlertById(alert.id).getOrThrow())
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    assertEquals(AlertStatus.OPEN.name, onServer(alertRef(alert.id)).getString("status"))
    assertEquals(alert.id, onServer(lockRef()).getString("alertId"))
  }

  @Test
  fun publishOffline_twiceForTheSamePet_refusesTheSecondAtOnce() = runTest {
    val first = newAlert()
    val second = newAlert()

    val refusal = firestoreA.whileOffline {
      repositoryA.publishAlert(first).getOrThrow()
      returnsWithoutWaitingForServer { repositoryA.publishAlert(second) }
    }

    // Refused from the phone's cache, without waiting for the server
    assertEquals(first.id, (refusal.exceptionOrNull() as? AlertAlreadyOpenException)?.openAlertId)
    rejectionsA.assertReported(emptyList(), firestoreA)
    assertTrue(onServer(alertRef(first.id)).exists())
    assertFalse(onServer(alertRef(second.id)).exists())
  }

  @Test
  fun closeOffline_showsClosedAtOnce_andIsClosedOnTheServerAfterReconnecting() = runTest {
    val alert = publishOnline()
    val found = FoundDetails(how = FoundHow.TAG_SCAN)

    firestoreA.whileOffline {
      assertTrue(
          returnsWithoutWaitingForServer { repositoryA.closeAlert(alert.id, found) }.isSuccess
      )
      // What My alert reads after the found form: "Milo is home!" plays offline
      val shown = repositoryA.getAlertById(alert.id).getOrThrow()
      assertEquals(AlertStatus.CLOSED, shown?.status)
      assertEquals(found, shown?.found)
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    val stored = onServer(alertRef(alert.id))
    assertEquals(AlertStatus.CLOSED.name, stored.getString("status"))
    assertEquals(5_000L, stored.getLong("closedAtMillis"))
    assertEquals(FoundHow.TAG_SCAN.name, stored.getString("found.how"))
  }

  @Test
  fun olderLastSeenOffline_isIgnored() = runTest {
    val alert = publishOnline()
    val newer = Location(latitude = 46.01, longitude = 6.02)
    repositoryA.updateLastSeen(alert.id, newer, seenAtMillis = 3_000L).getOrThrow()
    firestoreA.awaitServerAnswers()

    val moved = firestoreA.whileOffline {
      returnsWithoutWaitingForServer {
        repositoryA.updateLastSeen(alert.id, Location(46.05, 6.05), seenAtMillis = 2_000L)
      }
    }

    assertEquals(Result.success(false), moved)
    rejectionsA.assertReported(emptyList(), firestoreA)
    val stored = onServer(alertRef(alert.id))
    assertEquals(3_000L, stored.getLong("lastSeenAtMillis"))
    assertEquals(newer.latitude, stored.getDouble("lastKnownLocation.latitude")!!, 0.0)
  }

  @Test
  fun closeOffline_anAlertThisPhoneNeverRead_isWrittenAndAcceptedAtSync() = runTest {
    val alert = publishOnline()

    // Phone B has never read the alert: offline, it can't check it, and leaves it to the rules
    firestoreB.whileOffline {
      assertTrue(returnsWithoutWaitingForServer { repositoryB.closeAlert(alert.id) }.isSuccess)
    }

    rejectionsB.assertReported(emptyList(), firestoreB)
    assertEquals(AlertStatus.CLOSED.name, onServer(alertRef(alert.id)).getString("status"))
  }

  @Test
  fun publishThenCloseOffline_reachTheServerInOrder_andFreeThePet() = runTest {
    val alert = newAlert()

    firestoreA.whileOffline {
      repositoryA.publishAlert(alert).getOrThrow()
      // Closed before the publish ever reached the server: both are queued, in this order
      returnsWithoutWaitingForServer { repositoryA.closeAlert(alert.id) }.getOrThrow()
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    assertEquals(AlertStatus.CLOSED.name, onServer(alertRef(alert.id)).getString("status"))
    assertEquals(alert.id, onServer(lockRef()).getString("alertId"))
    // The pet is free again: a new alert for it is accepted by the server
    publishOnline()
    rejectionsA.assertReported(emptyList(), firestoreA)
  }

  @Test
  fun photosChangedOffline_reachTheServer() = runTest {
    val alert = publishOnline()
    val urls = List(3) { "firestore://photos/${petId}_$it" }

    firestoreA.whileOffline {
      assertTrue(
          returnsWithoutWaitingForServer { repositoryA.updatePetPhotos(alert.id, urls) }.isSuccess
      )
      assertEquals(urls, repositoryA.getAlertById(alert.id).getOrThrow()?.petPhotoUrls)
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    assertEquals(urls, onServer(alertRef(alert.id)).get("petPhotoUrls"))
  }

  @Test
  fun closeOffline_anAlertDeletedMeanwhile_isReportedAndCreatesNothing() = runTest {
    // Offline, the phone can't tell a deleted alert from one it never read: it writes, and the
    // server's answer must be reported, without the update creating a half alert
    val missing = repositoryA.getNewId()

    val result = firestoreA.whileOffline {
      returnsWithoutWaitingForServer { repositoryA.closeAlert(missing) }
    }

    assertTrue(result.isSuccess)
    // The rules read the alert's owner first, so the server refuses rather than "not found"
    rejectionsA.assertReported(listOf(PERMISSION_DENIED), firestoreA)
    assertFalse(onServer(alertRef(missing)).exists())
  }

  @Test
  fun lastSeenOffline_onAnAlertKnownClosed_writesNothing() = runTest {
    val alert = publishOnline()
    repositoryA.closeAlert(alert.id).getOrThrow()
    firestoreA.awaitServerAnswers()

    val moved = firestoreA.whileOffline {
      returnsWithoutWaitingForServer {
        repositoryA.updateLastSeen(alert.id, Location(46.05, 6.05), seenAtMillis = 3_000L)
      }
    }

    // Not even tried: nothing for the rules to refuse, so nothing reported
    assertEquals(Result.success(false), moved)
    rejectionsA.assertReported(emptyList(), firestoreA)
    assertEquals(null, onServer(alertRef(alert.id)).getLong("lastSeenAtMillis"))
  }

  @Test
  fun publishSignedOut_failsAtOnce_insteadOfBeingLeftToTheRules() = runTest {
    // Only "offline" is left to the rules: a refusal while reading is returned as it is
    val alert = newAlert()
    withContext(Dispatchers.IO) { authA.signOut() }
    val result =
        try {
          repositoryA.publishAlert(alert)
        } finally {
          withContext(Dispatchers.IO) {
            Tasks.await(authA.signInWithEmailAndPassword(email, password))
          }
        }

    assertEquals(
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        (result.exceptionOrNull() as? FirebaseFirestoreException)?.code,
    )
    rejectionsA.assertReported(emptyList(), firestoreA)
    assertFalse(onServer(alertRef(alert.id)).exists())
  }

  // Two phones: the conflict table of #624

  @Test
  fun twoAlertsForTheSamePet_theFirstToReachTheServerWins() = runTest {
    val fromA = newAlert()
    val fromB = newAlert()

    bothOffline {
      repositoryA.publishAlert(fromA).getOrThrow()
      // B has not seen A's alert: it can't refuse it at once
      repositoryB.publishAlert(fromB).getOrThrow()
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(listOf(PERMISSION_DENIED), firestoreB)
    assertEquals(fromA.id, onServer(lockRef()).getString("alertId"))
    assertTrue(onServer(alertRef(fromA.id)).exists())
    assertFalse(onServer(alertRef(fromB.id)).exists())
    // B's cache drops the refused alert, so it stops showing it
    assertFalse(isCached(alertRef(fromB.id, firestoreB)))
  }

  @Test
  fun closedOnA_lastSeenMovedOnB_closedWins() = runTest {
    val alert = publishOnline()
    // B has the alert, still open, in its cache
    assertEquals(AlertStatus.OPEN, repositoryB.getAlertById(alert.id).getOrThrow()?.status)

    bothOffline {
      repositoryA.closeAlert(alert.id).getOrThrow()
      assertEquals(
          Result.success(true),
          repositoryB.updateLastSeen(alert.id, Location(46.05, 6.05), seenAtMillis = 3_000L),
      )
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(listOf(PERMISSION_DENIED), firestoreB)
    val stored = onServer(alertRef(alert.id))
    assertEquals(AlertStatus.CLOSED.name, stored.getString("status"))
    assertEquals(null, stored.getLong("lastSeenAtMillis"))
  }

  @Test
  fun twoLastSeenUpdates_onlyTheNewerIsKept() = runTest {
    val alert = publishOnline()
    repositoryB.getAlertById(alert.id).getOrThrow()

    bothOffline {
      repositoryA
          .updateLastSeen(alert.id, Location(46.01, 6.01), seenAtMillis = 3_000L)
          .getOrThrow()
      // Newer than what B knows, older than A's: refused once A's has reached the server
      repositoryB
          .updateLastSeen(alert.id, Location(46.02, 6.02), seenAtMillis = 2_000L)
          .getOrThrow()
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(listOf(PERMISSION_DENIED), firestoreB)
    val stored = onServer(alertRef(alert.id))
    assertEquals(3_000L, stored.getLong("lastSeenAtMillis"))
    assertEquals(46.01, stored.getDouble("lastKnownLocation.latitude")!!, 0.0)
  }

  @Test
  fun closedOnA_photosChangedOnB_closedWins() = runTest {
    val alert = publishOnline()
    repositoryB.getAlertById(alert.id).getOrThrow()

    bothOffline {
      repositoryA.closeAlert(alert.id).getOrThrow()
      repositoryB.updatePetPhotos(alert.id, listOf("firestore://photos/new")).getOrThrow()
    }

    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(listOf(PERMISSION_DENIED), firestoreB)
    val stored = onServer(alertRef(alert.id))
    assertEquals(AlertStatus.CLOSED.name, stored.getString("status"))
    assertEquals(emptyList<String>(), stored.get("petPhotoUrls") ?: emptyList<String>())
  }

  @Test
  fun closedOnBothPhones_theFirstCloseIsKept() = runTest {
    val alert = publishOnline()
    repositoryB.getAlertById(alert.id).getOrThrow()

    bothOffline {
      repositoryA.closeAlert(alert.id, FoundDetails(how = FoundHow.TAG_SCAN)).getOrThrow()
      repositoryB.closeAlert(alert.id, FoundDetails(how = FoundHow.OTHER)).getOrThrow()
    }

    // Known limit (#624): B's close is refused at sync and reported, though the alert is closed
    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(listOf(PERMISSION_DENIED), firestoreB)
    val stored = onServer(alertRef(alert.id))
    assertEquals(5_000L, stored.getLong("closedAtMillis"))
    assertEquals(FoundHow.TAG_SCAN.name, stored.getString("found.how"))
  }

  /**
   * Runs [block] with both phones offline, then reconnects A first and waits for the server's
   * answers, then B: A's writes always reach the server first.
   */
  private suspend fun bothOffline(block: suspend () -> Unit) {
    withContext(Dispatchers.IO) {
      listOf(firestoreA, firestoreB).forEach { Tasks.await(it.disableNetwork()) }
    }
    try {
      block()
    } finally {
      withContext(Dispatchers.IO) {
        Tasks.await(firestoreA.enableNetwork())
        Tasks.await(firestoreA.waitForPendingWrites())
        Tasks.await(firestoreB.enableNetwork())
      }
    }
  }

  /** An open alert for the pet, published by A and confirmed by the server. */
  private suspend fun publishOnline(): Alert {
    val alert = newAlert()
    repositoryA.publishAlert(alert).getOrThrow()
    firestoreA.awaitServerAnswers()
    return alert
  }

  private fun newAlert() =
      Alert(
              id = repositoryA.getNewId(),
              petId = petId,
              ownerId = ownerId,
              lastKnownLocation = Location(latitude = 46.0, longitude = 6.0),
              lostAtMillis = 1_000L,
              petName = "Milo",
              petSpecies = Species.DOG,
          )
          .also { alertIds += it.id }

  private fun alertRef(id: String, firestore: FirebaseFirestore = firestoreA) =
      firestore.collection("alerts").document(id)

  private fun lockRef() = firestoreA.collection("openPetAlerts").document(petId)

  private companion object {
    /** Phone B, made once (Auth keeps using a deleted app), named apart from other tests'. */
    val phoneB: FirebaseApp by lazy {
      FirebaseApp.initializeApp(
              ApplicationProvider.getApplicationContext<Context>(),
              FirebaseApp.getInstance().options,
              "alertPhoneB",
          )
          .also { FirebaseEmulators.configure(it) }
    }

    const val SHORT_WAIT_MILLIS = 300L
  }
}
