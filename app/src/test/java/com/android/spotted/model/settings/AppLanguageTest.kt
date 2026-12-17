// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

  @Test
  fun fromTag_noTag_isSystem() {
    assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
  }

  @Test
  fun fromTag_knownLanguages() {
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
    assertEquals(AppLanguage.FRENCH, AppLanguage.fromTag("fr"))
  }

  @Test
  fun fromTag_ignoresTheRegion() {
    assertEquals(AppLanguage.FRENCH, AppLanguage.fromTag("fr-CH"))
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("EN-gb"))
  }

  @Test
  fun fromTag_languageTheAppDoesNotHave_isSystem() {
    assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("de"))
    assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
  }
}
