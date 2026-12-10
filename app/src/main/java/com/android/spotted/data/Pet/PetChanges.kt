// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.Pet

import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Pet

/**
 * The stored fields of [pet], by Firestore field name, as `pets/{id}` holds them. Null means the
 * field is not set (birth year and breed id). The id is the document id, not a field.
 *
 * Behaviors are sorted, so the same set always gives the same list and is not seen as a change.
 * PetChangesTest fails if a property of [Pet] is missing here.
 */
internal fun petFields(pet: Pet): Map<String, Any?> =
    mapOf(
        "ownerId" to pet.ownerId,
        "name" to pet.name,
        "species" to pet.species.name,
        "breed" to pet.breed,
        "photoUrls" to pet.photoUrls,
        "allergies" to pet.allergies,
        "behaviors" to pet.behaviors.sortedBy(Behavior::ordinal).map(Behavior::name),
        "note" to pet.note,
        "birthYear" to pet.birthYear,
        "breedId" to pet.breedId,
        "sex" to pet.sex.name,
        "neutered" to pet.neutered.name,
        "size" to pet.size.name,
        "lifestyle" to pet.lifestyle.name,
        "microchipped" to pet.microchipped.name,
    )

/**
 * The fields that differ between [original] (the pet as it was loaded) and [updated], with their
 * new value; null means the field is cleared. Sending only these lets two phones that change
 * different fields offline both keep their change (#621). A list (photos, allergies) is one field:
 * the last save of it wins as a whole.
 */
internal fun changedPetFields(original: Pet, updated: Pet): Map<String, Any?> {
  val before = petFields(original)
  return petFields(updated).filter { (field, value) -> before[field] != value }
}
