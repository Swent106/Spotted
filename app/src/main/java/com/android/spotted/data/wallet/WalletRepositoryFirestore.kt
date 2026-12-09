// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.wallet

import com.android.spotted.model.wallet.WalletRepository
import com.android.spotted.model.wallet.isValidWalletAddress
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * [WalletRepository] storing each address in `wallets/{uid}`, a document holding only `address`. It
 * is kept out of `users/{uid}`, which only its owner can read, so other users can read the address
 * without seeing the rest of the profile. A user without an address has no document.
 */
class WalletRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : WalletRepository {

  private val wallets
    get() = firestore.collection(WALLETS_COLLECTION)

  override suspend fun getWalletAddress(uid: String): Result<String?> = firestoreResult {
    wallets.document(uid).get().await().getString(ADDRESS)
  }

  override suspend fun setWalletAddress(uid: String, address: String?): Result<Unit> {
    if (address != null && !isValidWalletAddress(address)) {
      return Result.failure(IllegalArgumentException("Not a valid wallet address: $address"))
    }
    return firestoreResult {
      val document = wallets.document(uid)
      if (address == null) {
        document.delete().await()
      } else {
        document.set(mapOf(ADDRESS to address)).await()
      }
      Unit
    }
  }

  private suspend fun <T> firestoreResult(action: suspend () -> T): Result<T> =
      try {
        Result.success(withContext(Dispatchers.IO) { action() })
      } catch (exception: CancellationException) {
        throw exception
      } catch (exception: Exception) {
        Result.failure(exception)
      }

  private companion object {
    const val WALLETS_COLLECTION = "wallets"
    const val ADDRESS = "address"
  }
}
