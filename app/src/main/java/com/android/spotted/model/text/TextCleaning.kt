// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.text

import java.text.BreakIterator
import java.text.Normalizer

/**
 * [value] as the forms check and save it, so a name can't look empty or be something else than it
 * looks:
 * - normalized to NFC, so "é" typed in two ways is saved the same;
 * - without control and format characters (zero-width spaces, BOM, right-to-left overrides...) nor
 *   the Hangul fillers, which show as nothing. The zero-width joiner is kept between two
 *   characters, where it joins an emoji ("👩‍👧"), and dropped anywhere else;
 * - one-line ([singleLine]): line breaks and tabs become a space and several spaces become one.
 *   Otherwise (a note) line breaks are kept, as "\n";
 * - trimmed.
 *
 * Empty (so [String.isBlank]) when nothing visible is left.
 */
fun cleanText(value: String, singleLine: Boolean): String {
  val codePoints = mutableListOf<Int>()
  Normalizer.normalize(value, Normalizer.Form.NFC).codePoints().forEach { codePoint ->
    when {
      codePoint == CARRIAGE_RETURN -> Unit // "\r\n" is one line break: "\n" stays
      codePoint == LINE_FEED || codePoint in LINE_SEPARATORS ->
          codePoints += if (singleLine) SPACE else LINE_FEED
      codePoint == TAB -> codePoints += SPACE
      codePoint == ZERO_WIDTH_JOINER -> codePoints += codePoint
      isInvisible(codePoint) -> Unit
      else -> codePoints += codePoint
    }
  }
  val text = buildString {
    codePoints.forEachIndexed { index, codePoint ->
      if (codePoint != ZERO_WIDTH_JOINER || joinsTwoCharacters(codePoints, index)) {
        appendCodePoint(codePoint)
      }
    }
  }
  return if (singleLine) text.replace(SPACES, " ").trim() else text.trim()
}

/** Each of [values] cleaned as one line ([cleanText]), without the ones left empty. */
fun cleanLines(values: List<String>): List<String> =
    values.map { cleanText(it, singleLine = true) }.filter { it.isNotEmpty() }

/**
 * [value] cut to at most [maxLength] UTF-16 characters (what Kotlin's `length` and the Firestore
 * rules count), without cutting inside a character: an emoji, even made of several joined ones, is
 * kept whole or dropped whole.
 */
fun limitLength(value: String, maxLength: Int): String {
  if (value.length <= maxLength) return value
  val characters = BreakIterator.getCharacterInstance().apply { setText(value) }
  var end = 0
  var next = characters.next()
  while (next != BreakIterator.DONE && next <= maxLength) {
    end = next
    next = characters.next()
  }
  return value.substring(0, end)
}

/** Shows as nothing, or changes how the text around it shows. */
private fun isInvisible(codePoint: Int): Boolean =
    Character.getType(codePoint) == Character.CONTROL.toInt() ||
        Character.getType(codePoint) == Character.FORMAT.toInt() ||
        codePoint in HANGUL_FILLERS

/** True when the joiner at [index] has a visible character on both sides. */
private fun joinsTwoCharacters(codePoints: List<Int>, index: Int): Boolean {
  val before = codePoints.getOrNull(index - 1) ?: return false
  val after = codePoints.getOrNull(index + 1) ?: return false
  return listOf(before, after).none { Character.isWhitespace(it) || it == ZERO_WIDTH_JOINER }
}

private const val TAB = '\t'.code
private const val LINE_FEED = '\n'.code
private const val CARRIAGE_RETURN = '\r'.code
private const val SPACE = ' '.code
private const val ZERO_WIDTH_JOINER = 0x200D

/** The line and paragraph separators, plus the "next line" control character. */
private val LINE_SEPARATORS = setOf(0x0085, 0x2028, 0x2029)

/** Letters of the Korean alphabet that show as an empty space, often used for "empty" names. */
private val HANGUL_FILLERS = setOf(0x115F, 0x1160, 0x3164, 0xFFA0)

private val SPACES = Regex(" {2,}")
