// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.wallet

/** "0x" then 40 hex characters: an Ethereum address, also used by Ethereum-compatible networks. */
private val WALLET_ADDRESS = Regex("^0x[0-9a-fA-F]{40}$")

/**
 * Whether [address] has the shape of a wallet address. Same check as the Firestore rules
 * (`wallets/{uid}`). The checksum (mixed case) is not verified: the wallet app does that before
 * sending anything.
 */
fun isValidWalletAddress(address: String): Boolean = WALLET_ADDRESS.matches(address)
