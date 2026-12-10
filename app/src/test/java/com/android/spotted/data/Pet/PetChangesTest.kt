// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.Pet

import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Lifestyle
import com.android.spotted.model.Pet.Microchipped
import com.android.spotted.model.Pet.Neutered
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The field-level pet edits of #621: only what changed is sent, so two phones both keep theirs. */
class PetChangesTest {
  private val pet =
      Pet(
          id = "pet-1",
          ownerId = "owner-1",
          name = "Milo",
          species = Species.DOG,
          breed = "Beagle",
          photoUrls = listOf("firestore://photos/a", "firestore://photos/b"),
          allergies = listOf("Pollen"),
          behaviors = setOf(Behavior.FEARFUL_OF_STRANGERS, Behavior.STRESSED_IN_CROWDS),
          note = "Shy",
          birthYear = 2019,
          breedId = "beagle",
          sex = Sex.MALE,
          neutered = Neutered.YES,
          size = PetSize.MEDIUM,
          lifestyle = Lifestyle.INDOOR_ONLY,
          microchipped = Microchipped.NO,
      )

  /** Every property of [pet] changed, so each one differs from [pet]. */
  private val everythingChanged =
      pet.copy(
          ownerId = "owner-2",
          name = "Rex",
          species = Species.CAT,
          breed = "Siamese",
          photoUrls = listOf("firestore://photos/b"),
          allergies = emptyList(),
          behaviors = setOf(Behavior.REACTIVE_TO_OTHER_ANIMALS),
          note = "Brave",
          birthYear = 2020,
          breedId = "siamese",
          sex = Sex.FEMALE,
          neutered = Neutered.NO,
          size = PetSize.SMALL,
          lifestyle = Lifestyle.OUTDOOR_ONLY,
          microchipped = Microchipped.YES,
      )

  @Test
  fun everyStoredPropertyOfPet_isAField() {
    // A property added to Pet but not to petFields would never be saved by an edit
    val properties =
        Pet::class
            .java
            .declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }
            .map { it.name }
            .toSet()

    assertEquals(properties - "id", petFields(pet).keys)
  }

  @Test
  fun nothingChanged_sendsNothing() {
    assertTrue(changedPetFields(pet, pet.copy()).isEmpty())
  }

  @Test
  fun theSameBehaviorsInAnotherOrder_areNotAChange() {
    val reordered =
        pet.copy(
            behaviors = linkedSetOf(Behavior.STRESSED_IN_CROWDS, Behavior.FEARFUL_OF_STRANGERS)
        )

    assertTrue(changedPetFields(pet, reordered).isEmpty())
  }

  @Test
  fun onlyTheNameChanged_sendsOnlyTheName() {
    assertEquals(mapOf("name" to "Rex"), changedPetFields(pet, pet.copy(name = "Rex")))
  }

  @Test
  fun eachPropertyChangedAlone_sendsExactlyThatField() {
    val singleChanges =
        mapOf(
            "ownerId" to pet.copy(ownerId = everythingChanged.ownerId),
            "name" to pet.copy(name = everythingChanged.name),
            "species" to pet.copy(species = everythingChanged.species),
            "breed" to pet.copy(breed = everythingChanged.breed),
            "photoUrls" to pet.copy(photoUrls = everythingChanged.photoUrls),
            "allergies" to pet.copy(allergies = everythingChanged.allergies),
            "behaviors" to pet.copy(behaviors = everythingChanged.behaviors),
            "note" to pet.copy(note = everythingChanged.note),
            "birthYear" to pet.copy(birthYear = everythingChanged.birthYear),
            "breedId" to pet.copy(breedId = everythingChanged.breedId),
            "sex" to pet.copy(sex = everythingChanged.sex),
            "neutered" to pet.copy(neutered = everythingChanged.neutered),
            "size" to pet.copy(size = everythingChanged.size),
            "lifestyle" to pet.copy(lifestyle = everythingChanged.lifestyle),
            "microchipped" to pet.copy(microchipped = everythingChanged.microchipped),
        )

    assertEquals("every field is covered", petFields(pet).keys, singleChanges.keys)
    singleChanges.forEach { (field, updated) ->
      assertEquals(field, setOf(field), changedPetFields(pet, updated).keys)
    }
  }

  @Test
  fun everythingChanged_sendsEveryFieldWithItsNewValue() {
    assertEquals(petFields(everythingChanged), changedPetFields(pet, everythingChanged))
  }

  @Test
  fun aClearedBirthYearAndBreedId_areSentAsNull() {
    val cleared = pet.copy(birthYear = null, breedId = null)

    assertEquals(
        mapOf("birthYear" to null, "breedId" to null),
        changedPetFields(pet, cleared),
    )
  }

  @Test
  fun aRemovedPhoto_sendsTheWholeNewList() {
    val onePhotoLess = pet.copy(photoUrls = listOf("firestore://photos/b"))

    assertEquals(
        mapOf("photoUrls" to listOf("firestore://photos/b")),
        changedPetFields(pet, onePhotoLess),
    )
  }

  @Test
  fun theStoredValues_areThoseFirestoreHolds() {
    val fields = petFields(pet)

    assertEquals("DOG", fields["species"])
    assertEquals(listOf("STRESSED_IN_CROWDS", "FEARFUL_OF_STRANGERS"), fields["behaviors"])
    assertEquals("MALE", fields["sex"])
    assertEquals(2019, fields["birthYear"])
  }
}
