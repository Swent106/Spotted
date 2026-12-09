// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.smartlocation

import com.android.spotted.data.places.OverpassParser
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.LossCause
import com.android.spotted.model.alert.LossEnvironment
import com.android.spotted.model.places.Place
import com.android.spotted.model.places.PlaceKind
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.LikelyArea
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingStatus
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartLocationPromptTest {

  private val now = Instant.parse("2026-12-01T12:00:00Z").toEpochMilli()
  private val hour = 60 * 60 * 1000L

  private val alert =
      Alert(
          id = "alert-secret-id",
          petId = "pet-secret-id",
          ownerId = "owner-secret-uid",
          lastKnownLocation = Location(46.523456, 6.561234),
          lostAtMillis = now - 26 * hour,
          petName = "Luna",
          petSpecies = Species.CAT,
          petPhotoUrls = listOf("https://photos.example/luna.jpg"),
          petAllergies = listOf("chicken"),
          petBehaviors = setOf(Behavior.FEARFUL_OF_STRANGERS, Behavior.STRESSED_IN_CROWDS),
          lossCause = LossCause.SCARED_BY_NOISE,
          lossEnvironment = LossEnvironment.SUBURB,
          petBirthYear = 2023,
          petSex = Sex.FEMALE,
          petSize = PetSize.SMALL,
      )

  private fun sighting(
      id: String,
      hoursAgo: Long,
      status: SightingStatus = SightingStatus.CONFIRMED,
  ) =
      Sighting(
          id = id,
          reporterId = "reporter-secret-uid",
          location = Location(46.5193, 6.5661),
          seenAtMillis = now - hoursAgo * hour,
          species = Species.CAT,
          photoUrl = "https://photos.example/$id.jpg",
          alertId = "alert-secret-id",
          status = status,
      )

  private val confirmed =
      sighting("s1", hoursAgo = 3)
          .copy(
              headingDegrees = 45,
              activities = setOf(AnimalActivity.HIDING, AnimalActivity.WALKING),
              conditions = setOf(AnimalCondition.LOOKS_FINE),
              reactions = setOf(AnimalReaction.IGNORED_ME),
              placeType = PlaceType.GARDEN,
          )

  private val area = LikelyArea(center = Location(46.5191, 6.5668), radiusMeters = 412.6)

  private val places =
      listOf(
          Place(PlaceKind.BUSY_ROAD, "Route Cantonale", Location(46.5190, 6.5670), 19, "SE"),
          Place(PlaceKind.FIELD, null, Location(46.5193, 6.5645), 177, "W"),
      )

  private fun prompt(sightings: List<Sighting> = listOf(confirmed)) =
      smartLocationPrompt(alert, sightings, area, places, now)

  @Test
  fun prompt_describesThePet() {
    val prompt = prompt()

    assertTrue(prompt.contains("- Species: cat"))
    assertTrue(prompt.contains("- Size: small"))
    assertTrue(prompt.contains("- Age: about 3 years"))
    assertTrue(prompt.contains("- Sex: female"))
    assertTrue(prompt.contains("- Behaviour: fearful of strangers, stressed in crowds"))
  }

  @Test
  fun prompt_describesTheLoss_withTheLastPlaceRounded() {
    val prompt = prompt()

    assertTrue(prompt.contains("- Lost 26 h ago"))
    assertTrue(prompt.contains("- Cause: scared by noise"))
    assertTrue(prompt.contains("- Environment: suburb"))
    assertTrue(prompt.contains("- Last known place (approximate): 46.523, 6.561"))
    assertFalse(prompt.contains("46.5234"))
  }

  @Test
  fun prompt_listsTheConfirmedSighting_withItsDetails() {
    assertTrue(
        prompt()
            .contains(
                "1. 3 h ago at 46.51930, 6.56610; heading NE; in a garden; hiding, walking; " +
                    "looks fine; then ignored me"
            )
    )
  }

  @Test
  fun prompt_keepsOnlyConfirmedSightings_oldestFirst() {
    val older = sighting("s0", hoursAgo = 10).copy(location = Location(46.5170, 6.5600))
    val pending = sighting("s2", hoursAgo = 1, SightingStatus.PENDING)
    val dismissed = sighting("s3", hoursAgo = 2, SightingStatus.DISMISSED)
    val votedFalse = sighting("s4", hoursAgo = 2, SightingStatus.VOTED_FALSE)

    val prompt = prompt(listOf(confirmed, pending, older, dismissed, votedFalse))

    assertTrue(prompt.contains("1. 10 h ago at 46.51700, 6.56000"))
    assertTrue(prompt.contains("2. 3 h ago at 46.51930"))
    assertFalse(prompt.contains("3. "))
    assertFalse(prompt.contains("1 h ago"))
    assertFalse(prompt.contains("2 h ago"))
  }

  @Test
  fun prompt_withoutConfirmedSighting_saysSo() {
    assertTrue(prompt(emptyList()).contains("Confirmed sightings, oldest first\nNone yet"))
  }

  @Test
  fun prompt_givesOurEstimate_toAdjust() {
    val prompt = prompt()

    assertTrue(prompt.contains("within 413 m of 46.51910, 6.56680"))
    assertTrue(prompt.contains("don't move far from it"))
  }

  @Test
  fun prompt_numbersThePlaces_fromZero() {
    val prompt = prompt()

    assertTrue(prompt.contains("0. busy road \"Route Cantonale\", 19 m SE"))
    assertTrue(prompt.contains("1. field (no name), 177 m W"))
  }

  @Test
  fun prompt_offersThePlacesNearTool() {
    assertTrue(prompt().contains("call $PLACES_NEAR_TOOL with a point inside the area"))
  }

  @Test
  fun prompt_placeAroundTheCentre_saysTheCentreIsInside() {
    val park = Place(PlaceKind.PARK, "Parc", area.center, 0, OverpassParser.HERE)

    val prompt = smartLocationPrompt(alert, listOf(confirmed), area, listOf(park), now)

    assertTrue(prompt.contains("0. park \"Parc\", the centre is inside it"))
    assertFalse(prompt.contains("0 m here"))
  }

  @Test
  fun prompt_asksForTheJsonAnswer() {
    val prompt = prompt()

    assertTrue(prompt.contains("Answer with this JSON only"))
    assertTrue(prompt.contains("\"placeIndex\""))
    assertTrue(prompt.contains("\"confidence\": \"LOW\" | \"MEDIUM\" | \"HIGH\""))
    assertTrue(prompt.contains("\"reason\""))
  }

  @Test
  fun prompt_neverSendsTheNamePhotoAllergiesOrIds() {
    val prompt = prompt()

    for (secret in
        listOf("Luna", "luna.jpg", "s1.jpg", "chicken", "secret-id", "secret-uid", "https://")) {
      assertFalse(secret, prompt.contains(secret))
    }
  }

  @Test
  fun prompt_leavesOutUnknownDetails() {
    val unknown =
        alert.copy(
            petBehaviors = emptySet(),
            lossCause = LossCause.UNKNOWN,
            lossEnvironment = LossEnvironment.UNKNOWN,
            petBirthYear = null,
            petSex = Sex.UNKNOWN,
            petSize = PetSize.UNKNOWN,
        )
    val bare = sighting("s1", hoursAgo = 3)

    val prompt = smartLocationPrompt(unknown, listOf(bare), area, places, now)

    for (line in listOf("- Size", "- Age", "- Sex", "- Behaviour", "- Cause", "- Environment")) {
      assertFalse(line, prompt.contains(line))
    }
    assertTrue(prompt.contains("1. 3 h ago at 46.51930, 6.56610\n"))
  }

  @Test
  fun prompt_timeIsInMinutes_hours_orDays() {
    fun lostAgo(millis: Long) =
        smartLocationPrompt(alert.copy(lostAtMillis = now - millis), emptyList(), area, places, now)

    assertTrue(lostAgo(45 * 60 * 1000L).contains("- Lost 45 min ago"))
    assertTrue(lostAgo(47 * hour).contains("- Lost 47 h ago"))
    assertTrue(lostAgo(80 * hour).contains("- Lost 3 days ago"))
    assertTrue(lostAgo(-hour).contains("- Lost 0 min ago"))
  }

  @Test
  fun prompt_usesDots_whateverThePhoneLanguage() {
    val previous = Locale.getDefault()
    try {
      Locale.setDefault(Locale.FRANCE)
      assertTrue(prompt().contains("46.51910, 6.56680"))
    } finally {
      Locale.setDefault(previous)
    }
  }
}
