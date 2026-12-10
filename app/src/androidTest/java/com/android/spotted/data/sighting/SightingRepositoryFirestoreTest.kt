// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted.data.sighting

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.cached
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SightingRepositoryFirestoreTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var repository: SightingRepositoryFirestore
  private val insertedSightingIds = mutableListOf<String>()
  private val insertedAlertIds = mutableListOf<String>()
  private val rejections = FakeWriteRejectionReporter()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      repository = SightingRepositoryFirestore(firestore, rejections)
      Tasks.await(auth.signInAnonymously())
    }
  }

  @After
  fun cleanUp() = runTest {
    // Saves don't wait for the server: let it answer, so nothing arrives after the cleanup
    firestore.awaitServerAnswers()
    withContext(Dispatchers.IO) {
      // Reviewed sightings and other users' alerts cannot be deleted by the test user, so
      // everything is deleted as the admin
      insertedSightingIds.forEach { id ->
        emulatorRequest(method = "DELETE", path = "sightings/$id")
      }
      insertedAlertIds.forEach { id -> emulatorRequest(method = "DELETE", path = "alerts/$id") }
      auth.signOut()
    }
  }

  @Test
  fun getNewId_returnsDistinctDocumentIds() {
    val firstId = repository.getNewId()
    val secondId = repository.getNewId()

    assertFalse(firstId.isBlank())
    assertFalse(secondId.isBlank())
    assertFalse(firstId == secondId)
  }

  @Test
  fun reportSighting_storesAllFieldsInFirestore() = runTest {
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val sighting =
        sighting(
                id = repository.getNewId(),
                alertId = alertId,
                photoUrl = "https://example.test/milo.jpg",
                headingDegrees = 45,
            )
            .copy(
                activities = setOf(AnimalActivity.HIDING, AnimalActivity.EATING),
                conditions = setOf(AnimalCondition.LIMPING, AnimalCondition.THIN),
                reactions =
                    setOf(AnimalReaction.KEPT_ITS_DISTANCE, AnimalReaction.GROWLED_OR_HISSED),
                placeType = PlaceType.PARK,
                collar = CollarStatus.NO_COLLAR,
            )

    assertTrue(repository.reportSighting(sighting).isSuccess)

    assertEquals(listOf(sighting), repository.getSightingsForAlert(alertId).getOrThrow())
  }

  @Test
  fun reportSighting_withoutAlertOrPhoto_isStored() = runTest {
    val sighting = sighting(id = repository.getNewId(), alertId = null, photoUrl = null)

    assertTrue(repository.reportSighting(sighting).isSuccess)

    val snapshot =
        withContext(Dispatchers.IO) {
          Tasks.await(firestore.collection("sightings").document(sighting.id).get())
        }
    assertTrue(snapshot.exists())
    assertEquals(currentUserId(), snapshot.getString("reporterId"))
  }

  @Test
  fun reportSighting_sameIdAgain_replacesSighting() = runTest {
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val first = sighting(id = repository.getNewId(), alertId = alertId, species = Species.DOG)
    val replacement = first.copy(species = Species.CAT, seenAtMillis = 5_000L)

    repository.reportSighting(first).getOrThrow()
    repository.reportSighting(replacement).getOrThrow()

    assertEquals(listOf(replacement), repository.getSightingsForAlert(alertId).getOrThrow())
  }

  @Test
  fun reportSighting_forAnotherReporter_returnsFailure() = runTest {
    val sighting = sighting(id = repository.getNewId(), reporterId = "someone-else")
    // The write is denied, so there is nothing to clean up (deleting it would be denied too)
    insertedSightingIds -= sighting.id

    assertTrue(repository.reportSighting(sighting).isFailure)

    // Returned to the caller, so not reported a second time
    rejections.assertReported(emptyList(), firestore)
  }

  // #621: offline, a save returns as soon as the phone has it, instead of waiting for the server

  @Test
  fun reportSighting_whenTheNetworkDropsBeforeTheAnswer_stopsWaiting_andIsSentOnReconnect() =
      runTest {
        // reportSighting waits for the server, but only so long: here 200 ms instead of 10 s
        val briefly =
            SightingRepositoryFirestore(firestore, rejections, serverAnswerTimeoutMillis = 200)
        val sighting = sighting(id = repository.getNewId(), alertId = null)

        firestore.whileOffline {
          assertTrue(returnsWithoutWaitingForServer { briefly.reportSighting(sighting) }.isSuccess)
          assertEquals(
              currentUserId(),
              cached(sightingDocument(sighting.id)).getString("reporterId"),
          )
        }

        rejections.assertReported(emptyList(), firestore)
      }

  @Test
  fun reportSighting_offline_onAnAlertClosedBeforeReconnecting_isKept() = runTest {
    // #624: the reporter's phone is offline, and the owner finds the pet meanwhile
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val briefly =
        SightingRepositoryFirestore(firestore, rejections, serverAnswerTimeoutMillis = 200)
    val sighting = sighting(id = repository.getNewId(), alertId = alertId, seenAtMillis = 5_000L)
    insertedSightingIds += sighting.id

    firestore.whileOffline {
      assertTrue(returnsWithoutWaitingForServer { briefly.reportSighting(sighting) }.isSuccess)
      closeAlertBypassingRules(alertId, closedAtMillis = 2_000L)
    }

    // Kept, not refused: My sightings shows it as seen after the pet was found
    rejections.assertReported(emptyList(), firestore)
    val stored = onServer(sightingDocument(sighting.id))
    assertEquals(alertId, stored.getString("alertId"))
    assertEquals(5_000L, stored.getLong("seenAtMillis"))
  }

  @Test
  fun reportSighting_online_onAnAlreadyClosedAlert_isAcceptedByTheServer() = runTest {
    // #624: online, reportSighting waits for the server's answer: here an acceptance, not a
    // refusal that the reporter would see as a failed send
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    closeAlertBypassingRules(alertId, closedAtMillis = 2_000L)
    val sighting = sighting(id = repository.getNewId(), alertId = alertId, seenAtMillis = 5_000L)
    insertedSightingIds += sighting.id

    assertTrue(repository.reportSighting(sighting).isSuccess)

    rejections.assertReported(emptyList(), firestore)
    val stored = onServer(sightingDocument(sighting.id))
    assertTrue(stored.exists())
    assertEquals(alertId, stored.getString("alertId"))
  }

  @Test
  fun setSightingStatus_offline_returnsAtOnce_andIsAcceptedOnReconnect() = runTest {
    val alertId = seedAlertBypassingRules(ownerId = currentUserId())
    val sighting =
        sighting(id = repository.getNewId(), reporterId = OTHER_REPORTER, alertId = alertId)
    seedBypassingRules(sighting)
    // Loaded on the phone, as the alert owner's screen does
    repository.getSightingsForAlert(alertId).getOrThrow()

    firestore.whileOffline {
      val result = returnsWithoutWaitingForServer {
        repository.setSightingStatus(sighting.id, SightingStatus.DISMISSED)
      }
      assertTrue(result.isSuccess)
      assertEquals("DISMISSED", cached(sightingDocument(sighting.id)).getString("status"))
    }

    rejections.assertReported(emptyList(), firestore)
    assertEquals(
        SightingStatus.DISMISSED,
        repository.getSightingsForAlert(alertId).getOrThrow().single().status,
    )
  }

  @Test
  fun getSightingsForAlert_returnsOnlyThatAlertsSightings_mostRecentFirst() = runTest {
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val otherAlertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val older =
        sighting(id = "b-${repository.getNewId()}", alertId = alertId, seenAtMillis = 1_000L)
    val newer = sighting(id = repository.getNewId(), alertId = alertId, seenAtMillis = 3_000L)
    val sameTimeAsOlder =
        sighting(id = "a-${repository.getNewId()}", alertId = alertId, seenAtMillis = 1_000L)
    val otherAlert = sighting(id = repository.getNewId(), alertId = otherAlertId)
    val noAlert = sighting(id = repository.getNewId(), alertId = null)

    listOf(older, newer, sameTimeAsOlder, otherAlert, noAlert).forEach {
      repository.reportSighting(it).getOrThrow()
    }

    assertEquals(
        listOf(newer, sameTimeAsOlder, older),
        repository.getSightingsForAlert(alertId).getOrThrow(),
    )
  }

  @Test
  fun getSightingsForAlert_whenNone_returnsEmptyList() = runTest {
    assertTrue(repository.getSightingsForAlert(repository.getNewId()).getOrThrow().isEmpty())
  }

  @Test
  fun getSightingsForAlert_skipsSightingsWithUnknownSpecies() = runTest {
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val valid = sighting(id = repository.getNewId(), alertId = alertId)
    repository.reportSighting(valid).getOrThrow()
    val invalidId = repository.getNewId()
    insertedSightingIds += invalidId
    // The rules reject unknown species, so the old or broken document is written as an admin
    seedSightingBypassingRules(invalidId, alertId, species = "PARROT")

    assertEquals(listOf(valid), repository.getSightingsForAlert(alertId).getOrThrow())
  }

  @Test
  fun getSightingsForAlert_readsStatus_andTreatsMissingStatusAsPending() = runTest {
    val alertId = repository.getNewId()
    val legacyId = repository.getNewId()
    val unknownStatusId = repository.getNewId()
    insertedSightingIds += listOf(legacyId, unknownStatusId)
    // Sightings saved before the status existed have none; unknown values are skipped
    seedSightingBypassingRules(legacyId, alertId, species = "DOG", status = null)
    seedSightingBypassingRules(unknownStatusId, alertId, species = "DOG", status = "MAYBE")

    assertEquals(
        listOf(legacyId to SightingStatus.PENDING),
        repository.getSightingsForAlert(alertId).getOrThrow().map { it.id to it.status },
    )
    assertNull(repository.getSightingsForAlert(alertId).getOrThrow().single().headingDegrees)
  }

  @Test
  fun getSightingsForAlert_withoutDetails_loadsEmptySetsAndUnknown() = runTest {
    // Sightings saved before the details existed have none of their fields
    val legacy = seedAndLoadDetails()

    assertEquals(emptySet<AnimalActivity>(), legacy.activities)
    assertEquals(emptySet<AnimalCondition>(), legacy.conditions)
    assertEquals(emptySet<AnimalReaction>(), legacy.reactions)
    assertEquals(PlaceType.UNKNOWN, legacy.placeType)
    assertEquals(CollarStatus.UNKNOWN, legacy.collar)
  }

  @Test
  fun getSightingsForAlert_dropsUnknownActivity() = runTest {
    val loaded = seedAndLoadDetails(activities = listOf("EATING", "TELEPORTING"))

    assertEquals(setOf(AnimalActivity.EATING), loaded.activities)
  }

  @Test
  fun getSightingsForAlert_dropsUnknownCondition() = runTest {
    val loaded = seedAndLoadDetails(conditions = listOf("THIN", "DEAD"))

    assertEquals(setOf(AnimalCondition.THIN), loaded.conditions)
  }

  @Test
  fun getSightingsForAlert_dropsUnknownReaction() = runTest {
    val loaded = seedAndLoadDetails(reactions = listOf("HID", "DANCED"))

    assertEquals(setOf(AnimalReaction.HID), loaded.reactions)
  }

  @Test
  fun getSightingsForAlert_loadsUnknownPlaceTypeAsUnknown() = runTest {
    val loaded = seedAndLoadDetails(placeType = "BEACH")

    assertEquals(PlaceType.UNKNOWN, loaded.placeType)
  }

  @Test
  fun getSightingsForAlert_loadsUnknownCollarAsUnknown() = runTest {
    val loaded = seedAndLoadDetails(collar = "MAYBE")

    assertEquals(CollarStatus.UNKNOWN, loaded.collar)
  }

  @Test
  fun observeSightingsForAlert_emitsCurrentSightingsThenEveryChange() = runTest {
    // The test user owns the alert, so its sightings come from another user, written as the admin
    val alertId = seedAlertBypassingRules(ownerId = currentUserId())
    // On another alert: never emitted
    seedBypassingRules(
        sighting(
            id = repository.getNewId(),
            reporterId = OTHER_REPORTER,
            alertId = repository.getNewId(),
        )
    )

    assertLiveNewestFirst(
        observe = { repository.observeSightingsForAlert(alertId) },
        sightingSeenAt = { id, seenAtMillis ->
          sighting(id, reporterId = OTHER_REPORTER, alertId = alertId, seenAtMillis = seenAtMillis)
        },
        add = { seedBypassingRules(it) },
        dismiss = { repository.setSightingStatus(it.id, SightingStatus.DISMISSED).getOrThrow() },
    )
  }

  @Test
  fun observeSightingsForAlert_whenNone_emitsEmptyList() = runTest {
    val alertId = repository.getNewId()

    inRealTime {
      val firstEmission = repository.observeSightingsForAlert(alertId).first()
      assertEquals(emptyList<Sighting>(), firstEmission.getOrThrow())
    }
  }

  @Test
  fun observeSightingsForAlert_stopsListeningWhenCollectorIsCancelled() = runTest {
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val before = sighting(id = repository.getNewId(), alertId = alertId)
    val after = sighting(id = repository.getNewId(), alertId = alertId, seenAtMillis = 2_000L)
    repository.reportSighting(before).getOrThrow()

    val received = CopyOnWriteArrayList<List<Sighting>>()
    inRealTime {
      val listening = CompletableDeferred<Unit>()
      val collector = launch {
        repository.observeSightingsForAlert(alertId).collect {
          received += it.getOrThrow()
          if (it.getOrThrow() == listOf(before)) listening.complete(Unit)
        }
      }
      listening.await()
      collector.cancelAndJoin()
      val receivedBeforeCancel = received.toList()

      repository.reportSighting(after).getOrThrow()
      // A new listener sees the change, so the cancelled one would have received it by now too
      repository.observeSightingsForAlert(alertId).first { it.getOrNull() == listOf(after, before) }

      assertEquals(receivedBeforeCancel, received.toList())
    }
  }

  @Test
  fun observeSightingsByReporter_emitsMineNewestFirst_withAndWithoutAlert_thenEveryChange() =
      runTest {
        val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
        // Another reporter's sighting on the same alert: never emitted
        seedBypassingRules(
            sighting(id = repository.getNewId(), reporterId = OTHER_REPORTER, alertId = alertId)
        )

        assertLiveNewestFirst(
            observe = { repository.observeSightingsByReporter(currentUserId()) },
            // The newest has no alert, so the list mixes sightings with and without one
            sightingSeenAt = { id, seenAtMillis ->
              sighting(
                  id,
                  alertId = alertId.takeIf { seenAtMillis != NEWER_SEEN_AT },
                  seenAtMillis = seenAtMillis,
              )
            },
            add = { repository.reportSighting(it).getOrThrow() },
            // The alert owner (not the test user) dismisses it: the reporter's list shows it too.
            // HttpURLConnection has no PATCH, so the admin rewrites it with the new status.
            dismiss = {
              emulatorRequest(method = "DELETE", path = "sightings/${it.id}")
              seedBypassingRules(it.copy(status = SightingStatus.DISMISSED))
            },
        )
      }

  @Test
  fun observeSightingsByReporter_keepsEachStatus() = runTest {
    val mine =
        SightingStatus.entries.mapIndexed { index, status ->
          sighting(id = repository.getNewId(), seenAtMillis = index.toLong())
              .copy(status = status)
              .also { seedBypassingRules(it) }
        }

    assertEquals(mine.reversed(), loadMine())
  }

  @Test
  fun observeSightingsByReporter_whenNoneOfMine_emitsEmptyList_withoutOthers() = runTest {
    seedBypassingRules(sighting(id = repository.getNewId(), reporterId = OTHER_REPORTER))
    val mine = sighting(id = repository.getNewId())

    inRealTime {
      val updates = repository.observeSightingsByReporter(currentUserId()).produceIn(this)

      assertEquals(emptyList<Sighting>(), updates.receive().getOrThrow())
      // The first emission may come from the local cache. Once the list is exactly [mine], the
      // server answered: without the reporter filter it would also hold the other sighting.
      repository.reportSighting(mine).getOrThrow()
      updates.awaitSightings(listOf(mine))

      updates.cancel()
    }
  }

  @Test
  fun observeSightingsByReporter_skipsInvalidSightings() = runTest {
    val valid = sighting(id = repository.getNewId(), seenAtMillis = 1_000L)
    repository.reportSighting(valid).getOrThrow()
    val invalidId = repository.getNewId()
    insertedSightingIds += invalidId
    // The rules reject unknown species, so the old or broken document is written as an admin.
    // The helper writes it with the test user as reporter, so the query does read it.
    seedSightingBypassingRules(invalidId, repository.getNewId(), species = "PARROT")

    assertEquals(listOf(valid), loadMine())
  }

  @Test
  fun observeSightingsByReporter_forAnotherUser_endsWithFailure_withoutTheirSightings() = runTest {
    seedBypassingRules(sighting(id = repository.getNewId(), reporterId = OTHER_REPORTER))

    inRealTime {
      // The SDK may first emit what its local cache has (nothing here) before the server refuses
      val emissions =
          repository
              .observeSightingsByReporter(OTHER_REPORTER)
              .transformWhile { result ->
                emit(result)
                result.isSuccess
              }
              .toList()

      // Refused by the rules, not any other error (e.g. a missing index)
      assertEquals(
          FirebaseFirestoreException.Code.PERMISSION_DENIED,
          (emissions.last().exceptionOrNull() as? FirebaseFirestoreException)?.code,
      )
      assertTrue(emissions.dropLast(1).all { it.getOrThrow().isEmpty() })
    }
  }

  @Test
  fun reportSighting_sameIdAfterReview_returnsFailureAndKeepsReview() = runTest {
    // The test user reports on another user's alert; the owner's review is written as the admin
    val alertId = seedAlertBypassingRules(ownerId = ALERT_OWNER)
    val confirmed =
        sighting(id = repository.getNewId(), alertId = alertId)
            .copy(status = SightingStatus.CONFIRMED)
    seedBypassingRules(confirmed)

    assertTrue(repository.reportSighting(confirmed.copy(seenAtMillis = 5_000L)).isFailure)

    rejections.assertReported(emptyList(), firestore)
    assertEquals(listOf(confirmed), repository.getSightingsForAlert(alertId).getOrThrow())
  }

  @Test
  fun setSightingStatus_byAlertOwner_changesOnlyTheStatus() = runTest {
    // The test user owns the alert, so the sighting comes from another user, written as the admin
    val alertId = seedAlertBypassingRules(ownerId = currentUserId())
    val sighting =
        sighting(id = repository.getNewId(), reporterId = OTHER_REPORTER, alertId = alertId)
    seedBypassingRules(sighting)

    assertTrue(repository.setSightingStatus(sighting.id, SightingStatus.DISMISSED).isSuccess)

    assertEquals(
        listOf(sighting.copy(status = SightingStatus.DISMISSED)),
        repository.getSightingsForAlert(alertId).getOrThrow(),
    )
  }

  @Test
  fun setSightingStatus_whenNotAllowed_reportsOneRejectionEach() = runTest {
    val someoneElsesAlert = seedAlertBypassingRules(ownerId = "someone-else")
    val notMyAlert = sighting(id = repository.getNewId(), alertId = someoneElsesAlert)
    val noAlert = sighting(id = repository.getNewId(), alertId = null)
    repository.reportSighting(notMyAlert).getOrThrow()
    repository.reportSighting(noAlert).getOrThrow()

    firestore.awaitServerAnswers()

    assertTrue(repository.setSightingStatus(notMyAlert.id, SightingStatus.DISMISSED).isSuccess)
    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertTrue(repository.setSightingStatus(noAlert.id, SightingStatus.DISMISSED).isSuccess)
    rejections.assertReported(
        listOf(WriteRejectionReason.PERMISSION_DENIED, WriteRejectionReason.PERMISSION_DENIED),
        firestore,
    )
    assertTrue(
        repository.setSightingStatus(repository.getNewId(), SightingStatus.DISMISSED).isSuccess
    )
    // A missing sighting: the rules refuse it before Firestore can say NOT_FOUND
    rejections.assertReported(
        listOf(
            WriteRejectionReason.PERMISSION_DENIED,
            WriteRejectionReason.PERMISSION_DENIED,
            WriteRejectionReason.PERMISSION_DENIED,
        ),
        firestore,
    )
    assertEquals(
        SightingStatus.PENDING,
        repository.getSightingsForAlert(someoneElsesAlert).getOrThrow().single().status,
    )
  }

  @Test
  fun setSightingStatus_votedFalse_failsAndChangesNothing() = runTest {
    // Even the alert owner cannot hide a sighting as false: only the votes can (#463)
    val alertId = seedAlertBypassingRules(ownerId = currentUserId())
    val sighting =
        sighting(id = repository.getNewId(), reporterId = OTHER_REPORTER, alertId = alertId)
    seedBypassingRules(sighting)

    val error =
        repository.setSightingStatus(sighting.id, SightingStatus.VOTED_FALSE).exceptionOrNull()

    assertTrue(error is IllegalArgumentException)
    assertEquals(listOf(sighting), repository.getSightingsForAlert(alertId).getOrThrow())
  }

  private fun sightingDocument(id: String) = firestore.collection("sightings").document(id)

  private fun currentUserId(): String =
      requireNotNull(auth.currentUser) { "Test user was not authenticated" }.uid

  /**
   * Runs [block] on a real dispatcher: `runTest` skips delays, so a timeout would fire before
   * Firestore answers.
   */
  private suspend fun <T> inRealTime(block: suspend CoroutineScope.() -> T): T =
      withContext(Dispatchers.Default) { withTimeout(TIMEOUT_MILLIS) { block() } }

  /**
   * The test user's sightings, as [SightingRepositoryFirestore.observeSightingsByReporter] emits.
   */
  private suspend fun loadMine(): List<Sighting> = inRealTime {
    repository.observeSightingsByReporter(currentUserId()).first().getOrThrow()
  }

  /**
   * Checks a live query, the same way for both observe functions: [observe] emits the sightings
   * right away, most recently seen first with ties broken by id, then again when one is added and
   * when one is dismissed. [sightingSeenAt] makes a sighting the query returns, [add] saves it and
   * [dismiss] dismisses it.
   */
  private suspend fun assertLiveNewestFirst(
      observe: () -> Flow<Result<List<Sighting>>>,
      sightingSeenAt: (id: String, seenAtMillis: Long) -> Sighting,
      add: suspend (Sighting) -> Unit,
      dismiss: suspend (Sighting) -> Unit,
  ) {
    val older = sightingSeenAt("b-${repository.getNewId()}", OLDER_SEEN_AT)
    val sameTime = sightingSeenAt("a-${repository.getNewId()}", OLDER_SEEN_AT)
    val newer = sightingSeenAt(repository.getNewId(), NEWER_SEEN_AT)
    add(older)

    inRealTime {
      val updates = observe().produceIn(this)

      updates.awaitSightings(listOf(older))
      add(sameTime)
      updates.awaitSightings(listOf(sameTime, older))
      add(newer)
      updates.awaitSightings(listOf(newer, sameTime, older))
      dismiss(older)
      updates.awaitSightings(listOf(newer, sameTime, older.copy(status = SightingStatus.DISMISSED)))

      updates.cancel()
    }
  }

  /** Skips emissions until the sightings are [expected] (local writes can emit several times). */
  private suspend fun ReceiveChannel<Result<List<Sighting>>>.awaitSightings(
      expected: List<Sighting>
  ) {
    while (receive().getOrThrow() != expected) {
      // Wait for the next emission
    }
  }

  /** Writes a minimal alert (only what the sighting rules read) and returns its id. */
  private suspend fun seedAlertBypassingRules(ownerId: String): String {
    val id = repository.getNewId()
    insertedAlertIds += id
    seedBypassingRules(
        collection = "alerts",
        id = id,
        fields =
            JSONObject()
                .put("id", JSONObject().put("stringValue", id))
                .put("ownerId", JSONObject().put("stringValue", ownerId))
                .put("status", JSONObject().put("stringValue", "OPEN")),
    )
    return id
  }

  /** Closes the alert [id] as its owner would, through the emulator's admin access. */
  private suspend fun closeAlertBypassingRules(id: String, closedAtMillis: Long) {
    val fields =
        JSONObject()
            .put("status", JSONObject().put("stringValue", "CLOSED"))
            .put("closedAtMillis", JSONObject().put("integerValue", closedAtMillis.toString()))
    val mask = "updateMask.fieldPaths=status&updateMask.fieldPaths=closedAtMillis"
    val response = emulatorRequest("PATCH", "alerts/$id?$mask", JSONObject().put("fields", fields))
    assertEquals(HttpURLConnection.HTTP_OK, response)
  }

  /** Writes [sighting] as the admin, e.g. one reported by another user on the test user's alert. */
  private suspend fun seedBypassingRules(sighting: Sighting) {
    val location =
        JSONObject()
            .put("latitude", JSONObject().put("doubleValue", sighting.location.latitude))
            .put("longitude", JSONObject().put("doubleValue", sighting.location.longitude))
    val fields =
        JSONObject()
            .put("id", JSONObject().put("stringValue", sighting.id))
            .put("reporterId", JSONObject().put("stringValue", sighting.reporterId))
            .put("location", JSONObject().put("mapValue", JSONObject().put("fields", location)))
            .put("seenAtMillis", JSONObject().put("integerValue", sighting.seenAtMillis.toString()))
            .put("species", JSONObject().put("stringValue", sighting.species.name))
            .put("photoUrl", stringOrNull(sighting.photoUrl))
            .put("alertId", stringOrNull(sighting.alertId))
            .put("status", JSONObject().put("stringValue", sighting.status.name))
            .put(
                "headingDegrees",
                sighting.headingDegrees?.let { JSONObject().put("integerValue", it.toString()) }
                    ?: JSONObject().put("nullValue", JSONObject.NULL),
            )
    seedBypassingRules(collection = "sightings", id = sighting.id, fields = fields)
  }

  private fun stringOrNull(value: String?): JSONObject =
      if (value == null) JSONObject().put("nullValue", JSONObject.NULL)
      else JSONObject().put("stringValue", value)

  /** A Firestore REST array of strings: {"arrayValue": {"values": [{"stringValue": ...}]}}. */
  private fun stringArray(values: List<String>): JSONObject =
      JSONObject()
          .put(
              "arrayValue",
              JSONObject()
                  .put("values", JSONArray(values.map { JSONObject().put("stringValue", it) })),
          )

  /**
   * Seeds one sighting with these raw detail values as the admin (the rules would reject unknown
   * ones), then loads it back. Fails if the sighting is not loaded: details never make it invalid.
   */
  private suspend fun seedAndLoadDetails(
      activities: List<String>? = null,
      conditions: List<String>? = null,
      reactions: List<String>? = null,
      placeType: String? = null,
      collar: String? = null,
  ): Sighting {
    val alertId = repository.getNewId()
    val id = repository.getNewId()
    insertedSightingIds += id
    seedSightingBypassingRules(
        id,
        alertId,
        species = "DOG",
        activities = activities,
        conditions = conditions,
        reactions = reactions,
        placeType = placeType,
        collar = collar,
    )

    val loaded = repository.getSightingsForAlert(alertId).getOrThrow()
    assertEquals(listOf(id), loaded.map { it.id })
    return loaded.first()
  }

  private suspend fun seedSightingBypassingRules(
      id: String,
      alertId: String,
      species: String,
      status: String? = null,
      activities: List<String>? = null,
      conditions: List<String>? = null,
      reactions: List<String>? = null,
      placeType: String? = null,
      collar: String? = null,
  ) {
    val fields =
        JSONObject()
            .put("id", JSONObject().put("stringValue", id))
            .put("reporterId", JSONObject().put("stringValue", currentUserId()))
            .put(
                "location",
                JSONObject()
                    .put(
                        "mapValue",
                        JSONObject()
                            .put(
                                "fields",
                                JSONObject()
                                    .put("latitude", JSONObject().put("doubleValue", 46.5))
                                    .put("longitude", JSONObject().put("doubleValue", 6.6)),
                            ),
                    ),
            )
            .put("seenAtMillis", JSONObject().put("integerValue", "2000"))
            .put("species", JSONObject().put("stringValue", species))
            .put("photoUrl", JSONObject().put("nullValue", JSONObject.NULL))
            .put("alertId", JSONObject().put("stringValue", alertId))
    status?.let { fields.put("status", JSONObject().put("stringValue", it)) }
    activities?.let { fields.put("activities", stringArray(it)) }
    conditions?.let { fields.put("conditions", stringArray(it)) }
    reactions?.let { fields.put("reactions", stringArray(it)) }
    placeType?.let { fields.put("placeType", JSONObject().put("stringValue", it)) }
    collar?.let { fields.put("collar", JSONObject().put("stringValue", it)) }
    seedBypassingRules(collection = "sightings", id = id, fields = fields)
  }

  /**
   * Writes a document through the Firestore emulator's REST API with its "owner" token, which
   * bypasses the security rules.
   */
  private suspend fun seedBypassingRules(collection: String, id: String, fields: JSONObject) {
    val response =
        emulatorRequest(
            method = "POST",
            path = "$collection?documentId=$id",
            body = JSONObject().put("fields", fields),
        )
    assertEquals(HttpURLConnection.HTTP_OK, response)
  }

  /** Sends [method] to the emulator's REST API for [path] as the admin; returns the HTTP code. */
  private suspend fun emulatorRequest(method: String, path: String, body: JSONObject? = null): Int {
    val projectId = firestore.app.options.projectId
    val url =
        URL(
            "http://${firestore.firestoreSettings.host}/v1/projects/$projectId" +
                "/databases/(default)/documents/$path"
        )
    return withContext(Dispatchers.IO) {
      val connection = url.openConnection() as HttpURLConnection
      try {
        connection.requestMethod = method
        connection.setRequestProperty("Authorization", "Bearer owner")
        if (body != null) {
          connection.doOutput = true
          connection.setRequestProperty("Content-Type", "application/json")
          connection.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        connection.responseCode
      } finally {
        connection.disconnect()
      }
    }
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L

    /** When the sightings of [assertLiveNewestFirst] were seen. */
    const val OLDER_SEEN_AT = 1_000L
    const val NEWER_SEEN_AT = 3_000L

    /** Owner of the alerts the test user reports on: a sighting can't be on one's own alert. */
    const val ALERT_OWNER = "alert-owner"

    /** Reporter of the sightings on the test user's own alerts. */
    const val OTHER_REPORTER = "other-reporter"
  }

  private fun sighting(
      id: String,
      reporterId: String = currentUserId(),
      alertId: String? = null,
      seenAtMillis: Long = 1_000L,
      species: Species = Species.DOG,
      photoUrl: String? = null,
      headingDegrees: Int? = null,
  ): Sighting {
    insertedSightingIds += id
    return Sighting(
        id = id,
        reporterId = reporterId,
        location = Location(latitude = 46.5191, longitude = 6.5668),
        seenAtMillis = seenAtMillis,
        species = species,
        photoUrl = photoUrl,
        alertId = alertId,
        headingDegrees = headingDegrees,
    )
  }
}
