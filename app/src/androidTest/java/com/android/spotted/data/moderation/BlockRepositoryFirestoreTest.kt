// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.moderation

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.model.fakes.FakeWriteRejectionReporter
import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.BlockedUser
import com.android.spotted.model.sync.WriteRejectionReason
import com.android.spotted.utils.assertReported
import com.android.spotted.utils.awaitServerAnswers
import com.android.spotted.utils.returnsWithoutWaitingForServer
import com.android.spotted.utils.whileOffline
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** [BlockRepositoryFirestore] against the Firestore emulator, with its security rules. */
@RunWith(AndroidJUnit4::class)
class BlockRepositoryFirestoreTest {
  private lateinit var auth: FirebaseAuth
  private lateinit var firestore: FirebaseFirestore
  private lateinit var repository: BlockRepositoryFirestore
  private val rejections = FakeWriteRejectionReporter()
  private lateinit var me: String
  private val spammer = "spammer-${UUID.randomUUID()}"
  private val troll = "troll-${UUID.randomUUID()}"

  @Before
  fun setUp() = runTest {
    withContext(Dispatchers.IO) {
      auth = FirebaseAuth.getInstance()
      firestore = FirebaseFirestore.getInstance()
      repository = BlockRepositoryFirestore(firestore, rejections)
      me = Tasks.await(auth.signInAnonymously()).user!!.uid
    }
  }

  @After
  fun cleanUp() = runTest {
    repository.unblock(me, spammer)
    repository.unblock(me, troll)
    // Writes waiting when the user signs out would never be sent
    firestore.awaitServerAnswers()
    withContext(Dispatchers.IO) { auth.signOut() }
  }

  private suspend fun blocked() = repository.observeBlocked(me).first().getOrThrow()

  @Test
  fun block_addsToMyList_andUnblockRemoves() = runTest {
    assertTrue(repository.block(me, spammer).isSuccess)
    assertTrue(repository.block(me, troll).isSuccess)
    assertEquals(setOf(spammer, troll), blocked())

    assertTrue(repository.unblock(me, spammer).isSuccess)
    assertEquals(setOf(troll), blocked())
  }

  @Test
  fun blockingTwice_andUnblockingSomeoneNotBlocked_succeed() = runTest {
    assertTrue(repository.block(me, spammer).isSuccess)
    assertTrue(repository.block(me, spammer).isSuccess)
    assertTrue(repository.unblock(me, troll).isSuccess)

    assertEquals(setOf(spammer), blocked())
  }

  @Test
  fun block_withAContext_readsItBack_andWithoutOneHasNone() = runTest {
    val helper = BlockContext(BlockedRole.HELPER, "Milo")

    assertTrue(repository.block(me, spammer, helper).isSuccess)
    assertTrue(repository.block(me, troll).isSuccess)

    val users = repository.observeBlockedUsers(me).first().getOrThrow()
    assertEquals(
        setOf(BlockedUser(spammer, helper), BlockedUser(troll, context = null)),
        users.toSet(),
    )
    // The rules accept both
    rejections.assertReported(emptyList(), firestore)
  }

  @Test
  fun block_cutsALongPetName_andSavesNoContextForAnEmptyOne() = runTest {
    val longName = "M".repeat(BlockContext.MAX_PET_NAME_LENGTH + 20)

    assertTrue(repository.block(me, spammer, BlockContext(BlockedRole.OWNER, longName)).isSuccess)
    assertTrue(repository.block(me, troll, BlockContext(BlockedRole.HELPER, "  ")).isSuccess)

    val users = repository.observeBlockedUsers(me).first().getOrThrow().associateBy { it.uid }
    assertEquals(
        BlockContext(BlockedRole.OWNER, "M".repeat(BlockContext.MAX_PET_NAME_LENGTH)),
        users.getValue(spammer).context,
    )
    assertNull(users.getValue(troll).context)
    rejections.assertReported(emptyList(), firestore)
  }

  @Test fun emptyList_isEmpty() = runTest { assertEquals(emptySet<String>(), blocked()) }

  @Test
  fun blockingMyself_fails() = runTest {
    val result = repository.block(me, me)

    assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    assertEquals(emptySet<String>(), blocked())
  }

  @Test
  fun someoneElsesList_canBeNeitherReadNorChanged() = runTest {
    val other = "other-${UUID.randomUUID()}"

    assertTrue(repository.observeBlocked(other).first().isFailure)
    // Writes are refused later, each reported once
    assertTrue(repository.block(other, spammer).isSuccess)
    rejections.assertReported(listOf(WriteRejectionReason.PERMISSION_DENIED), firestore)
    assertTrue(repository.unblock(other, spammer).isSuccess)
    rejections.assertReported(
        listOf(WriteRejectionReason.PERMISSION_DENIED, WriteRejectionReason.PERMISSION_DENIED),
        firestore,
    )
  }

  @Test
  fun blockAndUnblock_offline_returnAtOnce_andTheListFollowsFromTheCache() = runTest {
    firestore.whileOffline {
      assertTrue(returnsWithoutWaitingForServer { repository.block(me, spammer) }.isSuccess)
      assertEquals(setOf(spammer), blocked())
      assertTrue(returnsWithoutWaitingForServer { repository.unblock(me, spammer) }.isSuccess)
      assertEquals(emptySet<String>(), blocked())
    }

    rejections.assertReported(emptyList(), firestore)
  }
}
