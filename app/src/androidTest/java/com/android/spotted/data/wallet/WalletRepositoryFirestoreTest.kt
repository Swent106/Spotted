// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.wallet

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** [WalletRepositoryFirestore] against the Firestore emulator, with its security rules. */
@RunWith(AndroidJUnit4::class)
class WalletRepositoryFirestoreTest {
  private lateinit var firestore: FirebaseFirestore
  private lateinit var auth: FirebaseAuth
  private lateinit var repository: WalletRepositoryFirestore
  private lateinit var me: String

  @Before
  fun setUp() = runBlocking {
    firestore = FirebaseFirestore.getInstance()
    auth = FirebaseAuth.getInstance()
    repository = WalletRepositoryFirestore(firestore)
    me = auth.signInAnonymously().await().user!!.uid
  }

  @After
  fun tearDown() = runBlocking {
    runCatching { repository.setWalletAddress(me, null) }
    auth.signOut()
  }

  @Test
  fun getWalletAddress_withoutAddress_returnsNull() = runBlocking {
    assertNull(repository.getWalletAddress(me).getOrThrow())
  }

  @Test
  fun setWalletAddress_isReadBack_andCanBeReplaced() = runBlocking {
    repository.setWalletAddress(me, ADDRESS).getOrThrow()
    assertEquals(ADDRESS, repository.getWalletAddress(me).getOrThrow())

    val newAddress = "0x" + "b".repeat(40)
    repository.setWalletAddress(me, newAddress).getOrThrow()
    assertEquals(newAddress, repository.getWalletAddress(me).getOrThrow())
  }

  @Test
  fun setWalletAddress_null_removesTheAddress() = runBlocking {
    repository.setWalletAddress(me, ADDRESS).getOrThrow()

    repository.setWalletAddress(me, null).getOrThrow()

    assertNull(repository.getWalletAddress(me).getOrThrow())
  }

  @Test
  fun setWalletAddress_invalidAddress_failsWithoutWriting() = runBlocking {
    val result = repository.setWalletAddress(me, "0x1234")

    assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    assertNull(repository.getWalletAddress(me).getOrThrow())
  }

  @Test
  fun setWalletAddress_forSomeoneElse_isDeniedByTheRules() = runBlocking {
    val result = repository.setWalletAddress("someone-else", ADDRESS)

    val error = result.exceptionOrNull()
    assertTrue("expected a permission error, got $error", error is FirebaseFirestoreException)
    assertEquals(
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        (error as FirebaseFirestoreException).code,
    )
  }

  @Test
  fun getWalletAddress_ofAnotherUser_isReadable() = runBlocking {
    val owner = me
    repository.setWalletAddress(owner, ADDRESS).getOrThrow()

    // Another signed-in user reads it. An anonymous account can't sign back in, so the owner's
    // address (under a random uid) stays in the emulator, which the end-to-end tests clear.
    auth.signOut()
    me = auth.signInAnonymously().await().user!!.uid

    assertEquals(ADDRESS, repository.getWalletAddress(owner).getOrThrow())
  }

  private companion object {
    const val ADDRESS = "0x52908400098527886E0F7030069857D2E4169EE7"
  }
}
