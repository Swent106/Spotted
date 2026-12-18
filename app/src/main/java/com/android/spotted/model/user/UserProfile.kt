// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.user

import com.android.spotted.model.Location

/**
 * A user's profile.
 *
 * @property username the name the user chose to be shown as, without the "@"; empty in profiles
 *   saved before it was asked for.
 * @property homeLocation the home pin placed on the map, or null if none was placed; lost pets are
 *   searched around it.
 * @property alertRadiusKm how far from home, in kilometres, lost pets are shown.
 *
 * A new field must also be added to `FakeUserRepository.merged`, which lists them by hand.
 */
data class UserProfile(
    val uid: String,
    val name: String,
    val phone: String = "",
    val email: String,
    val homeArea: String = "",
    val homeLocation: Location? = null,
    val alertRadiusKm: Int = DEFAULT_ALERT_RADIUS_KM,
    val username: String = "",
) {
  companion object {
    const val DEFAULT_ALERT_RADIUS_KM = 3
    /** Same limit as the Firestore rules. */
    const val MAX_USERNAME_LENGTH = 30
    /** Same limit as the Firestore rules. */
    const val MAX_NAME_LENGTH = 100
    /** Same limit as the Firestore rules. */
    const val MAX_HOME_AREA_LENGTH = 120
    /** Same limit as the Firestore rules, on the profile and on the pet tags it is copied to. */
    const val MAX_PHONE_LENGTH = 32
    /** Same limit as the Firestore rules, on the public profile. */
    const val MAX_SHORT_NAME_LENGTH = 34
  }
}

/** Any whitespace, the non-breaking space included. */
private val WHITESPACE = Regex("""[\s\p{Z}]+""")

/** Longest first name in a short name: the limit without " ", an initial (2 chars at most), ".". */
private const val MAX_SHORT_FIRST_NAME_LENGTH = UserProfile.MAX_SHORT_NAME_LENGTH - 4

/**
 * The short name other users may see for someone called [name]: the first name and the initial of
 * the last word, e.g. "Marc D." for "Marc Dupont", or "Marc" alone.
 *
 * Null when [name] has no usable first name: it is blank, or it looks like an email or a phone
 * number, which must never be shown to others.
 */
fun shortNameOf(name: String): String? {
  if ('@' in name) return null
  val words = name.split(WHITESPACE).filter { it.isNotEmpty() }
  val firstName = words.firstOrNull()?.takeIf { word -> word.any(Char::isLetter) } ?: return null
  val shown = firstName.take(MAX_SHORT_FIRST_NAME_LENGTH).dropLastWhile(Char::isHighSurrogate)
  val initial = words.drop(1).lastOrNull()?.let(::initialOf)
  return if (initial == null) shown else "$shown $initial."
}

/** The first letter of [word] in upper case, or null when it has none. */
private fun initialOf(word: String): String? =
    word
        .codePoints()
        .filter(Character::isLetter)
        .findFirst()
        .takeIf { it.isPresent }
        ?.let { String(Character.toChars(Character.toTitleCase(it.asInt))) }
