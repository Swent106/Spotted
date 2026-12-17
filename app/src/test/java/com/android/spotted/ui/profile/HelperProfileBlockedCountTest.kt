// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.profile

import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeBlockRepository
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
import org.junit.Before
import org.junit.Test

/** The number on the "Blocked users" shortcut of the Helper profile (#415). */
@OptIn(ExperimentalCoroutinesApi::class)
class HelperProfileBlockedCountTest {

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

  @Test
  fun blockedCount_followsTheBlockList() = runTest {
    blockRepository.block(uid, "marc")
    val viewModel = viewModel()
    assertEquals(1, viewModel.uiState.value.blockedCount)

    blockRepository.block(uid, "sofia")
    assertEquals(2, viewModel.uiState.value.blockedCount)

    blockRepository.unblock(uid, "marc")
    assertEquals(1, viewModel.uiState.value.blockedCount)
  }

  @Test
  fun listCantBeRead_showsNoCount_profileStillLoads() = runTest {
    blockRepository.failure = IOException("offline")
    val viewModel = viewModel()

    // No number rather than a wrong "0"
    assertNull(viewModel.uiState.value.blockedCount)
    assertEquals("Rayen", viewModel.uiState.value.name)
    assertNull(viewModel.uiState.value.errorMessage)
  }

  @Test
  fun loadAgain_doesNotFollowTheListTwice() = runTest {
    val viewModel = viewModel()
    viewModel.load()

    blockRepository.block(uid, "marc")

    assertEquals(1, viewModel.uiState.value.blockedCount)
  }
}
