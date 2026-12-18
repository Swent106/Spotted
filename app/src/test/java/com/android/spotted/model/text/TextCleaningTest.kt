// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TextCleaningTest {

  // Names that look empty (#684): each must be refused as missing
  @Test
  fun cleanText_onlyZeroWidthSpaces_isEmpty() {
    assertEquals("", cleanText("\u200B\u200B", singleLine = true))
  }

  @Test
  fun cleanText_onlyABomOrAWordJoiner_isEmpty() {
    assertEquals("", cleanText("\uFEFF", singleLine = true))
    assertEquals("", cleanText("\u2060", singleLine = true))
  }

  @Test
  fun cleanText_onlyHangulFillers_isEmpty() {
    assertEquals("", cleanText("\u3164", singleLine = true))
    assertEquals("", cleanText("\u115F\u1160\uFFA0", singleLine = true))
  }

  @Test
  fun cleanText_aJoinerAlone_isEmpty() {
    assertEquals("", cleanText("\u200D", singleLine = true))
    assertEquals("", cleanText(" \u200D ", singleLine = true))
  }

  @Test
  fun cleanText_removesABidiOverride() {
    assertEquals("Milo", cleanText("Mi\u202Elo", singleLine = true))
  }

  @Test
  fun cleanText_removesControlCharacters() {
    assertEquals("Milo", cleanText("Mi\u0000l\u0007o", singleLine = true))
  }

  @Test
  fun cleanText_oneLine_turnsLineBreaksAndTabsIntoOneSpace() {
    assertEquals("Milo Bob Cat", cleanText("Milo\nBob\t\tCat", singleLine = true))
    assertEquals("Milo Bob", cleanText("Milo\r\nBob", singleLine = true))
    assertEquals("Milo Bob", cleanText("Milo\u2028Bob", singleLine = true))
  }

  @Test
  fun cleanText_oneLine_collapsesSpacesAndTrims() {
    assertEquals("Milo Bob", cleanText("  Milo    Bob  ", singleLine = true))
  }

  @Test
  fun cleanText_note_keepsItsLineBreaks() {
    assertEquals("Line one\nLine two", cleanText(" Line one\r\nLine two\n", singleLine = false))
    assertEquals("Line one\nLine two", cleanText("Line one\u2029Line two", singleLine = false))
  }

  @Test
  fun cleanText_note_turnsTabsIntoSpaces() {
    assertEquals("Shy  cat", cleanText("Shy\t cat", singleLine = false))
  }

  @Test
  fun cleanText_normalizesToNfc() {
    // "e" then a combining acute accent becomes the single character "é"
    assertEquals("Zo\u00E9", cleanText("Zoe\u0301", singleLine = true))
  }

  @Test
  fun cleanText_keepsTheJoinerInsideAnEmoji() {
    val womanAndGirl = "\uD83D\uDC69\u200D\uD83D\uDC67"
    assertEquals("Milo $womanAndGirl", cleanText("Milo $womanAndGirl", singleLine = true))
  }

  @Test
  fun cleanText_keepsOtherScripts() {
    assertEquals("ميلو", cleanText("ميلو", singleLine = true))
    assertEquals("Zoé", cleanText("Zoé", singleLine = true))
  }

  @Test
  fun cleanLines_cleansEachAndDropsTheEmptyOnes() {
    assertEquals(
        listOf("Chicken", "Beef broth"),
        cleanLines(listOf(" Chicken ", "\u200B", "", "Beef\nbroth")),
    )
  }

  @Test
  fun limitLength_shortText_isUnchanged() {
    assertEquals("Milo", limitLength("Milo", 4))
  }

  @Test
  fun limitLength_neverCutsAnEmojiInTwo() {
    // The dog is two UTF-16 characters: 4 + 2 is over 5, so it is dropped whole
    assertEquals("Milo", limitLength("Milo\uD83D\uDC15", 5))
    assertEquals("Milo\uD83D\uDC15", limitLength("Milo\uD83D\uDC15", 6))
  }

  @Test
  fun limitLength_keepsAJoinedEmojiWholeOrDropsItWhole() {
    val womanAndGirl = "\uD83D\uDC69\u200D\uD83D\uDC67" // 5 UTF-16 characters
    assertEquals("ab", limitLength("ab$womanAndGirl", 6))
    assertEquals("ab$womanAndGirl", limitLength("ab$womanAndGirl", 7))
  }

  @Test
  fun limitLength_neverSeparatesALetterFromItsAccent() {
    assertEquals("Zo", limitLength("Zoe\u0301", 3))
  }
}
