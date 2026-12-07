// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.wallet

/**
 * The crypto wallet address each user may add to be tipped. Spotted only stores the address the
 * user typed: it never holds keys or money.
 *
 * Any signed-in user can read an address; only its owner can change or remove it (checked by the
 * Firestore rules).
 *
 * Contract shared by every implementation (Firestore and fakes):
 * - errors are returned as [Result.failure], never thrown to the caller;
 * - implementations are main-safe (blocking I/O runs off the main thread).
 */
interface WalletRepository {

  /** The wallet address of user [uid], or null when they haven't added one. */
  suspend fun getWalletAddress(uid: String): Result<String?>

  /**
   * Saves [address] as the wallet address of user [uid], or removes it when [address] is null.
   * Fails with [IllegalArgumentException] when [address] is not a valid wallet address (see
   * [isValidWalletAddress]).
   */
  suspend fun setWalletAddress(uid: String, address: String?): Result<Unit>
}
