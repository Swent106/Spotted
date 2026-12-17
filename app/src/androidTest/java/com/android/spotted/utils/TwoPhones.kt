// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.utils

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A second phone for the two-phone tests (#621): a second [FirebaseApp], with its own cache and its
 * own queue of writes. Made once for the whole run: Firebase refuses a second app with the same
 * name, and Firebase Auth keeps using a deleted one.
 */
val phoneB: FirebaseApp by lazy {
  FirebaseApp.initializeApp(
          ApplicationProvider.getApplicationContext<Context>(),
          FirebaseApp.getInstance().options,
          "phoneB",
      )
      .also { FirebaseEmulators.configure(it) }
}

/**
 * Creates a new account on phone A ([authA]) and signs phone B ([authB]) in to it too, as the same
 * user on two phones. Returns its uid. Undo it with [deleteAccountOnBothPhones].
 */
suspend fun signInOnBothPhones(authA: FirebaseAuth, authB: FirebaseAuth): String =
    withContext(Dispatchers.IO) {
      val email = "two-phones-${UUID.randomUUID()}@example.com"
      val password = "password-${UUID.randomUUID()}"
      val uid = Tasks.await(authA.createUserWithEmailAndPassword(email, password)).user!!.uid
      Tasks.await(authB.signInWithEmailAndPassword(email, password))
      uid
    }

/** Signs phone B out and deletes the account [signInOnBothPhones] created, if it was. */
suspend fun deleteAccountOnBothPhones(authA: FirebaseAuth, authB: FirebaseAuth) =
    withContext(Dispatchers.IO) {
      authB.signOut()
      authA.currentUser?.let { Tasks.await(it.delete()) }
    }

/** Turns the network of every phone in [phones] on or off. */
suspend fun setNetwork(enabled: Boolean, vararg phones: FirebaseFirestore) =
    withContext(Dispatchers.IO) {
      phones.forEach { Tasks.await(if (enabled) it.enableNetwork() else it.disableNetwork()) }
    }
