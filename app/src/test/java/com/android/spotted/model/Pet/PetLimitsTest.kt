// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.Pet

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * The Firestore rules check the pet limits on their own (#533): the forms must cut at the same
 * values, or a pet the app accepts could be refused when it is saved or published.
 */
class PetLimitsTest {
  private val rules: String by lazy {
    val rulesFile =
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, "firebase/firestore.rules") }
            .firstOrNull { it.exists() }
    assertNotNull("firebase/firestore.rules not found", rulesFile)
    rulesFile!!.readText()
  }

  @Test
  fun maxNameLength_isTheOneTheFirestoreRulesUse() {
    assertEquals(Pet.MAX_NAME_LENGTH, rulesValue("maxPetNameLength"))
  }

  @Test
  fun maxNoteLength_isTheOneTheFirestoreRulesUse() {
    assertEquals(Pet.MAX_NOTE_LENGTH, rulesValue("maxPetNoteLength"))
  }

  @Test
  fun maxAllergies_isTheOneTheFirestoreRulesUse() {
    assertEquals(Pet.MAX_ALLERGIES, rulesValue("maxPetAllergies"))
  }

  /** The number returned by the rules function [name]. */
  private fun rulesValue(name: String): Int {
    val value = Regex("""function $name\(\) \{\s*return (\d+);""").find(rules)?.groupValues?.get(1)
    assertNotNull("$name() not found in firestore.rules", value)
    return value!!.toInt()
  }
}
