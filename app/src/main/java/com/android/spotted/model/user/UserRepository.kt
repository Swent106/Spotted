// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.user

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface UserRepository {
  suspend fun getUser(uid: String): Result<UserProfile>

  /**
   * The profile of user [uid], then again after every change, like [getUser] each time. By default
   * it is read once: repositories that can follow changes override it.
   */
  fun observeUser(uid: String): Flow<Result<UserProfile>> = flow { emit(getUser(uid)) }

  /**
   * The short name of user [uid] that every signed-in user may see ([shortNameOf], e.g. "Marc D."),
   * or null when they have none (account deleted, or profile not saved since short names exist).
   * Nothing else of someone else's profile can be read. By default nobody has one.
   */
  suspend fun getShortName(uid: String): Result<String?> = Result.success(null)

  /**
   * Saves [user], and the short name others see with it (see [getShortName]). Pass [loaded], the
   * profile as it was loaded before the edit, to send only the fields that differ from it: an edit
   * made meanwhile on another phone to other fields is kept.
   */
  suspend fun saveUser(user: UserProfile, loaded: UserProfile? = null): Result<Unit>

  /**
   * Deletes the profile of user [uid] and their short name. Deleting a profile that doesn't exist
   * succeeds.
   */
  suspend fun deleteUser(uid: String): Result<Unit>
}
