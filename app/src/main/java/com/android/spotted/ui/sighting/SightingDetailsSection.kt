// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.sighting

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.model.sighting.AnimalActivity
import com.android.spotted.model.sighting.AnimalCondition
import com.android.spotted.model.sighting.AnimalReaction
import com.android.spotted.model.sighting.CollarStatus
import com.android.spotted.model.sighting.PlaceType
import com.android.spotted.ui.addpets.ChipFlow
import com.android.spotted.ui.addpets.FormCard
import com.android.spotted.ui.addpets.FormChip
import com.android.spotted.ui.addpets.SectionLabel
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object SightingDetailsSectionTestTags {
  const val SECTION = "reportSighting_details"

  /** One chip per value; the enum's name keeps values of different rows apart. */
  fun chip(value: Enum<*>) = "reportSighting_detailChip_${value::class.simpleName}_${value.name}"
}

/** The values offered in each row, most common first, as in the Figma "11b · Details chips". */
internal val ACTIVITY_CHIPS =
    listOf(
        AnimalActivity.WALKING,
        AnimalActivity.RUNNING,
        AnimalActivity.EATING,
        AnimalActivity.HIDING,
        AnimalActivity.RESTING,
        AnimalActivity.CROSSING_ROAD,
        AnimalActivity.SLEEPING,
        AnimalActivity.DRINKING,
        AnimalActivity.SCAVENGING,
        AnimalActivity.HUNTING,
        AnimalActivity.SNIFFING_EXPLORING,
        AnimalActivity.FOLLOWING_PEOPLE,
        AnimalActivity.PLAYING_WITH_PEOPLE,
        AnimalActivity.WITH_OTHER_ANIMALS,
        AnimalActivity.FIGHTING,
        AnimalActivity.VOCALIZING,
    )

internal val CONDITION_CHIPS =
    listOf(
        AnimalCondition.LOOKS_FINE,
        AnimalCondition.INJURED,
        AnimalCondition.THIN,
        AnimalCondition.LIMPING,
        AnimalCondition.BLEEDING,
        AnimalCondition.LOOKS_SICK,
        AnimalCondition.EXHAUSTED,
        AnimalCondition.DIRTY,
        AnimalCondition.WET,
    )

internal val REACTION_CHIPS =
    listOf(
        AnimalReaction.CAME_CLOSER,
        AnimalReaction.KEPT_ITS_DISTANCE,
        AnimalReaction.RAN_AWAY,
        AnimalReaction.FOLLOWED_ME,
        AnimalReaction.LET_ITSELF_BE_TOUCHED,
        AnimalReaction.ACCEPTED_FOOD,
        AnimalReaction.IGNORED_ME,
        AnimalReaction.HID,
        AnimalReaction.GROWLED_OR_HISSED,
        AnimalReaction.SNAPPED_OR_ATTACKED,
    )

/** UNKNOWN is not a chip: tapping the chosen place again clears it. */
internal val PLACE_CHIPS =
    listOf(
        PlaceType.STREET,
        PlaceType.PARK,
        PlaceType.GARDEN,
        PlaceType.FOREST,
        PlaceType.INSIDE_BUILDING,
        PlaceType.FIELD,
    )

internal val COLLAR_CHIPS = listOf(CollarStatus.WORE_COLLAR, CollarStatus.NO_COLLAR)

/**
 * The optional details of a sighting, from the Figma "11b · Report sighting · Details chips": one
 * row of chips per detail, all optional. Activity, condition and reaction take several values;
 * place and collar take one, and tapping the chosen one again clears it. Stateless: the ViewModel
 * decides what to keep (e.g. "Looks fine" clears the other conditions).
 */
@Composable
internal fun SightingDetailsSection(
    state: ReportSightingUiState,
    onActivityToggled: (AnimalActivity) -> Unit,
    onConditionToggled: (AnimalCondition) -> Unit,
    onReactionToggled: (AnimalReaction) -> Unit,
    onPlaceTypeSelected: (PlaceType) -> Unit,
    onCollarSelected: (CollarStatus) -> Unit,
) {
  Column(modifier = Modifier.testTag(SightingDetailsSectionTestTags.SECTION)) {
    Text(
        stringResource(R.string.sighting_details_title),
        style = jakarta(18, 23f, 800, SpottedTheme.colors.ink),
    )
    Text(
        stringResource(R.string.sighting_details_subtitle),
        style = jakarta(12, 16f, 500, SpottedTheme.colors.textSecondary),
    )
    Spacer(Modifier.height(10.dp))
    FormCard(spacing = 8.dp) {
      DetailChipRow(
          R.string.sighting_details_activity,
          ACTIVITY_CHIPS,
          Role.Checkbox,
          { it in state.activities },
          onActivityToggled,
      )
      DetailChipRow(
          R.string.sighting_details_condition,
          CONDITION_CHIPS,
          Role.Checkbox,
          { it in state.conditions },
          onConditionToggled,
      )
      DetailChipRow(
          R.string.sighting_details_reaction,
          REACTION_CHIPS,
          Role.Checkbox,
          { it in state.reactions },
          onReactionToggled,
      )
      DetailChipRow(
          R.string.sighting_details_place,
          PLACE_CHIPS,
          Role.RadioButton,
          { it == state.placeType },
          onPlaceTypeSelected,
      )
      DetailChipRow(
          R.string.sighting_details_collar,
          COLLAR_CHIPS,
          Role.RadioButton,
          { it == state.collar },
          onCollarSelected,
      )
    }
  }
}

