// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory [SettingsRepository] for tests.
 *
 * @param initialThemeMode the theme already saved when the test starts.
 */
class FakeSettingsRepository(initialThemeMode: ThemeMode = ThemeMode.SYSTEM) : SettingsRepository {

  private val savedThemeMode = MutableStateFlow(initialThemeMode)

  /** When set, [setThemeMode] fails with it and saves nothing. */
  var failure: Throwable? = null

  override val themeMode: StateFlow<ThemeMode> = savedThemeMode.asStateFlow()

  override suspend fun setThemeMode(mode: ThemeMode): Result<Unit> {
    failure?.let {
      return Result.failure(it)
    }
    savedThemeMode.value = mode
    return Result.success(Unit)
  }
}
