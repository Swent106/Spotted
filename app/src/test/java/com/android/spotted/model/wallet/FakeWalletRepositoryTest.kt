// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.wallet

import com.android.spotted.model.fakes.FakeWalletRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeWalletRepositoryTest {
  private val repository = FakeWalletRepository()

  @Test
  fun getWalletAddress_noAddress_returnsNull() = runTest {
    assertNull(repository.getWalletAddress("alice").getOrThrow())
  }

  @Test
  fun setWalletAddress_validAddress_isReadBack() = runTest {
    repository.setWalletAddress("alice", ADDRESS).getOrThrow()

    assertEquals(ADDRESS, repository.getWalletAddress("alice").getOrThrow())
    assertNull(repository.getWalletAddress("bob").getOrThrow())
  }

  @Test
  fun setWalletAddress_null_removesTheAddress() = runTest {
    repository.setWalletAddress("alice", ADDRESS).getOrThrow()

    repository.setWalletAddress("alice", null).getOrThrow()

    assertNull(repository.getWalletAddress("alice").getOrThrow())
  }

  @Test
  fun setWalletAddress_invalidAddress_failsAndKeepsTheOldOne() = runTest {
    repository.setWalletAddress("alice", ADDRESS).getOrThrow()

    val result = repository.setWalletAddress("alice", "0x123")

    assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    assertEquals(ADDRESS, repository.getWalletAddress("alice").getOrThrow())
  }

  @Test
  fun failure_makesEveryCallFail() = runTest {
    val error = RuntimeException("offline")
    repository.failure = error

    assertSame(error, repository.getWalletAddress("alice").exceptionOrNull())
    assertSame(error, repository.setWalletAddress("alice", ADDRESS).exceptionOrNull())
  }

  @Test
  fun isValidWalletAddress_checksTheShape() {
    assertTrue(isValidWalletAddress(ADDRESS))
    assertTrue(isValidWalletAddress("0x" + "a".repeat(40)))
    listOf(
            "",
            "52908400098527886E0F7030069857D2E4169EE7",
            "0x5290840009852788",
            "0x" + "a".repeat(41),
            "0x" + "g".repeat(40),
            " $ADDRESS",
        )
        .forEach { assertTrue("$it should be invalid", !isValidWalletAddress(it)) }
  }

  private companion object {
    const val ADDRESS = "0x52908400098527886E0F7030069857D2E4169EE7"
  }
}
