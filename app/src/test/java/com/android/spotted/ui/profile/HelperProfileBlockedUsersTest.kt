// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.profile

import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeBlockRepository
import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.BlockedUser
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The "Blocked users" list of the Helper profile, and unblocking (#414). */
@OptIn(ExperimentalCoroutinesApi::class)
class HelperProfileBlockedUsersTest {

  private lateinit var authRepository: FakeAuthRepository
  private lateinit var userRepository: FakeUserRepository
  private lateinit var blockRepository: FakeBlockRepository
  private lateinit var uid: String

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    authRepository = FakeAuthRepository()
    userRepository = FakeUserRepository()
    blockRepository = FakeBlockRepository()
    uid = authRepository.signInWithGoogle("token").getOrThrow().uid
    userRepository.saveUser(UserProfile(uid = uid, name = "Rayen", email = "rayen@example.com"))
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun viewModel() =
      HelperProfileViewModel(userRepository, authRepository, blockRepository = blockRepository)
          .apply { load() }

  private fun HelperProfileUiState.blockedUserIds() = blockedUsers.map { it.uid }

  @Test
  fun blockedUsers_areListedSorted_andFollowChanges() = runTest {
    blockRepository.block(uid, "sofia")
    blockRepository.block(uid, "marc")
    val viewModel = viewModel()

    assertEquals(listOf("marc", "sofia"), viewModel.uiState.value.blockedUserIds())

    // Blocked from another screen: the list follows
    blockRepository.block(uid, "anna")
    assertEquals(listOf("anna", "marc", "sofia"), viewModel.uiState.value.blockedUserIds())
  }

  @Test
  fun blockedUsers_sayWhoTheyWereWhenBlocked() = runTest {
    val helper = BlockContext(BlockedRole.HELPER, "Milo")
    blockRepository.block(uid, "marc", helper)
    blockRepository.block(uid, "sofia") // Blocked before the context was saved
    val viewModel = viewModel()

    assertEquals(
        listOf(BlockedUser("marc", helper), BlockedUser("sofia", context = null)),
        viewModel.uiState.value.blockedUsers,
    )
  }

  @Test
  fun unblock_removesThemFromTheList() = runTest {
    blockRepository.block(uid, "marc")
    val viewModel = viewModel()

    viewModel.unblock("marc")

    assertTrue(blockRepository.blockedBy(uid).isEmpty())
    assertTrue(viewModel.uiState.value.blockedUserIds().isEmpty())
    assertNull(viewModel.uiState.value.blockedErrorMessage)
  }

  @Test
  fun unblockFails_showsAnError_andKeepsThem() = runTest {
    blockRepository.block(uid, "marc")
    val viewModel = viewModel()
    blockRepository.failure = IOException("offline")

    viewModel.unblock("marc")

    assertEquals(
        HelperProfileViewModel.UNBLOCK_FAILED,
        viewModel.uiState.value.blockedErrorMessage,
    )
    assertEquals(listOf("marc"), viewModel.uiState.value.blockedUserIds())
  }

  @Test
  fun listCantBeRead_showsAnError_profileStillLoads() = runTest {
    blockRepository.failure = IOException("offline")
    val viewModel = viewModel()

    assertEquals(
        HelperProfileViewModel.BLOCKED_LOAD_FAILED,
        viewModel.uiState.value.blockedErrorMessage,
    )
    assertEquals("Rayen", viewModel.uiState.value.name)
    assertNull(viewModel.uiState.value.errorMessage)
  }

  @Test
  fun loadAgain_doesNotFollowTheListTwice() = runTest {
    val viewModel = viewModel()
    viewModel.load()

    blockRepository.block(uid, "marc")

    assertEquals(listOf("marc"), viewModel.uiState.value.blockedUserIds())
  }
}
