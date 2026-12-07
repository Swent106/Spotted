// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.fakes

import com.android.spotted.model.wallet.WalletRepository
import com.android.spotted.model.wallet.isValidWalletAddress

/**
 * In-memory [WalletRepository] for ViewModel tests.
 * - Like the real one, an invalid address fails with [IllegalArgumentException] and null removes
 *   the address.
 * - [failure]: set it to make every call fail with it.
 * - [saveFailure]: set it to make only [setWalletAddress] fail with it.
 */
class FakeWalletRepository(initial: Map<String, String> = emptyMap()) : WalletRepository {
  private val addresses = initial.toMutableMap()

  var failure: Throwable? = null
  var saveFailure: Throwable? = null

  override suspend fun getWalletAddress(uid: String): Result<String?> {
    failure?.let {
      return Result.failure(it)
    }
    return Result.success(addresses[uid])
  }

  override suspend fun setWalletAddress(uid: String, address: String?): Result<Unit> {
    (failure ?: saveFailure)?.let {
      return Result.failure(it)
    }
    if (address == null) {
      addresses.remove(uid)
    } else {
      if (!isValidWalletAddress(address)) {
        return Result.failure(IllegalArgumentException("Not a valid wallet address: $address"))
      }
      addresses[uid] = address
    }
    return Result.success(Unit)
  }
}
