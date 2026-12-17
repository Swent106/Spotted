// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.user

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.deleteAccountOnBothPhones
import com.android.spotted.utils.onServer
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
 * The conflict rule of #621 for the profile (#689), "field by field, last save wins": the user
 * edits their profile on two phones while both are offline, each from the profile it loaded before.
 */
@RunWith(AndroidJUnit4::class)
class UserTwoPhonesEditTest {
  private lateinit var authA: FirebaseAuth
  private lateinit var firestoreA: FirebaseFirestore
  private lateinit var authB: FirebaseAuth
  private lateinit var firestoreB: FirebaseFirestore
  private val rejectionsA = FakeWriteRejectionReporter()
  private val rejectionsB = FakeWriteRejectionReporter()
  private lateinit var repositoryA: UserRepositoryFirestore
  private lateinit var repositoryB: UserRepositoryFirestore
  private lateinit var profile: UserProfile

  @Before
  fun setUp() = runTest {
    authA = FirebaseAuth.getInstance()
    firestoreA = FirebaseFirestore.getInstance()
    authB = FirebaseAuth.getInstance(phoneB)
    firestoreB = FirebaseFirestore.getInstance(phoneB)
    repositoryA = UserRepositoryFirestore(firestoreA, rejectionsA)
    repositoryB = UserRepositoryFirestore(firestoreB, rejectionsB)

    val uid = signInOnBothPhones(authA, authB)
    profile =
        UserProfile(
            uid = uid,
            name = "Jamie Doe",
            phone = "+41 79 123 45 67",
            email = authA.currentUser!!.email!!,
            homeArea = "Lausanne",
            username = "jamie${uid.take(8).lowercase()}",
        )
    repositoryA.saveUser(profile).getOrThrow()
    // Both phones have loaded the profile, as the profile screen does
    assertEquals(profile, repositoryB.getUser(uid).getOrThrow())
  }

  @After
  fun tearDown() = runTest {
    withContext(Dispatchers.IO) {
      // setUp may have failed before the profile was saved
      if (::profile.isInitialized) {
        Tasks.await(firestoreA.collection("users").document(profile.uid).delete())
      }
    }
    deleteAccountOnBothPhones(authA, authB)
  }

  @Test
  fun phoneEditedOnA_nameEditedOnB_bothOffline_bothAreKeptAfterReconnecting() = runTest {
    setNetwork(enabled = false, firestoreA, firestoreB)
    try {
      assertTrue(
          returnsWithoutWaitingForServer {
            repositoryA.saveUser(profile.copy(phone = "+41 78 000 00 00"), loaded = profile)
          }
              .isSuccess
      )
      assertTrue(
          returnsWithoutWaitingForServer {
            repositoryB.saveUser(profile.copy(name = "Jamie Smith"), loaded = profile)
          }
              .isSuccess
      )
    } finally {
      setNetwork(enabled = true, firestoreA, firestoreB)
    }

    // A reaches the server first, then B: sending every field, B would put the old phone back
    firestoreA.awaitServerAnswers()
    firestoreB.awaitServerAnswers()

    val stored = onServer(firestoreA.collection("users").document(profile.uid))
    assertEquals("+41 78 000 00 00", stored.getString("phone"))
    assertEquals("Jamie Smith", stored.getString("name"))
    rejectionsA.assertReported(emptyList(), firestoreA)
    rejectionsB.assertReported(emptyList(), firestoreB)
  }
}