/** A label and one chip per value of [options]; [isSelected] says which are highlighted. */
@Composable
private fun <T : Enum<T>> DetailChipRow(
    @StringRes label: Int,
    options: List<T>,
    role: Role,
    isSelected: (T) -> Boolean,
    onClick: (T) -> Unit,
) {
  SectionLabel(label)
  ChipFlow {
    options.forEach { option ->
      FormChip(
          text = stringResource(option.detailLabel()),
          selected = isSelected(option),
          role = role,
          testTag = SightingDetailsSectionTestTags.chip(option),
          onClick = { onClick(option) },
      )
    }
  }
}

/** Label of a detail value. A value added later without a label fails loudly here. */
@StringRes
private fun Enum<*>.detailLabel(): Int =
    when (this) {
      AnimalActivity.WALKING -> R.string.sighting_activity_walking
      AnimalActivity.RUNNING -> R.string.sighting_activity_running
      AnimalActivity.CROSSING_ROAD -> R.string.sighting_activity_crossing_road
      AnimalActivity.RESTING -> R.string.sighting_activity_resting
      AnimalActivity.SLEEPING -> R.string.sighting_activity_sleeping
      AnimalActivity.HIDING -> R.string.sighting_activity_hiding
      AnimalActivity.EATING -> R.string.sighting_activity_eating
      AnimalActivity.DRINKING -> R.string.sighting_activity_drinking
      AnimalActivity.SCAVENGING -> R.string.sighting_activity_scavenging
      AnimalActivity.HUNTING -> R.string.sighting_activity_hunting
      AnimalActivity.SNIFFING_EXPLORING -> R.string.sighting_activity_sniffing_exploring
      AnimalActivity.FOLLOWING_PEOPLE -> R.string.sighting_activity_following_people
      AnimalActivity.PLAYING_WITH_PEOPLE -> R.string.sighting_activity_playing_with_people
      AnimalActivity.WITH_OTHER_ANIMALS -> R.string.sighting_activity_with_other_animals
      AnimalActivity.FIGHTING -> R.string.sighting_activity_fighting
      AnimalActivity.VOCALIZING -> R.string.sighting_activity_vocalizing
      AnimalCondition.LOOKS_FINE -> R.string.sighting_condition_looks_fine
      AnimalCondition.INJURED -> R.string.sighting_condition_injured
      AnimalCondition.LIMPING -> R.string.sighting_condition_limping
      AnimalCondition.BLEEDING -> R.string.sighting_condition_bleeding
      AnimalCondition.THIN -> R.string.sighting_condition_thin
      AnimalCondition.LOOKS_SICK -> R.string.sighting_condition_looks_sick
      AnimalCondition.EXHAUSTED -> R.string.sighting_condition_exhausted
      AnimalCondition.DIRTY -> R.string.sighting_condition_dirty
      AnimalCondition.WET -> R.string.sighting_condition_wet
      AnimalReaction.CAME_CLOSER -> R.string.sighting_reaction_came_closer
      AnimalReaction.FOLLOWED_ME -> R.string.sighting_reaction_followed_me
      AnimalReaction.LET_ITSELF_BE_TOUCHED -> R.string.sighting_reaction_let_itself_be_touched
      AnimalReaction.ACCEPTED_FOOD -> R.string.sighting_reaction_accepted_food
      AnimalReaction.IGNORED_ME -> R.string.sighting_reaction_ignored_me
      AnimalReaction.KEPT_ITS_DISTANCE -> R.string.sighting_reaction_kept_its_distance
      AnimalReaction.RAN_AWAY -> R.string.sighting_reaction_ran_away
      AnimalReaction.HID -> R.string.sighting_reaction_hid
      AnimalReaction.GROWLED_OR_HISSED -> R.string.sighting_reaction_growled_or_hissed
      AnimalReaction.SNAPPED_OR_ATTACKED -> R.string.sighting_reaction_snapped_or_attacked
      PlaceType.STREET -> R.string.sighting_place_street
      PlaceType.PARK -> R.string.sighting_place_park
      PlaceType.GARDEN -> R.string.sighting_place_garden
      PlaceType.FIELD -> R.string.sighting_place_field
      PlaceType.FOREST -> R.string.sighting_place_forest
      PlaceType.INSIDE_BUILDING -> R.string.sighting_place_inside_building
      CollarStatus.WORE_COLLAR -> R.string.sighting_collar_wore_collar
      CollarStatus.NO_COLLAR -> R.string.sighting_collar_no_collar
      else -> error("No label for $this")
    }
