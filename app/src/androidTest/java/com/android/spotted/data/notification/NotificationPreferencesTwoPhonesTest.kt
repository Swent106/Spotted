// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.notification

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.user.UserProfile
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.deleteAccountOnBothPhones
import com.android.spotted.utils.phoneB
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.setNetwork
import com.android.spotted.utils.signInOnBothPhones
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The conflict rule of #621 for the notification settings (#689): the user turns off a different
 * switch on each of two phones while both are offline. Both switches stay off.
 */
@RunWith(AndroidJUnit4::class)
class NotificationPreferencesTwoPhonesTest {
  private lateinit var authA: FirebaseAuth
  private lateinit var firestoreA: FirebaseFirestore
  private lateinit var authB: FirebaseAuth
  private lateinit var firestoreB: FirebaseFirestore
  private val rejectionsA = FakeWriteRejectionReporter()
  private val rejectionsB = FakeWriteRejectionReporter()
  private lateinit var repositoryA: NotificationPreferencesRepositoryFirestore
  private lateinit var repositoryB: NotificationPreferencesRepositoryFirestore
  private lateinit var uid: String

  @Before
  fun setUp() = runTest {
    authA = FirebaseAuth.getInstance()
    firestoreA = FirebaseFirestore.getInstance()
    authB = FirebaseAuth.getInstance(phoneB)
    firestoreB = FirebaseFirestore.getInstance(phoneB)
    repositoryA = NotificationPreferencesRepositoryFirestore(firestoreA, rejectionsA)
    repositoryB = NotificationPreferencesRepositoryFirestore(firestoreB, rejectionsB)

    uid = signInOnBothPhones(authA, authB)
    // The preferences live in the profile, which must exist
    UserRepositoryFirestore(firestoreA)
        .saveUser(
            UserProfile(
                uid = uid,
                name = "Jamie",
                email = authA.currentUser!!.email!!,
                username = "jamie${uid.take(8)}",
            )
        )
        .getOrThrow()
    // Both phones have loaded the settings, as the settings screen does
    assertEquals(NotificationPreferences(), repositoryB.getPreferences(uid).getOrThrow())
  }

  @After
  fun tearDown() = runTest {
    withContext(Dispatchers.IO) {
      // setUp may have failed before the profile was saved
      if (::uid.isInitialized) {
        Tasks.await(firestoreA.collection("users").document(uid).delete())
      }
    }
    deleteAccountOnBothPhones(authA, authB)
  }

  @Test
  fun oneSwitchOffOnA_anotherOffOnB_bothOffline_bothStayOffAfterReconnecting() = runTest {
    val loaded = NotificationPreferences()
    setNetwork(enabled = false, firestoreA, firestoreB)
    try {
      assertTrue(
          returnsWithoutWaitingForServer {
            repositoryA.savePreferences(uid, loaded.copy(lostPetNearHome = false), loaded)
          }
              .isSuccess
      )
      assertTrue(
          returnsWithoutWaitingForServer {
            repositoryB.savePreferences(uid, loaded.copy(thanksReceived = false), loaded)
          }
              .isSuccess
      )
    } finally {
      setNetwork(enabled = true, firestoreA, firestoreB)
    }

    // A reaches the server first, then B: sending the whole map, B would turn A's switch back on
    firestoreA.awaitServerAnswers()
    firestoreB.awaitServerAnswers()

    assertEquals(
        loaded.copy(lostPetNearHome = false, thanksReceived = false),
        repositoryA.getPreferences(uid).getOrThrow(),
    )
    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(emptyList(), firestoreB)
  }
}
