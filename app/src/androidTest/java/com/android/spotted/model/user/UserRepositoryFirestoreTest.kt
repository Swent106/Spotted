// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.user

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.Location
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.cached
import com.android.spotted.utils.onServer
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UserRepositoryFirestoreTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var repository: UserRepositoryFirestore
  private val rejections = FakeWriteRejectionReporter()

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      repository = UserRepositoryFirestore(firestore, rejections)
      Tasks.await(auth.signInAnonymously())
    }
  }

  @After
  fun cleanUp() {
    auth.signOut()
  }

  @Test
  fun saveUser_andGetUserFromNewRepository_persistsAllProfileFields() = runTest {
    val profile =
        UserProfile(
            uid = currentUserId(),
            name = "Jamie",
            phone = "+41 79 123 45 67",
            email = "jamie@example.com",
            homeArea = "Lausanne",
            username = "jamie",
        )

    assertTrue(repository.saveUser(profile).isSuccess)

    val reopenedRepository = UserRepositoryFirestore(firestore)
    assertEquals(profile, reopenedRepository.getUser(profile.uid).getOrThrow())
  }

  @Test
  fun saveUser_withDefaultOptionalFields_persistsEmptyValues_butNeedsAUsername() = runTest {
    val profile =
        UserProfile(
            uid = currentUserId(),
            name = "Jamie",
            email = "jamie@example.com",
            username = "jamie",
        )

    assertTrue(repository.saveUser(profile).isSuccess)
    assertEquals(profile, repository.getUser(profile.uid).getOrThrow())
    // The rules refuse a profile without a username. An edit doesn't wait for the server, so the
    // refusal comes later, to the reporter, with the document it was about
    assertTrue(repository.saveUser(profile.copy(username = "")).isSuccess)
    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertEquals("users/${profile.uid}", rejections.reported.single().documentPath)
    assertEquals(profile, repository.getUser(profile.uid).getOrThrow())
  }

  @Test
  fun saveUser_firstSaveRefusedByTheRules_failsAndCreatesNoProfile() = runTest {
    // Sign-up waits for the server, so the form can say the profile wasn't saved
    val result = repository.saveUser(jamie().copy(username = ""))

    assertTrue(result.isFailure)
    rejections.assertReported(emptyList(), firestore)
    assertTrue(repository.getUser(currentUserId()).exceptionOrNull() is NoSuchElementException)
  }

  @Test
  fun saveUser_edit_savesEveryField() = runTest {
    // An edit merges the document's fields but createdAt: none may be left out
    repository.saveUser(jamie()).getOrThrow()
    val everythingChanged =
        jamie()
            .copy(
                name = "Alex Martin",
                phone = "+41 79 000 00 00",
                email = "alex@example.com",
                homeArea = "Geneva",
                homeLocation = Location(46.2044, 6.1432),
                alertRadiusKm = 10,
                username = "alex",
            )

    repository.saveUser(everythingChanged).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals(
        everythingChanged,
        UserRepositoryFirestore(firestore).getUser(currentUserId()).getOrThrow(),
    )
  }

  // #621: offline, editing the profile returns at once instead of waiting for the server

  @Test
  fun saveUser_offline_editOfTheProfile_returnsAtOnce_andKeepsCreatedAt() = runTest {
    repository.saveUser(jamie()).getOrThrow()
    val createdAt = checkNotNull(storedCreatedAt()) { "createdAt was not stored" }
    val edited = jamie().copy(name = "Alex", homeArea = "Lausanne")

    firestore.whileOffline {
      assertTrue(returnsWithoutWaitingForServer { repository.saveUser(edited) }.isSuccess)
      assertEquals("Alex", cached(profileDocument()).getString("name"))
    }

    // Merged without createdAt, so the rules (createdAtSetOnce) accept it and keep the stored one
    assertEquals(createdAt, storedCreatedAt())
    assertEquals(edited, repository.getUser(currentUserId()).getOrThrow())
    rejections.assertReported(emptyList(), firestore)
  }

  @Test
  fun saveUser_offline_withoutAProfileOnThePhone_failsAtOnceInsteadOfWaiting() = runTest {
    // The first save needs the server once (sign-up is online): offline it fails, and quickly
    val result = firestore.whileOffline {
      returnsWithoutWaitingForServer { repository.saveUser(jamie()) }
    }

    assertTrue(result.isFailure)
  }

  @Test
  fun getUser_whenProfileDoesNotExist_returnsFailure() = runTest {
    val result = repository.getUser(currentUserId())

    assertTrue(result.isFailure)
    assertTrue(result.exceptionOrNull() is NoSuchElementException)
  }

  @Test
  fun getUser_andSaveUser_forAnotherUid_areDenied() = runTest {
    val otherUid = "another-user"
    val profile =
        UserProfile(
            uid = otherUid,
            name = "Alex",
            email = "alex@example.com",
        )

    assertTrue(repository.saveUser(profile).isFailure)
    assertTrue(repository.getUser(otherUid).isFailure)
  }

  @Test
  fun observeUser_emitsTheProfile_thenEachChange() = runTest {
    val profile =
        UserProfile(
            uid = currentUserId(),
            name = "Jamie",
            username = "jamie",
            email = "jamie@example.com",
        )
    repository.saveUser(profile).getOrThrow()

    // Real time: the listener answers from the emulator, which virtual time doesn't wait for
    withContext(Dispatchers.IO) {
      withTimeout(TIMEOUT_MILLIS) {
        repository.observeUser(profile.uid).first { it.getOrNull() == profile }
      }
      val moved = profile.copy(alertRadiusKm = 10)
      withTimeout(TIMEOUT_MILLIS) {
        repository.observeUser(profile.uid).first {
          // The first emission can still be the old profile; the change follows it
          if (it.getOrNull() == profile) repository.saveUser(moved).getOrThrow()
          it.getOrNull() == moved
        }
      }
    }
  }

  @Test
  fun observeUser_forAnotherUid_emitsAFailure() = runTest {
    val result =
        withContext(Dispatchers.IO) {
          withTimeout(TIMEOUT_MILLIS) { repository.observeUser("another-user").first() }
        }

    assertTrue(result.isFailure)
  }

  @Test
  fun saveUser_firstSave_setsCreatedAtToTheServerTime() = runTest {
    val before = System.currentTimeMillis()

    repository.saveUser(jamie()).getOrThrow()

    val createdAt = checkNotNull(storedCreatedAt()) { "createdAt was not stored" }
    // The emulator's clock is this machine's: a minute of margin either way
    assertTrue(createdAt.toDate().time in (before - MINUTE_MILLIS)..(before + MINUTE_MILLIS))
  }

  @Test
  fun saveUser_again_keepsCreatedAt() = runTest {
    repository.saveUser(jamie()).getOrThrow()
    val createdAt = storedCreatedAt()

    repository.saveUser(jamie().copy(name = "Alex", alertRadiusKm = 10)).getOrThrow()

    assertNotNull(createdAt)
    assertEquals(createdAt, storedCreatedAt())
    assertEquals("Alex", repository.getUser(currentUserId()).getOrThrow().name)
  }

  @Test
  fun createProfileWithoutCreatedAt_isRefused() = runTest {
    val result = runCatching {
      withContext(Dispatchers.IO) { Tasks.await(profileDocument().set(jamieFields())) }
    }

    assertPermissionDenied(result.exceptionOrNull())
    assertTrue(repository.getUser(currentUserId()).exceptionOrNull() is NoSuchElementException)
  }

  @Test
  fun updateRemovingCreatedAt_isRefused() = runTest {
    repository.saveUser(jamie()).getOrThrow()
    val createdAt = storedCreatedAt()

    val result = runCatching {
      withContext(Dispatchers.IO) {
        Tasks.await(profileDocument().update("createdAt", FieldValue.delete()))
      }
    }

    assertPermissionDenied(result.exceptionOrNull())
    assertNotNull(createdAt)
    assertEquals(createdAt, storedCreatedAt())
  }

  // #678: the short name other users see, in publicProfiles/{uid}

  @Test
  fun saveUser_firstSave_writesOnlyTheShortNameInThePublicProfile() = runTest {
    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()

    assertEquals(mapOf("shortName" to "Jamie D."), onServer(publicProfileDocument()).data)
  }

  @Test
  fun saveUser_rename_updatesThePublicProfile() = runTest {
    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()

    repository.saveUser(jamie().copy(name = "Alex Martin")).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals(mapOf("shortName" to "Alex M."), onServer(publicProfileDocument()).data)
  }

  @Test
  fun saveUser_renameToANameWithoutShortName_deletesThePublicProfile() = runTest {
    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()

    repository.saveUser(jamie().copy(name = "jamie@example.com")).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertFalse(onServer(publicProfileDocument()).exists())
    assertEquals("jamie@example.com", repository.getUser(currentUserId()).getOrThrow().name)
  }

  @Test
  fun saveUser_editOfAProfileWithoutPublicProfile_createsIt() = runTest {
    // An account saved before #678
    repository.saveUser(jamie()).getOrThrow()
    withContext(Dispatchers.IO) { Tasks.await(publicProfileDocument().delete()) }

    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals("Jamie D.", onServer(publicProfileDocument()).getString("shortName"))
  }

  @Test
  fun saveUser_refusedEdit_leavesThePublicProfileAsItWas() = runTest {
    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()

    // No username: the rules refuse the profile, and the new short name must go with it
    repository.saveUser(jamie().copy(name = "Alex Martin", username = "")).getOrThrow()

    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertEquals("Jamie D.", onServer(publicProfileDocument()).getString("shortName"))
  }

  @Test
  fun saveUser_offlineRename_reachesThePublicProfileOnceOnline() = runTest {
    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()

    firestore.whileOffline {
      val renamed = jamie().copy(name = "Alex Martin")
      assertTrue(returnsWithoutWaitingForServer { repository.saveUser(renamed) }.isSuccess)
      assertEquals("Alex M.", cached(publicProfileDocument()).getString("shortName"))
    }

    rejections.assertReported(emptyList(), firestore)
    assertEquals("Alex M.", onServer(publicProfileDocument()).getString("shortName"))
  }

  @Test
  fun saveUser_editWithLoaded_renaming_updatesThePublicProfile() = runTest {
    val loaded = jamie().copy(name = "Jamie Dupont")
    repository.saveUser(loaded).getOrThrow()

    repository.saveUser(loaded.copy(name = "Alex Martin"), loaded).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals("Alex M.", onServer(publicProfileDocument()).getString("shortName"))
  }

  @Test
  fun saveUser_editWithLoaded_withoutRenaming_keepsTheRenameOfAnotherPhone() = runTest {
    val loaded = jamie().copy(name = "Jamie Dupont")
    repository.saveUser(loaded).getOrThrow()
    // Another phone renames the user after this one loaded the profile
    UserRepositoryFirestore(firestore).saveUser(loaded.copy(name = "Alex Martin"), loaded)

    // This phone only changes the radius: the name it has is stale and must not be sent
    repository.saveUser(loaded.copy(alertRadiusKm = 10), loaded).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals("Alex M.", onServer(publicProfileDocument()).getString("shortName"))
    assertEquals("Alex Martin", repository.getUser(currentUserId()).getOrThrow().name)
  }

  // An account saved before #678 has no public profile until its next save online

  @Test
  fun saveUser_editWithoutRenaming_createsAMissingPublicProfile() = runTest {
    val loaded = accountWithoutPublicProfile()

    repository.saveUser(loaded.copy(alertRadiusKm = 10), loaded).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals(mapOf("shortName" to "Jamie D."), onServer(publicProfileDocument()).data)
    assertEquals(10, repository.getUser(currentUserId()).getOrThrow().alertRadiusKm)
  }

  @Test
  fun saveUser_withoutAnyChange_createsAMissingPublicProfile() = runTest {
    val loaded = accountWithoutPublicProfile()

    repository.saveUser(loaded, loaded).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals(mapOf("shortName" to "Jamie D."), onServer(publicProfileDocument()).data)
    assertEquals(loaded, repository.getUser(currentUserId()).getOrThrow())
  }

  @Test
  fun saveUser_missingPublicProfile_isCreatedFromTheStoredName_notFromAnOldCopy() = runTest {
    val loaded = accountWithoutPublicProfile()
    // Renamed since by another phone, with a version of the app without short names
    withContext(Dispatchers.IO) { Tasks.await(profileDocument().update("name", "Alex Martin")) }

    repository.saveUser(loaded.copy(alertRadiusKm = 10), loaded).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals("Alex M.", onServer(publicProfileDocument()).getString("shortName"))
  }

  @Test
  fun saveUser_offlineEdit_returnsAtOnce_andTheNextOneOnlineCreatesThePublicProfile() = runTest {
    val loaded = accountWithoutPublicProfile()
    val moved = loaded.copy(alertRadiusKm = 10)

    firestore.whileOffline {
      assertTrue(returnsWithoutWaitingForServer { repository.saveUser(moved, loaded) }.isSuccess)
    }
    firestore.awaitServerAnswers()
    // Offline, the name on the phone may be old: it is not published
    assertFalse(onServer(publicProfileDocument()).exists())

    repository.saveUser(moved.copy(homeArea = "Geneva"), moved).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals("Jamie D.", onServer(publicProfileDocument()).getString("shortName"))
  }

  @Test
  fun saveUser_editWithoutRenaming_doesNotRewriteAnExistingPublicProfile() = runTest {
    val loaded = jamie().copy(name = "Jamie Dupont")
    repository.saveUser(loaded).getOrThrow()
    // Different from the name on purpose, so a rewrite would show
    withContext(Dispatchers.IO) {
      Tasks.await(publicProfileDocument().set(mapOf("shortName" to "Untouched")))
    }

    repository.saveUser(loaded.copy(alertRadiusKm = 10), loaded).getOrThrow()

    rejections.assertReported(emptyList(), firestore)
    assertEquals("Untouched", onServer(publicProfileDocument()).getString("shortName"))
  }

  @Test
  fun getShortName_isReadByAnotherUser_whoStillCannotReadTheProfile() = runTest {
    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()
    val jamieUid = currentUserId()
    auth.signOut()
    withContext(Dispatchers.IO) { Tasks.await(auth.signInAnonymously()) }
    assertTrue("the second user is the first one", currentUserId() != jamieUid)

    assertEquals("Jamie D.", repository.getShortName(jamieUid).getOrThrow())
    assertTrue(repository.getUser(jamieUid).isFailure)
  }

  @Test
  fun getShortName_ofAUserWithoutPublicProfile_isNullNotAFailure() = runTest {
    val result = repository.getShortName("nobody")

    assertTrue(result.isSuccess)
    assertNull(result.getOrThrow())
  }

  @Test
  fun getShortName_signedOut_returnsTheRefusalAsAFailure() = runTest {
    auth.signOut()

    assertPermissionDenied(repository.getShortName("someone").exceptionOrNull())
  }

  @Test
  fun deleteUser_deletesTheProfileAndItsShortName() = runTest {
    repository.saveUser(jamie().copy(name = "Jamie Dupont")).getOrThrow()

    repository.deleteUser(currentUserId()).getOrThrow()

    assertFalse(onServer(profileDocument()).exists())
    assertFalse(onServer(publicProfileDocument()).exists())
    assertNull(repository.getShortName(currentUserId()).getOrThrow())
  }

  /** Saves "Jamie Dupont" as before #678: a profile, but no public profile. */
  private suspend fun accountWithoutPublicProfile(): UserProfile {
    val user = jamie().copy(name = "Jamie Dupont")
    repository.saveUser(user).getOrThrow()
    withContext(Dispatchers.IO) { Tasks.await(publicProfileDocument().delete()) }
    return user
  }

  private fun jamie() =
      UserProfile(
          uid = currentUserId(),
          name = "Jamie",
          username = "jamie",
          email = "jamie@example.com",
      )

  /** A valid profile of the signed-in user, as stored, but without createdAt. */
  private fun jamieFields() =
      mapOf(
          "uid" to currentUserId(),
          "name" to "Jamie",
          "username" to "jamie",
          "phone" to "",
          "email" to "jamie@example.com",
          "homeArea" to "",
      )

  private fun profileDocument() = firestore.collection("users").document(currentUserId())

  private fun publicProfileDocument() =
      firestore.collection("publicProfiles").document(currentUserId())

  /** The createdAt stored in the signed-in user's profile document, read from the server. */
  private suspend fun storedCreatedAt(): Timestamp? {
    // Saves don't wait for the server any more: let it answer first
    firestore.awaitServerAnswers()
    return withContext(Dispatchers.IO) {
      Tasks.await(profileDocument().get(Source.SERVER)).getTimestamp("createdAt")
    }
  }

  private fun assertPermissionDenied(error: Throwable?) {
    val cause = if (error is ExecutionException) error.cause else error
    assertTrue(
        "expected PERMISSION_DENIED, was $error",
        (cause as? FirebaseFirestoreException)?.code ==
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
    )
  }

  private fun currentUserId(): String =
      requireNotNull(auth.currentUser) { "Test user was not authenticated" }.uid

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
    const val MINUTE_MILLIS = 60_000L
  }
}
