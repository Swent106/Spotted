// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.sync

/**
 * [value] as the phone holds it, and whether the server has it yet.
 *
 * A wrapper, not a field of the models: the flag is about where the data is, not part of it, so it
 * can never be saved by mistake or seen as a change to send.
 *
 * @property syncPending true while a change to [value] made on this phone has not reached the
 *   server (offline, or just saved); false once the server has it.
 */
data class Synced<out T>(val value: T, val syncPending: Boolean = false)
