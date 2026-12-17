// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.settings

/** The app's language, kept by Android so it survives a restart. */
interface LanguageRepository {

  /** The language in use: [AppLanguage.SYSTEM] when the user never picked one. */
  val language: AppLanguage

  /**
   * Switches the app to [language] at once; the screens are drawn again in it. A failure if Android
   * refused it.
   */
  fun setLanguage(language: AppLanguage): Result<Unit>
}
