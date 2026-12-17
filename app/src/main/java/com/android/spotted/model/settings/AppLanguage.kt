// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.settings

/**
 * The language the user picked in Settings.
 *
 * @property tag the IETF language tag Android uses for it, or null for [SYSTEM].
 */
enum class AppLanguage(val tag: String?) {
  /** Follows the phone's language, English when the app doesn't have it. The default. */
  SYSTEM(null),
  ENGLISH("en"),
  FRENCH("fr"),
  ;

  companion object {
    /**
     * The language of [tag] ("fr", "fr-CH"...), or [SYSTEM] when there is no tag or the app doesn't
     * have that language.
     */
    fun fromTag(tag: String?): AppLanguage {
      val language = tag?.substringBefore('-')?.lowercase() ?: return SYSTEM
      return entries.firstOrNull { it.tag == language } ?: SYSTEM
    }
  }
}
