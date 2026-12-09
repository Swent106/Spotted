// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import com.android.spotted.model.Pet.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PetHomeMessageTest {

  @Test
  fun severalHelpers_male_saysHowManyAndHim() {
    assertEquals(
        "3 neighbours helped you find him. " +
            "Two short steps help the next owner, and both are optional.",
        petHomeMessage(3, Sex.MALE),
    )
  }

  @Test
  fun oneHelper_female_isSingularAndHer() {
    assertEquals(
        "1 neighbour helped you find her. " +
            "Two short steps help the next owner, and both are optional.",
        petHomeMessage(1, Sex.FEMALE),
    )
  }

  @Test
  fun unknownSex_saysThem() {
    assertEquals(
        "2 neighbours helped you find them. " +
            "Two short steps help the next owner, and both are optional.",
        petHomeMessage(2, Sex.UNKNOWN),
    )
  }

  @Test
  fun noHelper_onlyOneStepLeft_andNoNeighbours() {
    Sex.entries.forEach { sex ->
      val message = petHomeMessage(0, sex)
      assertEquals("One short step helps the next owner, and it's optional.", message)
      assertFalse(message.contains("neighbour"))
    }
  }

  @Test
  fun negativeCount_isTreatedAsNoHelper() {
    assertEquals(
        "One short step helps the next owner, and it's optional.",
        petHomeMessage(-1, Sex.MALE),
    )
  }
}
