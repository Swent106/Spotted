// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.blocked

import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeBlockRepository
import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.BlockedUser
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The "Blocked users" list and unblocking (#414, #415). */
@OptIn(ExperimentalCoroutinesApi::class)
class BlockedUsersViewModelTest {

  private lateinit var authRepository: FakeAuthRepository
  private lateinit var blockRepository: FakeBlockRepository
  private lateinit var uid: String

  private val helper = BlockContext(BlockedRole.HELPER, "Milo")

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    authRepository = FakeAuthRepository()
    blockRepository = FakeBlockRepository()
    uid = authRepository.signInWithGoogle("token").getOrThrow().uid
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun viewModel() = BlockedUsersViewModel(blockRepository, authRepository)

  private fun BlockedUsersViewModel.uids() = uiState.value.users.map { it.uid }

  @Test
  fun blockedUsers_areListedSorted_andFollowChanges() = runTest {
    blockRepository.block(uid, "sofia")
    blockRepository.block(uid, "marc")
    val viewModel = viewModel()

    assertEquals(listOf("marc", "sofia"), viewModel.uids())
    assertFalse(viewModel.uiState.value.isLoading)

    // Blocked from another screen: the list follows
    blockRepository.block(uid, "anna")
    assertEquals(listOf("anna", "marc", "sofia"), viewModel.uids())
  }

  @Test
  fun blockedUsers_sayWhoTheyWereWhenBlocked() = runTest {
    blockRepository.block(uid, "marc", helper)
    blockRepository.block(uid, "sofia") // Blocked before the context was saved
    val viewModel = viewModel()

    assertEquals(
        listOf(BlockedUser("marc", helper), BlockedUser("sofia", context = null)),
        viewModel.uiState.value.users,
    )
  }

  @Test
  fun nobodyBlocked_isEmpty() = runTest {
    val viewModel = viewModel()

    assertTrue(viewModel.uiState.value.isEmpty)
  }

  @Test
  fun unblock_asksFirst_thenRemovesThemFromTheList() = runTest {
    blockRepository.block(uid, "marc", helper)
    val viewModel = viewModel()
    val marc = viewModel.uiState.value.users.single()

    viewModel.requestUnblock(marc)
    // Nothing is unblocked until the user confirms
    assertEquals(marc, viewModel.uiState.value.confirmingUnblock)
    assertEquals(setOf("marc"), blockRepository.blockedBy(uid))

    viewModel.confirmUnblock()

    assertTrue(blockRepository.blockedBy(uid).isEmpty())
    assertTrue(viewModel.uiState.value.users.isEmpty())
    assertNull(viewModel.uiState.value.confirmingUnblock)
    assertNull(viewModel.uiState.value.unblockErrorMessage)
  }

  @Test
  fun cancelUnblock_keepsThem() = runTest {
    blockRepository.block(uid, "marc")
    val viewModel = viewModel()

    viewModel.requestUnblock(viewModel.uiState.value.users.single())
    viewModel.cancelUnblock()
    viewModel.confirmUnblock() // Nothing left to confirm

    assertNull(viewModel.uiState.value.confirmingUnblock)
    assertEquals(setOf("marc"), blockRepository.blockedBy(uid))
  }

  @Test
  fun requestUnblock_ofSomeoneNotInTheList_isIgnored() = runTest {
    val viewModel = viewModel()

    viewModel.requestUnblock(BlockedUser("stranger"))

    assertNull(viewModel.uiState.value.confirmingUnblock)
  }

  @Test
  fun unblockFails_showsAnError_andKeepsThem() = runTest {
    blockRepository.block(uid, "marc")
    val viewModel = viewModel()
    viewModel.requestUnblock(viewModel.uiState.value.users.single())
    blockRepository.failure = IOException("offline")

    viewModel.confirmUnblock()

    assertEquals(BlockedUsersViewModel.UNBLOCK_FAILED, viewModel.uiState.value.unblockErrorMessage)
    assertEquals(listOf("marc"), viewModel.uids())

    // Asking again clears the error
    viewModel.requestUnblock(viewModel.uiState.value.users.single())
    assertNull(viewModel.uiState.value.unblockErrorMessage)
  }

  @Test
  fun listCantBeRead_showsAnError_andIsNotEmpty() = runTest {
    blockRepository.failure = IOException("offline")
    val viewModel = viewModel()

    val state = viewModel.uiState.value
    assertEquals(BlockedUsersViewModel.LOAD_FAILED, state.loadErrorMessage)
    assertFalse(state.isLoading)
    // "Nobody blocked" would be wrong: the list is unknown
    assertFalse(state.isEmpty)
  }

  @Test
  fun signedOut_showsAnEmptyList_andCantUnblock() = runTest {
    blockRepository.block(uid, "marc")
    authRepository.signOut()
    val viewModel = viewModel()

    assertTrue(viewModel.uiState.value.isEmpty)
    viewModel.requestUnblock(BlockedUser("marc"))
    viewModel.confirmUnblock()
    assertEquals(setOf("marc"), blockRepository.blockedBy(uid))
  }
}
