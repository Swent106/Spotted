// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.spotted.model.settings.SettingsRepository
import com.android.spotted.model.settings.ThemeMode
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * [SettingsRepository] that keeps the preferences in a Preferences [DataStore] on the device.
 *
 * @param dataStore in the app, [settingsDataStore]: there must be only one per file.
 * @param ioDispatcher where the writes run.
 */
class SettingsRepositoryDataStore(
    private val dataStore: DataStore<Preferences>,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SettingsRepository {

  // A file that can't be read counts as "nothing saved"; other errors, cancellation included,
  // are not hidden
  override val themeMode: Flow<ThemeMode> =
      dataStore.data
          .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
          .map { preferences -> preferences[THEME_MODE].toThemeMode() }
          .distinctUntilChanged()

  override suspend fun setThemeMode(mode: ThemeMode): Result<Unit> =
      withContext(ioDispatcher) {
        try {
          dataStore.edit { it[THEME_MODE] = mode.name }
          Result.success(Unit)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Result.failure(e)
        }
      }

  /** The saved theme; [ThemeMode.SYSTEM] if none was saved or the value is unknown. */
  private fun String?.toThemeMode(): ThemeMode =
      ThemeMode.entries.firstOrNull { it.name == this } ?: ThemeMode.SYSTEM

  internal companion object {
    /** The theme, saved as the [ThemeMode] name. */
    val THEME_MODE = stringPreferencesKey("theme_mode")
  }
}
