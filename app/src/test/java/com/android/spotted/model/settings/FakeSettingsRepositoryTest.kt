// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.settings

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeSettingsRepositoryTest {

  @Test
  fun themeMode_byDefault_isSystem() = runTest {
    assertEquals(ThemeMode.SYSTEM, FakeSettingsRepository().themeMode.first())
  }

  @Test
  fun themeMode_withAStartingTheme_isThatTheme() = runTest {
    assertEquals(ThemeMode.DARK, FakeSettingsRepository(ThemeMode.DARK).themeMode.first())
  }

  @Test
  fun setThemeMode_savesTheTheme() = runTest {
    val repository = FakeSettingsRepository()

    val result = repository.setThemeMode(ThemeMode.LIGHT)

    assertTrue(result.isSuccess)
    assertEquals(ThemeMode.LIGHT, repository.themeMode.first())
  }

  @Test
  fun setThemeMode_withAFailure_returnsItAndKeepsTheTheme() = runTest {
    val repository = FakeSettingsRepository(ThemeMode.DARK)
    val error = IllegalStateException("disk full")
    repository.failure = error

    val result = repository.setThemeMode(ThemeMode.LIGHT)

    assertSame(error, result.exceptionOrNull())
    assertEquals(ThemeMode.DARK, repository.themeMode.first())
  }

  @Test
  fun setThemeMode_afterTheFailureIsCleared_savesTheTheme() = runTest {
    val repository = FakeSettingsRepository(ThemeMode.DARK)
    repository.failure = IllegalStateException("disk full")
    repository.setThemeMode(ThemeMode.LIGHT)

    repository.failure = null
    val result = repository.setThemeMode(ThemeMode.LIGHT)

    assertTrue(result.isSuccess)
    assertEquals(ThemeMode.LIGHT, repository.themeMode.first())
  }
}
