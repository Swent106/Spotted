// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.notification

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.model.user.UserProfile
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.cached
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [NotificationPreferencesRepositoryFirestore] against the Firestore emulator, with its security
 * rules. Each test signs in a new anonymous user who already has a profile.
 */
@RunWith(AndroidJUnit4::class)
class NotificationPreferencesRepositoryFirestoreTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var repository: NotificationPreferencesRepositoryFirestore
  private lateinit var users: UserRepositoryFirestore
  private lateinit var me: String
  private val rejections = FakeWriteRejectionReporter()

  private val quietNights =
      NotificationPreferences(
          newSightingOnMyAlert = true,
          lostPetNearHome = false,
          thanksReceived = false,
          quietHours = QuietHours(startMinute = 22 * 60, endMinute = 7 * 60),
      )

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      repository = NotificationPreferencesRepositoryFirestore(firestore, rejections)
      users = UserRepositoryFirestore(firestore)
      me = Tasks.await(auth.signInAnonymously()).user!!.uid
    }
    users.saveUser(profile()).getOrThrow()
  }

  @After
  fun cleanUp() = runTest {
    users.deleteUser(me)
    withContext(Dispatchers.IO) { auth.signOut() }
  }

  @Test
  fun savePreferences_thenGetFromANewRepository_returnsWhatWasSaved() = runTest {
    assertTrue(repository.savePreferences(me, quietNights).isSuccess)

    val reread = NotificationPreferencesRepositoryFirestore(firestore).getPreferences(me)

    assertEquals(quietNights, reread.getOrThrow())
  }

  @Test
  fun savePreferences_withoutQuietHours_removesTheSavedOnes() = runTest {
    repository.savePreferences(me, quietNights).getOrThrow()
    val noQuietHours = quietNights.copy(quietHours = null)

    repository.savePreferences(me, noQuietHours).getOrThrow()
    // Saves don't wait for the server: read once it has answered both, or the read can come back
    // between the two and still show the quiet hours (seen on CI)
    rejections.assertReported(emptyList(), firestore)

    assertEquals(noQuietHours, repository.getPreferences(me).getOrThrow())
  }

  @Test
  fun savingOnlyTheChanges_turnsQuietHoursOnThenOff_bothTimesTogether() = runTest {
    val start = NotificationPreferences()
    val on = start.copy(quietHours = QuietHours(startMinute = 22 * 60, endMinute = 7 * 60))

    repository.savePreferences(me, on, before = start).getOrThrow()
    repository.savePreferences(me, start, before = on).getOrThrow()
    // The rules refuse a start without an end: a time left behind would show up here
    rejections.assertReported(emptyList(), firestore)

    val stored = onServer(firestore.collection("users").document(me))
    assertFalse(stored.contains("notificationPrefs.quietHoursStartMinute"))
    assertFalse(stored.contains("notificationPrefs.quietHoursEndMinute"))
    assertEquals(start, repository.getPreferences(me).getOrThrow())
  }

  @Test
  fun getPreferences_neverSaved_turnsEveryTypeOn() = runTest {
    assertEquals(NotificationPreferences(), repository.getPreferences(me).getOrThrow())
  }

  @Test
  fun getPreferences_withSomeKeysMissing_turnsTheMissingTypesOn() = runTest {
    withContext(Dispatchers.IO) {
      Tasks.await(profileDocument().update("notificationPrefs", mapOf("thanksReceived" to false)))
    }

    assertEquals(
        NotificationPreferences(thanksReceived = false),
        repository.getPreferences(me).getOrThrow(),
    )
  }

  @Test
  fun getPreferences_withoutAProfile_fails() = runTest {
    users.deleteUser(me).getOrThrow()

    val result = repository.getPreferences(me)

    assertTrue(result.exceptionOrNull() is NoSuchElementException)
  }

  @Test
  fun savePreferences_withoutAProfile_reportsOneRejection_andCreatesNothing() = runTest {
    users.deleteUser(me).getOrThrow()

    assertTrue(repository.savePreferences(me, quietNights).isSuccess)

    // The rules refuse it before Firestore can say NOT_FOUND: there is no profile to own
    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertTrue(repository.getPreferences(me).exceptionOrNull() is NoSuchElementException)
  }

  @Test
  fun savePreferences_offline_returnsAtOnce_isReadFromTheCache_andReachesTheServer() = runTest {
    firestore.awaitServerAnswers()

    firestore.whileOffline {
      assertTrue(
          returnsWithoutWaitingForServer { repository.savePreferences(me, quietNights) }.isSuccess
      )
      assertTrue(cached(profileDocument()).contains("notificationPrefs"))
      assertEquals(quietNights, repository.getPreferences(me).getOrThrow())
    }

    firestore.awaitServerAnswers()
    val stored = onServer(profileDocument()).get("notificationPrefs") as Map<*, *>
    assertEquals(false, stored["lostPetNearHome"])
    rejections.assertReported(emptyList(), firestore)
  }

  @Test
  fun observePreferences_emitsTheCurrentOnes_thenEachSave() = runTest {
    val emitted = mutableListOf<NotificationPreferences>()

    // Real time: the listener answers from the emulator, which virtual time doesn't wait for
    withContext(Dispatchers.IO) {
      withTimeout(TIMEOUT_MILLIS) {
        // One listener: it sees the defaults, then the save made once it is listening
        repository.observePreferences(me).first {
          val preferences = it.getOrThrow()
          emitted += preferences
          if (emitted.size == 1) repository.savePreferences(me, quietNights).getOrThrow()
          preferences == quietNights
        }
      }
    }

    assertEquals(NotificationPreferences(), emitted.first())
    assertEquals(quietNights, emitted.last())
  }

  @Test
  fun saveUser_afterSavingPreferences_keepsThem() = runTest {
    repository.savePreferences(me, quietNights).getOrThrow()

    users.saveUser(profile().copy(name = "Jamie Renamed")).getOrThrow()

    assertEquals(quietNights, repository.getPreferences(me).getOrThrow())
    assertEquals("Jamie Renamed", users.getUser(me).getOrThrow().name)
  }

  @Test
  fun invalidQuietHoursWrittenDirectly_areRefusedByTheRules() = runTest {
    val result = runCatching {
      withContext(Dispatchers.IO) {
        Tasks.await(
            profileDocument()
                .update(
                    "notificationPrefs",
                    mapOf("quietHoursStartMinute" to 600, "quietHoursEndMinute" to 600),
                )
        )
      }
    }

    assertPermissionDenied(result.exceptionOrNull())
    assertEquals(NotificationPreferences(), repository.getPreferences(me).getOrThrow())
  }

  @Test
  fun someoneElsesPreferences_canBeNeitherReadNorSaved() = runTest {
    val other = "other-${UUID.randomUUID()}"

    assertPermissionDenied(repository.getPreferences(other).exceptionOrNull())
    assertPermissionDenied(repository.observePreferences(other).first().exceptionOrNull())
    assertTrue(repository.savePreferences(other, quietNights).isSuccess)
    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
  }

  @Test
  fun deletingThePreferencesField_turnsEveryTypeBackOn() = runTest {
    repository.savePreferences(me, quietNights).getOrThrow()

    withContext(Dispatchers.IO) {
      Tasks.await(profileDocument().update("notificationPrefs", FieldValue.delete()))
    }

    assertEquals(NotificationPreferences(), repository.getPreferences(me).getOrThrow())
  }

  private fun profile() =
      UserProfile(uid = me, name = "Jamie", username = "jamie", email = "jamie@example.com")

  private fun profileDocument() = firestore.collection("users").document(me)

  private fun assertPermissionDenied(error: Throwable?) {
    val cause = if (error is ExecutionException) error.cause else error
    assertTrue(
        "expected PERMISSION_DENIED, was $error",
        (cause as? FirebaseFirestoreException)?.code ==
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
    )
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
  }
}
