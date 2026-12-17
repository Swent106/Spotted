// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.android.spotted.model.settings.AppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Runs on Android 12: there AppCompat keeps the language itself. From Android 13 it hands it to the
 * system through an open activity, which these tests don't have.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class LanguageRepositoryAppCompatTest {

  private val repository = LanguageRepositoryAppCompat()

  @After
  fun tearDown() {
    // AppCompat keeps the language for the whole process: the next test starts from the phone's
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
  }

  @Test
  fun language_neverPicked_isSystem() {
    assertEquals(AppLanguage.SYSTEM, repository.language)
  }

  @Test
  fun setLanguage_french_isTheLanguageInUse() {
    assertTrue(repository.setLanguage(AppLanguage.FRENCH).isSuccess)

    assertEquals(AppLanguage.FRENCH, repository.language)
    assertEquals("fr", AppCompatDelegate.getApplicationLocales().toLanguageTags())
  }

  @Test
  fun setLanguage_system_followsThePhoneAgain() {
    repository.setLanguage(AppLanguage.ENGLISH)

    assertTrue(repository.setLanguage(AppLanguage.SYSTEM).isSuccess)

    assertEquals(AppLanguage.SYSTEM, repository.language)
    assertTrue(AppCompatDelegate.getApplicationLocales().isEmpty)
  }
}
