// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.model.Pet.Lifestyle
import com.android.spotted.model.Pet.Microchipped
import com.android.spotted.model.Pet.Neutered
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.ui.components.BreedPicker
import com.android.spotted.ui.components.PetDetailsInput
import com.android.spotted.ui.components.breedOptions
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/** Test tags of [PetDetailsSection]; [prefix] is the screen's own ("addPets" or "editPet"). */
object PetDetailsSectionTestTags {
  fun birthYearInput(prefix: String) = "${prefix}_birthYearInput"

  fun birthYearError(prefix: String) = "${prefix}_birthYearError"

  /** One chip per value; the enum's name keeps Neutered.YES and Microchipped.YES apart. */
  fun chip(prefix: String, value: Enum<*>) =
      "${prefix}_detailChip_${value::class.simpleName}_${value.name}"
}

/**
 * The optional details of a pet (Figma 03c and 21e): breed, birth year, then one row of chips per
 * detail. Written for both pet forms; Edit pet shows it under "Characteristics". Stateless: every
 * change goes to a callback, and the screen's ViewModel decides what to keep.
 *
 * @param typedBreed the breed typed by hand before the list existed, shown until one is picked.
 * @param birthYearError why the year is refused, already resolved by the screen; null when valid.
 */
@Composable
internal fun PetDetailsSection(
    species: Species?,
    breedId: String?,
    typedBreed: String,
    birthYear: Int?,
    birthYearError: String?,
    details: PetDetailsInput,
    onBreedSelect: (id: String, name: String) -> Unit,
    onBirthYearChange: (Int?) -> Unit,
    onDetailsChange: (PetDetailsInput) -> Unit,
    testTagPrefix: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    FormCard {
      // No breed list for "Other": the picker draws nothing then
      if (species != null) {
        val breeds = breedOptions(species)
        BreedPicker(
            species = species,
            selectedBreedId = breedId,
            onBreedSelected = { id ->
              onBreedSelect(id, breeds.firstOrNull { it.id == id }?.name ?: id)
            },
            typedBreed = typedBreed,
        )
      }
      SectionLabel(R.string.pet_details_born_in_section)
      FormField(
          value = birthYear?.toString().orEmpty(),
          // Digits only, at most 4: an empty field clears the year
          onValueChange = { text ->
            onBirthYearChange(text.filter(Char::isDigit).take(4).toIntOrNull())
          },
          placeholder = stringResource(R.string.pet_details_born_in_placeholder),
          testTag = PetDetailsSectionTestTags.birthYearInput(testTagPrefix),
          width = 150.dp,
          keyboardType = KeyboardType.Number,
      )
      birthYearError?.let {
        Text(
            it,
            style = jakarta(12, 16f, 600, SpottedTheme.colors.error),
            modifier = Modifier.testTag(PetDetailsSectionTestTags.birthYearError(testTagPrefix)),
        )
      }
      DetailChips(
          R.string.pet_details_sex_section,
          listOf(Sex.FEMALE, Sex.MALE, Sex.UNKNOWN),
          details.sex,
          testTagPrefix,
      ) {
        onDetailsChange(details.copy(sex = it))
      }
      DetailChips(R.string.pet_details_size_section, PetSize.entries, details.size, testTagPrefix) {
        onDetailsChange(details.copy(size = it))
      }
    }
    FormCard {
      DetailChips(
          R.string.pet_details_neutered_section,
          Neutered.entries,
          details.neutered,
          testTagPrefix,
      ) {
        onDetailsChange(details.copy(neutered = it))
      }
      DetailChips(
          R.string.pet_details_microchipped_section,
          Microchipped.entries,
          details.microchipped,
          testTagPrefix,
      ) {
        onDetailsChange(details.copy(microchipped = it))
      }
      DetailChips(
          R.string.pet_details_lifestyle_section,
          listOf(
              Lifestyle.INDOOR_ONLY,
              Lifestyle.OUTDOOR_ONLY,
              Lifestyle.INDOOR_AND_OUTDOOR,
              Lifestyle.UNKNOWN,
          ),
          details.lifestyle,
          testTagPrefix,
      ) {
        onDetailsChange(details.copy(lifestyle = it))
      }
    }
  }
}

/** A label and one chip per value of [options]; only [selected] is highlighted. */
@Composable
private fun <T : Enum<T>> DetailChips(
    @StringRes label: Int,
    options: List<T>,
    selected: T,
    testTagPrefix: String,
    onSelect: (T) -> Unit,
) {
  SectionLabel(label)
  ChipFlow {
    options.forEach { option ->
      FormChip(
          text = stringResource(option.detailLabel()),
          selected = option == selected,
          role = Role.RadioButton,
          testTag = PetDetailsSectionTestTags.chip(testTagPrefix, option),
          onClick = { onSelect(option) },
      )
    }
  }
}

/**
 * Label of a detail value. A value added later without a label fails loudly here instead of showing
 * a wrong one.
 */
@StringRes
private fun Enum<*>.detailLabel(): Int =
    when (this) {
      Sex.MALE -> R.string.pet_sex_male
      Sex.FEMALE -> R.string.pet_sex_female
      PetSize.SMALL -> R.string.pet_size_small
      PetSize.MEDIUM -> R.string.pet_size_medium
      PetSize.LARGE -> R.string.pet_size_large
      Neutered.YES,
      Microchipped.YES -> R.string.pet_details_yes
      Neutered.NO,
      Microchipped.NO -> R.string.pet_details_no
      Lifestyle.INDOOR_ONLY -> R.string.pet_lifestyle_indoor
      Lifestyle.OUTDOOR_ONLY -> R.string.pet_lifestyle_outdoor
      Lifestyle.INDOOR_AND_OUTDOOR -> R.string.pet_lifestyle_both
      Sex.UNKNOWN,
      PetSize.UNKNOWN,
      Neutered.UNKNOWN,
      Microchipped.UNKNOWN,
      Lifestyle.UNKNOWN -> R.string.pet_details_unknown
      else -> error("No label for $this")
    }
