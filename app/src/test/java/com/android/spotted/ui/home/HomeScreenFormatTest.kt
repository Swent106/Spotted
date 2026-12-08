// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for the texts computed by the Home screen. */
class HomeScreenFormatTest {

  private val now = 1_000_000_000_000L
  private val minute = 60_000L

  @Test
  fun timeAgo_underAnHour_isInMinutes() {
    assertEquals("0 min ago", timeAgo(now, now))
    assertEquals("59 min ago", timeAgo(now - 59 * minute, now))
  }

  @Test
  fun timeAgo_underADay_isInHours() {
    assertEquals("1 h ago", timeAgo(now - 60 * minute, now))
    assertEquals("23 h ago", timeAgo(now - (24 * 60 - 1) * minute, now))
  }

  @Test
  fun timeAgo_betweenOneAndTwoDays_isYesterday() {
    assertEquals("yesterday", timeAgo(now - 24 * 60 * minute, now))
  }

  @Test
  fun timeAgo_twoDaysOrMore_isInDays() {
    assertEquals("2 days ago", timeAgo(now - 48 * 60 * minute, now))
  }

  @Test
  fun timeAgo_inTheFuture_countsAsNow() {
    assertEquals("0 min ago", timeAgo(now + 5 * minute, now))
  }

  @Test
  fun areaLabel_withHomeArea_isUppercaseWithTheRadius() {
    assertEquals("PLAINPALAIS · 3 KM AROUND YOU", areaLabel(" Plainpalais "))
  }

  @Test
  fun areaLabel_withoutHomeArea_isOnlyTheRadius() {
    assertEquals("3 KM AROUND YOU", areaLabel(""))
  }

  @Test
  fun firstName_ofAFullName_isTheFirstWord() {
    assertEquals("Rayen", firstName("Rayen ELAFRIT"))
    assertEquals("Rayen", firstName("Rayen Ben Elafrit"))
  }

  @Test
  fun firstName_ofOneWord_isTheWholeName() {
    assertEquals("Rayen", firstName("Rayen"))
  }

  @Test
  fun firstName_withoutAName_isEmpty() {
    assertEquals("", firstName(""))
    assertEquals("", firstName("   "))
  }

  @Test
  fun firstName_ignoresExtraSpaces() {
    assertEquals("Rayen", firstName("  Rayen   Elafrit "))
    assertEquals("Rayen", firstName("Rayen\tElafrit"))
  }

  // now is in September 2001 (UTC)
  private fun lostPet(birthYear: Int? = null, sex: Sex = Sex.UNKNOWN) =
      Alert(
          id = "milo",
          petId = "milo",
          ownerId = "owner",
          lastKnownLocation = Location(46.2, 6.14),
          lostAtMillis = now,
          petName = "Milo",
          petSpecies = Species.CAT,
          petBirthYear = birthYear,
          petSex = sex,
      )

  @Test
  fun petSummary_showsTheSpeciesAgeAndSex() {
    assertEquals("Cat · 3 yrs · Male", petSummary(lostPet(1998, Sex.MALE), now))
    assertEquals("Cat · 1 yr · Female", petSummary(lostPet(2000, Sex.FEMALE), now))
    assertEquals("Cat · < 1 yr", petSummary(lostPet(2001), now))
  }

  @Test
  fun petSummary_leavesOutWhatIsNotKnown() {
    assertEquals("Cat", petSummary(lostPet(), now))
    assertEquals("Cat · Male", petSummary(lostPet(sex = Sex.MALE), now))
  }

  @Test
  fun whereText_joinsTheDistanceAndTheSightings() {
    assertEquals("600 m away · 3 sightings", whereText("600 m away", 3))
    assertEquals("600 m away · 1 sighting", whereText("600 m away", 1))
    assertEquals("600 m away", whereText("600 m away", null))
    assertEquals("0 sightings", whereText(null, 0))
    assertNull(whereText(null, null))
  }
}
