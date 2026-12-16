// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.user

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** [shortNameOf] decides what strangers read about a user, so nothing more may come out of it. */
class ShortNameTest {

  @Test
  fun firstAndLastName_giveTheFirstNameAndAnInitial() {
    assertEquals("Marc D.", shortNameOf("Marc Dupont"))
  }

  @Test
  fun firstNameAlone_hasNoInitial() {
    assertEquals("Marc", shortNameOf("Marc"))
  }

  @Test
  fun severalNames_useTheFirstAndTheLastOnly() {
    assertEquals("Marc D.", shortNameOf("Marc Antoine Dupont"))
  }

  @Test
  fun extraSpaces_areIgnored() {
    assertEquals("Marc D.", shortNameOf("  Marc \t Dupont  "))
    assertEquals("Marc D.", shortNameOf("Marc Dupont"))
  }

  @Test
  fun initial_isUpperCase_andTheFirstNameKeepsItsCase() {
    assertEquals("marc D.", shortNameOf("marc dupont"))
    assertEquals("Zoé É.", shortNameOf("Zoé élie"))
  }

  @Test
  fun hyphenatedFirstName_isKeptWhole() {
    assertEquals("Jean-Luc P.", shortNameOf("Jean-Luc Picard"))
  }

  @Test
  fun initial_isTheFirstLetter_notAnotherCharacter() {
    assertEquals("Marc D.", shortNameOf("Marc (Dupont)"))
    assertEquals("Marc", shortNameOf("Marc 0791234567"))
    // A letter outside the basic plane takes two chars: it must not be cut in half
    assertEquals("Marc 𐐀.", shortNameOf("Marc 𐐨x"))
  }

  @Test
  fun blankName_givesNone() {
    assertNull(shortNameOf(""))
    assertNull(shortNameOf(" \t "))
  }

  @Test
  fun emailOrPhoneNumber_givesNone() {
    assertNull(shortNameOf("marc.dupont@example.com"))
    assertNull(shortNameOf("Marc marc.dupont@example.com"))
    assertNull(shortNameOf("+41 79 123 45 67"))
  }

  @Test
  fun longFirstName_isCut_soTheResultFitsTheLimit() {
    assertEquals("a".repeat(30), shortNameOf("a".repeat(30)))
    assertEquals("a".repeat(30), shortNameOf("a".repeat(31)))
    assertEquals("a".repeat(30) + " D.", shortNameOf("a".repeat(31) + " Dupont"))
    // The longest result: a first name that is cut and an initial of two chars
    assertEquals(
        UserProfile.MAX_SHORT_NAME_LENGTH,
        shortNameOf("a".repeat(31) + " 𐐀")?.length,
    )
  }

  @Test
  fun longFirstName_isNotCutInTheMiddleOfACharacter() {
    assertEquals("a".repeat(29), shortNameOf("a".repeat(29) + "𐐀"))
  }

  @Test
  fun maxShortNameLength_isTheOneTheFirestoreRulesUse() {
    val rules =
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, "firebase/firestore.rules") }
            .firstOrNull { it.exists() }
    assertNotNull("firebase/firestore.rules not found", rules)
    val limit =
        Regex("""function maxShortNameLength\(\) \{\s*return (\d+);""")
            .find(rules!!.readText())
            ?.groupValues
            ?.get(1)

    assertEquals(UserProfile.MAX_SHORT_NAME_LENGTH.toString(), limit)
  }
}
