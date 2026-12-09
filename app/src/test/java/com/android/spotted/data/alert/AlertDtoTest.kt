// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.alert

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertStatus
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundDetails
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.model.alert.LossCause
import com.android.spotted.model.alert.LossEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AlertDtoTest {

  private val alert =
      Alert(
          id = "alert-1",
          petId = "pet-1",
          ownerId = "owner-1",
          lastKnownLocation = Location(latitude = 46.5, longitude = 6.6),
          lostAtMillis = 1_000L,
          petName = "Rex",
          petSpecies = Species.DOG,
      )

  @Test
  fun roundTrip_keepsEveryCauseAndEnvironment() {
    for (cause in LossCause.entries) {
      for (environment in LossEnvironment.entries) {
        val withLoss = alert.copy(lossCause = cause, lossEnvironment = environment)

        assertEquals(withLoss, withLoss.toDto().toDomain())
      }
    }
  }

  @Test
  fun roundTrip_withSeveralPhotos_keepsThemInOrder() {
    val withPhotos = alert.copy(petPhotoUrls = listOf("fake://3", "fake://1", "fake://2"))

    assertEquals(withPhotos, withPhotos.toDto().toDomain())
  }

  @Test
  fun toDto_storesTheEnumNames() {
    val dto =
        alert
            .copy(
                lossCause = LossCause.DURING_A_WALK,
                lossEnvironment = LossEnvironment.SUBURB,
            )
            .toDto()

    assertEquals("DURING_A_WALK", dto.lossCause)
    assertEquals("SUBURB", dto.lossEnvironment)
  }

  @Test
  fun toDomain_missingCause_readsAsUnknown() {
    val loaded = alert.toDto().copy(lossCause = null).toDomain()

    assertEquals(LossCause.UNKNOWN, loaded?.lossCause)
  }

  @Test
  fun toDomain_missingEnvironment_readsAsUnknown() {
    val loaded = alert.toDto().copy(lossEnvironment = null).toDomain()

    assertEquals(LossEnvironment.UNKNOWN, loaded?.lossEnvironment)
  }

  @Test
  fun toDomain_unknownCause_keepsTheAlert_withCauseUnknown() {
    val dto =
        alert
            .copy(lossEnvironment = LossEnvironment.SUBURB)
            .toDto()
            .copy(lossCause = "LOST_IN_SPACE")

    val loaded = dto.toDomain()

    assertNotNull("An unknown cause must not hide the alert", loaded)
    assertEquals(LossCause.UNKNOWN, loaded?.lossCause)
    assertEquals(LossEnvironment.SUBURB, loaded?.lossEnvironment)
  }

  @Test
  fun toDomain_unknownEnvironment_keepsTheAlert_withEnvironmentUnknown() {
    val dto = alert.copy(lossCause = LossCause.STOLEN).toDto().copy(lossEnvironment = "BEACH")

    val loaded = dto.toDomain()

    assertNotNull("An unknown environment must not hide the alert", loaded)
    assertEquals(LossEnvironment.UNKNOWN, loaded?.lossEnvironment)
    assertEquals(LossCause.STOLEN, loaded?.lossCause)
  }

  @Test
  fun newAlert_defaultsToUnknown() {
    assertEquals(LossCause.UNKNOWN, alert.lossCause)
    assertEquals(LossEnvironment.UNKNOWN, alert.lossEnvironment)
  }

  @Test
  fun roundTrip_keepsThePetDetails() {
    for (sex in Sex.entries) {
      for (size in PetSize.entries) {
        val withDetails = alert.copy(petBirthYear = 2019, petSex = sex, petSize = size)

        assertEquals(withDetails, withDetails.toDto().toDomain())
      }
    }
  }

  @Test
  fun toDto_storesThePetDetails() {
    val dto = alert.copy(petBirthYear = 2019, petSex = Sex.MALE, petSize = PetSize.LARGE).toDto()

    assertEquals(2019, dto.petBirthYear)
    assertEquals("MALE", dto.petSex)
    assertEquals("LARGE", dto.petSize)
  }

  @Test
  fun toDomain_alertWithoutPetDetails_readsUnknownAndNull() {
    val legacy = alert.toDto().copy(petBirthYear = null, petSex = null, petSize = null)

    val loaded = legacy.toDomain()

    assertNull(loaded?.petBirthYear)
    assertEquals(Sex.UNKNOWN, loaded?.petSex)
    assertEquals(PetSize.UNKNOWN, loaded?.petSize)
  }

  @Test
  fun toDomain_unknownPetSexOrSize_keepsTheAlert_withUnknown() {
    val loaded = alert.toDto().copy(petSex = "OTHER", petSize = "HUGE").toDomain()

    assertNotNull("An unknown sex or size must not hide the alert", loaded)
    assertEquals(Sex.UNKNOWN, loaded?.petSex)
    assertEquals(PetSize.UNKNOWN, loaded?.petSize)
  }

  private val found =
      FoundDetails(
          location = Location(latitude = 46.52, longitude = 6.63),
          how = FoundHow.APP_SIGHTING,
          condition = FoundCondition.INJURED,
          distanceKm = 2.4,
          durationMillis = 3_600_000L,
      )
  private val closed =
      alert.copy(status = AlertStatus.CLOSED, closedAtMillis = 2_000L, found = found)

  @Test
  fun roundTrip_keepsHowThePetWasFound() {
    for (how in FoundHow.entries) {
      for (condition in FoundCondition.entries) {
        val withFound = closed.copy(found = found.copy(how = how, condition = condition))

        assertEquals(withFound, withFound.toDto().toDomain())
      }
    }
  }

  @Test
  fun toDto_onlyAClosedAlertStoresHowThePetWasFound() {
    // The rules refuse it on an open alert, so publishing would fail
    assertNull(alert.toDto().found)
    assertEquals(
        FoundDto(LocationDto(46.52, 6.63), "APP_SIGHTING", "INJURED", 2.4, 3_600_000L),
        closed.toDto().found,
    )
  }

  @Test
  fun toDomain_olderClosedAlert_readsFoundAsUnknown_andLostPlaceAsLastKnown() {
    // Stored before #469: neither how it was found nor where it got lost
    val legacy = closed.toDto().copy(found = null, lostLocation = null)

    val loaded = legacy.toDomain()

    assertEquals(FoundDetails(), loaded?.found)
    assertEquals(closed.lastKnownLocation, loaded?.lostLocation)
  }

  @Test
  fun toDto_dropsAnImpossibleDistance_soTheAlertCanStillClose() {
    for (distanceKm in
        listOf(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            -0.1,
            MAX_FOUND_DISTANCE_KM + 0.1,
        )) {
      val dto = found.copy(distanceKm = distanceKm).toDto()

      assertNull("$distanceKm must be dropped", dto.distanceKm)
      assertEquals("APP_SIGHTING", dto.how)
    }
    assertEquals(0.0, found.copy(distanceKm = 0.0).toDto().distanceKm)
    assertEquals(
        MAX_FOUND_DISTANCE_KM,
        found.copy(distanceKm = MAX_FOUND_DISTANCE_KM).toDto().distanceKm,
    )
  }

  @Test
  fun toDto_dropsNegativeDuration_butKeepsZeroAndPositive() {
    assertNull(found.copy(durationMillis = -1L).toDto().durationMillis)
    assertEquals(0L, found.copy(durationMillis = 0L).toDto().durationMillis)
    assertEquals(3_600_000L, found.copy(durationMillis = 3_600_000L).toDto().durationMillis)
  }

  @Test
  fun toDomain_unknownHowOrCondition_readsAsUnknown_keepingTheRest() {
    val dto = closed.toDto().copy(found = found.toDto().copy(how = "BY_MAGIC", condition = "SICK"))

    val loaded = dto.toDomain()

    assertNotNull("An unknown value must not hide the alert", loaded)
    assertEquals(
        found.copy(how = FoundHow.UNKNOWN, condition = FoundCondition.UNKNOWN),
        loaded?.found,
    )
  }

  @Test
  fun roundTrip_keepsWhereThePetGotLost_afterASightingMovedIt() {
    val moved = alert.copy(lastKnownLocation = Location(46.6, 6.7), lastSeenAtMillis = 5_000L)

    // The sighting moved the last known place, not where the pet got lost
    assertNotEquals(moved.lastKnownLocation, moved.lostLocation)
    assertEquals(moved, moved.toDto().toDomain())
  }

  @Test
  fun toDomain_olderAlertWithoutLostPlace_usesTheLastKnownPlaceUntilASightingMovedIt() {
    val legacy = alert.toDto().copy(lostLocation = null)

    assertEquals(alert.lastKnownLocation, legacy.toDomain()?.lostLocation)
    assertNull(legacy.copy(lastSeenAtMillis = 5_000L).toDomain()?.lostLocation)
  }
}
