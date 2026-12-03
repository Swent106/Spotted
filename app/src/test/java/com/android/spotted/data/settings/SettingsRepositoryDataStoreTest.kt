// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.android.spotted.model.settings.ThemeMode
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryDataStoreTest {

  @get:Rule val folder = TemporaryFolder()

  private val file by lazy { File(folder.root, "settings.preferences_pb") }

  /** Scopes of the DataStores opened by the test, closed at the end. */
  private val openScopes = mutableListOf<Job>()

  /**
   * A DataStore on [file], like [settingsDataStore] in the app, and the job of its scope. Cancel
   * the job before opening another on the same file: DataStore refuses two at once.
   */
  private fun openDataStore(): Pair<DataStore<Preferences>, Job> {
    val job = Job()
    openScopes += job
    val dataStore =
        PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
    return dataStore to job
  }

  /** The repository runs its writes on the test scheduler, not on [Dispatchers.IO]. */
  private fun TestScope.repositoryOn(dataStore: DataStore<Preferences>) =
      SettingsRepositoryDataStore(dataStore, ioDispatcher = StandardTestDispatcher(testScheduler))

  @After fun tearDown() = runTest { openScopes.forEach { it.cancelAndJoin() } }

  // ===================== Default =====================

  @Test
  fun themeMode_whenNothingWasSaved_isSystem() = runTest {
    val (dataStore, _) = openDataStore()

    assertEquals(ThemeMode.SYSTEM, repositoryOn(dataStore).themeMode.first())
  }

  @Test
  fun themeMode_whenTheSavedValueIsUnknown_isSystem() = runTest {
    val (dataStore, _) = openDataStore()
    dataStore.edit { it[SettingsRepositoryDataStore.THEME_MODE] = "PURPLE" }

    assertEquals(ThemeMode.SYSTEM, repositoryOn(dataStore).themeMode.first())
  }

  // ===================== Save and read back =====================

  @Test
  fun setThemeMode_eachTheme_isReadBack() = runTest {
    val (dataStore, _) = openDataStore()
    val repository = repositoryOn(dataStore)

    // SYSTEM is the default, so it comes last: every step changes the saved value
    for (mode in listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM)) {
      assertTrue(repository.setThemeMode(mode).isSuccess)
      assertEquals(mode, repository.themeMode.first())
    }
  }

  @Test
  fun setThemeMode_isStillThereAfterARestart() = runTest {
    val (firstDataStore, firstScope) = openDataStore()
    repositoryOn(firstDataStore).setThemeMode(ThemeMode.DARK)
    // The app is closed: its DataStore goes away
    firstScope.cancelAndJoin()

    val (reopened, _) = openDataStore()

    assertEquals(ThemeMode.DARK, repositoryOn(reopened).themeMode.first())
  }

  // ===================== Live updates =====================

  @Test
  fun themeMode_whileCollected_emitsEachNewThemeOnce() = runTest {
    val (dataStore, _) = openDataStore()
    val repository = repositoryOn(dataStore)
    val received = Channel<ThemeMode>(Channel.UNLIMITED)
    backgroundScope.launch { repository.themeMode.collect { received.send(it) } }
    assertEquals(ThemeMode.SYSTEM, received.receive())

    // Still SYSTEM once mapped: the collector must not get it a second time
    dataStore.edit { it[SettingsRepositoryDataStore.THEME_MODE] = "PURPLE" }
    repository.setThemeMode(ThemeMode.DARK)

    assertEquals(ThemeMode.DARK, received.receive())
  }

  // ===================== Failures =====================

  @Test
  fun themeMode_whenTheFileIsCorrupted_isSystem() = runTest {
    // Not a valid preferences file: DataStore fails with a CorruptionException (an IOException)
    file.writeBytes(byteArrayOf(-1, -1, -1, -1))
    val (dataStore, _) = openDataStore()

    assertEquals(ThemeMode.SYSTEM, repositoryOn(dataStore).themeMode.first())
  }

  @Test
  fun themeMode_whenReadingThrowsIOException_isSystem() = runTest {
    val repository = repositoryOn(FailingDataStore(IOException("unreadable")))

    assertEquals(ThemeMode.SYSTEM, repository.themeMode.first())
  }

  @Test
  fun themeMode_whenReadingThrowsAnotherError_rethrowsIt() = runTest {
    val repository = repositoryOn(FailingDataStore(IllegalStateException("bug")))

    val thrown = runCatching { repository.themeMode.first() }.exceptionOrNull()

    assertTrue(thrown is IllegalStateException)
    assertEquals("bug", thrown?.message)
  }

  @Test
  fun setThemeMode_whenTheFileCannotBeWritten_returnsTheFailure() = runTest {
    val error = IOException("disk full")

    val result = repositoryOn(FailingDataStore(error)).setThemeMode(ThemeMode.LIGHT)

    assertSame(error, result.exceptionOrNull())
  }

  @Test
  fun setThemeMode_whenDataStoreThrowsCancellation_rethrowsIt() = runTest {
    val repository = repositoryOn(FailingDataStore(CancellationException("left the screen")))

    val thrown = runCatching { repository.setThemeMode(ThemeMode.LIGHT) }.exceptionOrNull()

    assertTrue(thrown is CancellationException)
    assertEquals("left the screen", thrown?.message)
  }

  /** DataStore whose reads and writes all fail with [error]. */
  private class FailingDataStore(private val error: Throwable) : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow { throw error }

    override suspend fun updateData(
        transform: suspend (t: Preferences) -> Preferences
    ): Preferences = throw error
  }
}
