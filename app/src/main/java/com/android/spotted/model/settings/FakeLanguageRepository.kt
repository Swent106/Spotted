// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.settings

/**
 * In-memory [LanguageRepository] for tests.
 *
 * @param initialLanguage the language in use when the test starts.
 */
class FakeLanguageRepository(initialLanguage: AppLanguage = AppLanguage.SYSTEM) :
    LanguageRepository {

  /** When set, [setLanguage] fails with it and changes nothing. */
  var failure: Throwable? = null

  /** How many times [setLanguage] was called. */
  var setLanguageCalls = 0
    private set

  override var language: AppLanguage = initialLanguage
    private set

  override fun setLanguage(language: AppLanguage): Result<Unit> {
    setLanguageCalls++
    failure?.let {
      return Result.failure(it)
    }
    this.language = language
    return Result.success(Unit)
  }
}
