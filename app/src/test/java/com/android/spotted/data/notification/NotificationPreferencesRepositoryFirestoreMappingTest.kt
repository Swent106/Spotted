// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.notification

import com.android.spotted.model.notification.NotificationPreferences
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Reading stored data the rules would refuse, which the emulator tests can't write: Firestore is
 * mocked to return a profile holding the given `notificationPrefs` map.
 */
class NotificationPreferencesRepositoryFirestoreMappingTest {

  private fun repositoryReturning(
      stored: Map<String, Any>
  ): NotificationPreferencesRepositoryFirestore {
    val snapshot = mock<DocumentSnapshot>()
    whenever(snapshot.exists()).thenReturn(true)
    whenever(snapshot.get("notificationPrefs")).thenReturn(stored)
    val document = mock<DocumentReference>()
    whenever(document.get()).thenReturn(Tasks.forResult(snapshot))
    val users = mock<CollectionReference>()
    whenever(users.document("alice")).thenReturn(document)
    val firestore = mock<FirebaseFirestore>()
    whenever(firestore.collection("users")).thenReturn(users)
    return NotificationPreferencesRepositoryFirestore(firestore)
  }

  @Test
  fun getPreferences_withInvalidStoredQuietHours_dropsThem_andKeepsTheSwitches() = runTest {
    val switches = mapOf("lostPetNearHome" to false, "thanksReceived" to false)
    val expected = NotificationPreferences(lostPetNearHome = false, thanksReceived = false)

    for ((reason, start, end) in
        listOf(Triple("equal bounds", 600L, 600L), Triple("end at 24:00", 1320L, 1440L))) {
      val stored = switches + mapOf("quietHoursStartMinute" to start, "quietHoursEndMinute" to end)

      val result = repositoryReturning(stored).getPreferences("alice")

      assertEquals(reason, expected, result.getOrThrow())
    }
  }
}
