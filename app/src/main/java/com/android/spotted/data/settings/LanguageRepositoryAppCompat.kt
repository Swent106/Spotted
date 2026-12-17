// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.android.spotted.model.settings.AppLanguage
import com.android.spotted.model.settings.LanguageRepository

/**
 * [LanguageRepository] backed by AppCompat's per-app language. Android keeps the choice after a
 * restart (`autoStoreLocales` in the manifest), and shows it in the phone's app settings too.
 *
 * Must be called on the main thread: setting a language redraws the open screens.
 */
class LanguageRepositoryAppCompat : LanguageRepository {

  override val language: AppLanguage
    get() = AppLanguage.fromTag(AppCompatDelegate.getApplicationLocales()[0]?.toLanguageTag())

  override fun setLanguage(language: AppLanguage): Result<Unit> = runCatching {
    val locales =
        language.tag?.let { LocaleListCompat.forLanguageTags(it) }
            ?: LocaleListCompat.getEmptyLocaleList()
    AppCompatDelegate.setApplicationLocales(locales)
  }
}
