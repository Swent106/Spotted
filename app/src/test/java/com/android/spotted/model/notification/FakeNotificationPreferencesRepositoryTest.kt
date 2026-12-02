// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.notification

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FakeNotificationPreferencesRepositoryTest {
  private val quietNights =
      NotificationPreferences(
          lostPetNearHome = false,
          quietHours = QuietHours(startMinute = 22 * 60, endMinute = 7 * 60),
      )

  @Test
  fun getPreferences_neverSaved_returnsTheDefaults() = runTest {
    val result = FakeNotificationPreferencesRepository().getPreferences("alice")

    assertEquals(NotificationPreferences(), result.getOrThrow())
  }

  @Test
  fun savePreferences_thenGet_returnsWhatWasSaved_forThatUserOnly() = runTest {
    val repository = FakeNotificationPreferencesRepository()

    repository.savePreferences("alice", quietNights).getOrThrow()

    assertEquals(quietNights, repository.getPreferences("alice").getOrThrow())
    assertEquals(NotificationPreferences(), repository.getPreferences("bob").getOrThrow())
    assertEquals(1, repository.saveCalls)
  }

  @Test
  fun observePreferences_emitsTheDefaults_thenEachSave() = runTest {
    val repository = FakeNotificationPreferencesRepository()
    val emitted = mutableListOf<NotificationPreferences>()
    val job =
        launch(UnconfinedTestDispatcher(testScheduler)) {
          repository.observePreferences("alice").take(2).toList().forEach {
            emitted += it.getOrThrow()
          }
        }

    repository.savePreferences("alice", quietNights).getOrThrow()
    job.join()

    assertEquals(listOf(NotificationPreferences(), quietNights), emitted)
  }

  @Test
  fun everyCall_withAFailure_returnsIt_andSavesNothing_butCountsTheSaveAttempt() = runTest {
    val repository = FakeNotificationPreferencesRepository()
    val error = IllegalStateException("offline")
    repository.failure = error

    assertSame(error, repository.savePreferences("alice", quietNights).exceptionOrNull())
    assertSame(error, repository.getPreferences("alice").exceptionOrNull())
    assertSame(error, repository.observePreferences("alice").first().exceptionOrNull())
    assertEquals("a failed save is still an attempt", 1, repository.saveCalls)

    repository.failure = null
    assertEquals(NotificationPreferences(), repository.getPreferences("alice").getOrThrow())
  }
}
