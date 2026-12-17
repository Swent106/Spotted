// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.blocked

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.R
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.moderation.BlockContext
import com.android.spotted.model.moderation.BlockRepository
import com.android.spotted.model.moderation.BlockedRole
import com.android.spotted.model.moderation.BlockedUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The "Blocked users" screen (#415): [BlockedUsersContent] with hand-built states, and the real
 * [BlockedUsersViewModel] on an in-memory block list to unblock from the list.
 */
@RunWith(AndroidJUnit4::class)
class BlockedUsersScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val context = ApplicationProvider.getApplicationContext<Context>()

  private val helper = BlockedUser("marc", BlockContext(BlockedRole.HELPER, "Milo"))
  private val owner = BlockedUser("sofia", BlockContext(BlockedRole.OWNER, "Luna"))
  private val unknown = BlockedUser("anna")

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  private fun click(tag: String) {
    node(tag).performClick()
    composeTestRule.waitForIdle()
  }

  private fun setContent(state: BlockedUsersUiState, onUnblock: (BlockedUser) -> Unit = {}) {
    composeTestRule.setContent { BlockedUsersContent(state = state, onUnblock = onUnblock) }
  }

  private fun assertRowSays(uid: String, text: String) {
    composeTestRule
        .onNode(hasText(text) and hasAnyAncestor(hasTestTag(BlockedUsersTestTags.row(uid))))
        .assertIsDisplayed()
  }

  // ===================== Content =====================

  @Test
  fun rows_sayWhoEachUserWasWhenBlocked() {
    setContent(BlockedUsersUiState(users = listOf(unknown, helper, owner), isLoading = false))

    assertRowSays("marc", context.getString(R.string.blocked_users_helper, "Milo"))
    assertRowSays("sofia", context.getString(R.string.blocked_users_owner, "Luna"))
    assertRowSays("anna", context.getString(R.string.blocked_users_unknown))
  }

  @Test
  fun unblockButton_asksForThatUser() {
    val asked = mutableListOf<BlockedUser>()
    setContent(BlockedUsersUiState(users = listOf(helper, owner), isLoading = false)) {
      asked += it
    }

    click(BlockedUsersTestTags.unblock("sofia"))

    assertEquals(listOf(owner), asked)
  }

  @Test
  fun nobodyBlocked_showsTheEmptyCard() {
    setContent(BlockedUsersUiState(isLoading = false))

    node(BlockedUsersTestTags.EMPTY).assertIsDisplayed()
    node(BlockedUsersTestTags.LIST).assertDoesNotExist()
  }

  @Test
  fun loading_showsTheSpinnerOnly() {
    setContent(BlockedUsersUiState())

    node(BlockedUsersTestTags.LOADING).assertIsDisplayed()
    node(BlockedUsersTestTags.EMPTY).assertDoesNotExist()
  }

  @Test
  fun listCantBeRead_showsTheError_notTheEmptyCard() {
    setContent(
        BlockedUsersUiState(
            isLoading = false,
            loadErrorMessage = BlockedUsersViewModel.LOAD_FAILED,
        )
    )

    node(BlockedUsersTestTags.LOAD_ERROR).assertIsDisplayed()
    node(BlockedUsersTestTags.EMPTY).assertDoesNotExist()
  }

  @Test
  fun unblockFailed_showsTheErrorAboveTheList() {
    setContent(
        BlockedUsersUiState(
            users = listOf(helper),
            isLoading = false,
            unblockErrorMessage = BlockedUsersViewModel.UNBLOCK_FAILED,
        )
    )

    node(BlockedUsersTestTags.UNBLOCK_ERROR).assertIsDisplayed()
    node(BlockedUsersTestTags.row("marc")).assertIsDisplayed()
  }

  // ===================== Unblock from the list, real ViewModel =====================

  /** Signed in, with [helper] and [owner] blocked; returns the block list. */
  private fun showRealScreen(): InMemoryBlockRepository {
    val auth = FakeAuthRepository()
    val uid = runBlocking { auth.signInWithGoogle("token").getOrThrow().uid }
    val blocks = InMemoryBlockRepository(uid, listOf(helper, owner))
    val viewModel = BlockedUsersViewModel(blocks, auth)
    composeTestRule.setContent { BlockedUsersScreen(viewModel = viewModel) }
    composeTestRule.waitForIdle()
    return blocks
  }

  @Test
  fun unblock_confirmed_removesThemFromTheList() {
    val blocks = showRealScreen()

    click(BlockedUsersTestTags.unblock("marc"))
    node(BlockedUsersTestTags.CONFIRM_DIALOG).assertIsDisplayed()
    click(BlockedUsersTestTags.CONFIRM_UNBLOCK)

    assertEquals(listOf("sofia"), blocks.uids())
    node(BlockedUsersTestTags.row("marc")).assertDoesNotExist()
    node(BlockedUsersTestTags.row("sofia")).assertIsDisplayed()
    node(BlockedUsersTestTags.CONFIRM_DIALOG).assertDoesNotExist()
  }

  @Test
  fun unblock_cancelled_keepsThem() {
    val blocks = showRealScreen()

    click(BlockedUsersTestTags.unblock("marc"))
    click(BlockedUsersTestTags.CANCEL_UNBLOCK)

    assertEquals(listOf("marc", "sofia"), blocks.uids())
    node(BlockedUsersTestTags.row("marc")).assertIsDisplayed()
    node(BlockedUsersTestTags.CONFIRM_DIALOG).assertDoesNotExist()
  }

  /** A live block list for one user, in memory: the unit tests' fake isn't in androidTest. */
  private class InMemoryBlockRepository(private val owner: String, users: List<BlockedUser>) :
      BlockRepository {
    private val users = MutableStateFlow(users)

    fun uids() = users.value.map { it.uid }

    override fun observeBlockedUsers(userId: String): Flow<Result<List<BlockedUser>>> = users.map {
      Result.success(if (userId == owner) it else emptyList())
    }

    override suspend fun block(
        userId: String,
        blockedUserId: String,
        context: BlockContext?,
    ): Result<Unit> {
      users.value =
          users.value.filterNot { it.uid == blockedUserId } + BlockedUser(blockedUserId, context)
      return Result.success(Unit)
    }

    override suspend fun unblock(userId: String, blockedUserId: String): Result<Unit> {
      users.value = users.value.filterNot { it.uid == blockedUserId }
      return Result.success(Unit)
    }
  }
}
