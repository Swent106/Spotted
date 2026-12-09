// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.spotted.R
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.ui.components.PetDetailsInput
import com.android.spotted.ui.components.SpottedBackButton
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object AddPetsScreenTestTags {
  const val SCREEN = "addPets_screen"
  const val BACK_BUTTON = "addPets_backButton"
  const val SKIP_BUTTON = "addPets_skipButton"
  const val NAME_INPUT = "addPets_nameInput"
  const val DESCRIPTION_INPUT = "addPets_descriptionInput"
  const val ADDED_PETS = "addPets_addedPets"
  const val ERROR_MESSAGE = "addPets_errorMessage"
  const val SAVE_AND_CONTINUE_BUTTON = "addPets_saveAndContinueButton"
  const val SAVE_PET_BUTTON = "addPets_savePetButton"
  /** Prefix of the [PetDetailsSectionTestTags] on the details page. */
  const val DETAILS_TAG_PREFIX = "addPets"
  const val ADD_ANOTHER_BUTTON = "addPets_addAnotherButton"
  const val LOADER = "addPets_loader"
  const val STEP_BAR = "addPets_stepBar"

  fun speciesChip(species: Species) = "addPets_speciesChip_${species.name}"

  fun behaviorChip(behavior: Behavior) = "addPets_behaviorChip_${behavior.name}"
}

/** Pages of the form: the pet, then its details. */
private const val STEP_COUNT = 2

/** Resource label shown for each [Species] chip. */
internal fun Species.labelRes(): Int =
    when (this) {
      Species.DOG -> R.string.add_pets_species_dog
      Species.CAT -> R.string.add_pets_species_cat
      Species.OTHER -> R.string.add_pets_species_other
    }

/** Resource label shown for each [Behavior] chip, under "Characteristics". */
internal fun Behavior.labelRes(): Int =
    when (this) {
      Behavior.STRESSED_IN_CROWDS -> R.string.add_pets_behavior_stressed_in_crowds
      Behavior.DOESNT_LIKE_BEING_TOUCHED -> R.string.add_pets_behavior_doesnt_like_being_touched
      Behavior.REACTIVE_TO_OTHER_ANIMALS -> R.string.add_pets_behavior_reactive_to_other_animals
      Behavior.FEARFUL_OF_STRANGERS -> R.string.add_pets_behavior_fearful_of_strangers
    }

// Getters, so they follow the light or dark palette of the current theme
private val sectionLabelStyle: TextStyle
  @Composable get() = jakarta(11, 15f, 700, SpottedTheme.colors.textLabel)
internal val fieldTextStyle: TextStyle
  @Composable get() = jakarta(14, 18f, 600, SpottedTheme.colors.ink)
internal val fieldPlaceholderStyle: TextStyle
  @Composable get() = jakarta(14, 18f, 500, SpottedTheme.colors.textLabel)
private val fieldCounterStyle: TextStyle
  @Composable get() = jakarta(11, 15f, 600, SpottedTheme.colors.textLabel)

/**
 * Stateless "Add your pet" screen, on two pages: the pet (Figma "03 · Add a pet"), then its
 * optional details (Figma "03c").
 *
 * The form scrolls, and the footer stays pinned at the bottom. On the first page, "Save & continue"
 * goes on to the details (or ends the step if nothing was typed); on the details page, "Save pet"
 * saves it and ends the step. "Save and add another pet" saves it and clears the form for the next
 * one. "Skip" stays on the first page, so users without a pet are never blocked.
 */
@Composable
fun AddPetsContent(
    state: AddPetsUiState,
    onBackClick: () -> Unit,
    onSkipClick: () -> Unit,
    onNameChange: (String) -> Unit,
    onSpeciesSelect: (Species) -> Unit,
    onPhotoAdd: (String) -> Unit,
    onPhotoRemove: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onBehaviorToggle: (Behavior) -> Unit,
    onSaveAndContinueClick: () -> Unit,
    onAddAnotherClick: () -> Unit,
    isOnboarding: Boolean = true,
    onPhotoError: () -> Unit = {},
    onBreedSelect: (String) -> Unit = {},
    onBirthYearChange: (Int?) -> Unit = {},
    onDetailsChange: (PetDetailsInput) -> Unit = {},
    onBackToBasicsClick: () -> Unit = {},
    onSavePetClick: () -> Unit = {},
) {
  val onDetailsPage = state.step == AddPetsStep.DETAILS
  Box(
      Modifier.fillMaxSize()
          .background(SpottedTheme.colors.screenBackground)
          .testTag(AddPetsScreenTestTags.SCREEN)
  ) {
    Column(
        Modifier.fillMaxSize().padding(start = 20.dp, top = 52.dp, end = 20.dp, bottom = 34.dp)
    ) {
      Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
      ) {
        if (onDetailsPage) {
          AddPetsHeader(
              title = stringResource(state.species.detailsTitle()),
              subtitle = stringResource(R.string.add_pets_details_subtitle),
              showSkip = false,
              isSaving = state.isSaving,
              onBackClick = onBackToBasicsClick,
              onSkipClick = onSkipClick,
          )
          StepBar(step = 2)
          PetDetailsSection(
              species = state.species,
              breedId = state.breedId,
              typedBreed = state.breed,
              birthYear = state.birthYear,
              birthYearError = state.birthYearError?.resolve(),
              details = state.details,
              onBreedSelect = { id, _ -> onBreedSelect(id) },
              onBirthYearChange = onBirthYearChange,
              onDetailsChange = onDetailsChange,
              testTagPrefix = AddPetsScreenTestTags.DETAILS_TAG_PREFIX,
          )
        } else {
          AddPetsHeader(
              title = stringResource(R.string.add_pets_screen_title),
              subtitle = stringResource(R.string.add_pets_subtitle),
              showSkip = isOnboarding,
              isSaving = state.isSaving,
              onBackClick = onBackClick,
              onSkipClick = onSkipClick,
          )
          StepBar(step = 1)
          BasicsPage(
              state,
              onNameChange,
              onSpeciesSelect,
              onPhotoAdd,
              onPhotoRemove,
              onPhotoError,
              onDescriptionChange,
              onBehaviorToggle,
          )
        }
      }
      // Above the buttons, outside the scroll, so the result of a tap is always visible
      Spacer(Modifier.height(12.dp))
      if (state.addedPets.isNotEmpty()) {
        Text(
            stringResource(R.string.add_pets_added_pets, state.addedPets.joinToString { it.name }),
            style = jakarta(13, 18f, 600, SpottedTheme.colors.textSecondary, TextAlign.Center),
            modifier =
                Modifier.fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag(AddPetsScreenTestTags.ADDED_PETS),
        )
      }
      (state.errorMessage ?: state.missingField)?.let { message ->
        Text(
            message.resolve(),
            style = jakarta(13, 18f, 600, SpottedTheme.colors.error, TextAlign.Center),
            modifier =
                Modifier.fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag(AddPetsScreenTestTags.ERROR_MESSAGE),
        )
      }
      if (onDetailsPage) {
        AddPetsFooter(
            state,
            onSavePetClick,
            onAddAnotherClick,
            primaryEnabled = state.canFinish,
            primaryText = R.string.add_pets_save_pet,
            primaryTestTag = AddPetsScreenTestTags.SAVE_PET_BUTTON,
        )
      } else {
        AddPetsFooter(
            state,
            onSaveAndContinueClick,
            onAddAnotherClick,
            primaryEnabled = state.canContinue,
        )
      }
    }
  }
}

/** Title of the details page, e.g. "About your cat". */
@StringRes
private fun Species?.detailsTitle(): Int =
    when (this) {
      Species.DOG -> R.string.add_pets_details_title_dog
      Species.CAT -> R.string.add_pets_details_title_cat
      Species.OTHER,
      null -> R.string.add_pets_details_title_other
    }

/** The first page: name, animal, photo, description and characteristics. */
@Composable
private fun BasicsPage(
    state: AddPetsUiState,
    onNameChange: (String) -> Unit,
    onSpeciesSelect: (Species) -> Unit,
    onPhotoAdd: (String) -> Unit,
    onPhotoRemove: (String) -> Unit,
    onPhotoError: () -> Unit,
    onDescriptionChange: (String) -> Unit,
    onBehaviorToggle: (Behavior) -> Unit,
) {
  FormCard {
    SectionLabel(R.string.add_pets_name_section)
    FormField(
        value = state.name,
        onValueChange = onNameChange,
        placeholder = stringResource(R.string.add_pets_name_placeholder),
        testTag = AddPetsScreenTestTags.NAME_INPUT,
        maxLength = Pet.MAX_NAME_LENGTH,
    )
    SectionLabel(R.string.add_pets_animal_section)
    ChipFlow {
      Species.entries.forEach { species ->
        FormChip(
            text = stringResource(species.labelRes()),
            selected = state.species == species,
            role = Role.RadioButton,
            testTag = AddPetsScreenTestTags.speciesChip(species),
            onClick = { onSpeciesSelect(species) },
        )
      }
    }
  }
  FormCard {
    SectionLabel(R.string.add_pets_photo_section)
    PetPhotoPicker(
        photoUris = state.photoUris,
        canAddPhoto = state.canAddPhoto,
        onPhotoAdded = onPhotoAdd,
        onPhotoRemoved = onPhotoRemove,
        onPhotoError = onPhotoError,
        isSaving = state.isSaving,
    )
  }
  // The details card is tighter than the others in the Figma
  FormCard(spacing = 8.dp) {
    SectionLabel(R.string.add_pets_description_section)
    FormField(
        value = state.description,
        onValueChange = onDescriptionChange,
        placeholder = stringResource(R.string.add_pets_description_placeholder),
        testTag = AddPetsScreenTestTags.DESCRIPTION_INPUT,
        singleLine = false,
        minHeight = 52.dp,
        maxLength = Pet.MAX_NOTE_LENGTH,
    )
    SectionLabel(R.string.add_pets_characteristics_section)
    ChipFlow {
      Behavior.entries.forEach { behavior ->
        FormChip(
            text = stringResource(behavior.labelRes()),
            selected = behavior in state.behaviors,
            role = Role.Checkbox,
            testTag = AddPetsScreenTestTags.behaviorChip(behavior),
            onClick = { onBehaviorToggle(behavior) },
        )
      }
    }
  }
}

/**
 * Back, [title], the [subtitle], and "Skip" when [showSkip] (during onboarding, on the first page).
 * Opened from Home, Back is enough to leave without adding a pet.
 */
@Composable
private fun AddPetsHeader(
    title: String,
    subtitle: String,
    showSkip: Boolean,
    isSaving: Boolean,
    onBackClick: () -> Unit,
    onSkipClick: () -> Unit,
) {
  Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
  ) {
    SpottedBackButton(onClick = onBackClick, testTag = AddPetsScreenTestTags.BACK_BUTTON)
    Column(Modifier.weight(1f)) {
      Text(title, style = jakarta(23, 31f, 800, SpottedTheme.colors.ink))
      Text(subtitle, style = jakarta(12, 16f, 500, SpottedTheme.colors.textSecondary))
    }
    if (showSkip) {
      Text(
          stringResource(R.string.add_pets_skip),
          style = jakarta(14, 18f, 700, SpottedTheme.colors.blueText),
          modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = !isSaving, role = Role.Button, onClick = onSkipClick)
                  .padding(horizontal = 8.dp, vertical = 6.dp)
                  .testTag(AddPetsScreenTestTags.SKIP_BUTTON),
      )
    }
  }
}

/** The pages of the form as a bar in [STEP_COUNT] parts, filled up to [step] (1 is the first). */
@Composable
private fun StepBar(step: Int) {
  Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier =
          Modifier.fillMaxWidth()
              .semantics {
                progressBarRangeInfo =
                    ProgressBarRangeInfo(step.toFloat(), 0f..STEP_COUNT.toFloat())
              }
              .testTag(AddPetsScreenTestTags.STEP_BAR),
  ) {
    repeat(STEP_COUNT) { index ->
      Box(
          Modifier.weight(1f)
              .height(4.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(
                  if (index < step) SpottedTheme.colors.blue else SpottedTheme.colors.greyTint
              )
      )
    }
  }
}

@Composable
internal fun FormCard(spacing: Dp = 10.dp, content: @Composable () -> Unit) {
  Column(
      verticalArrangement = Arrangement.spacedBy(spacing),
      modifier =
          Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(SpottedTheme.colors.surface)
              .padding(16.dp),
  ) {
    content()
  }
}

@Composable
internal fun SectionLabel(resourceId: Int) {
  Text(stringResource(resourceId), style = sectionLabelStyle)
}

@Composable
private fun AddPetsMessage.resolve(): String =
    when (this) {
      is AddPetsMessage.Resource -> stringResource(id, *arguments.toTypedArray())
    }

@Composable
internal fun ChipFlow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = modifier.fillMaxWidth(),
  ) {
    content()
  }
}

@Composable
internal fun FormChip(
    text: String,
    selected: Boolean,
    role: Role,
    testTag: String,
    onClick: () -> Unit,
) {
  val shape = RoundedCornerShape(100.dp)
  val selection =
      if (role == Role.Checkbox) {
        Modifier.toggleable(value = selected, role = role, onValueChange = { onClick() })
      } else {
        Modifier.selectable(selected = selected, role = role, onClick = onClick)
      }
  Text(
      text,
      style =
          if (selected) jakarta(13, 16f, 700, SpottedTheme.colors.blueText)
          else jakarta(13, 16f, 600, SpottedTheme.colors.inkSoft),
      modifier =
          Modifier.clip(shape)
              .background(
                  if (selected) SpottedTheme.colors.blueTint
                  else SpottedTheme.colors.inputBackground
              )
              .then(
                  if (selected) Modifier.border(1.5.dp, SpottedTheme.colors.blue, shape)
                  else Modifier
              )
              .then(selection)
              .padding(horizontal = 12.dp, vertical = 7.dp)
              .testTag(testTag),
  )
}

/**
 * A text field of the pet forms. With a [maxLength], a counter ("12/100") under it, tagged
 * [counterTag], shows how much is left. Cutting the text is up to the ViewModel.
 */
@Composable
internal fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    singleLine: Boolean = true,
    minHeight: Dp = 42.dp,
    width: Dp? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    maxLength: Int? = null,
) {
  Column(
      horizontalAlignment = Alignment.End,
      modifier = if (width == null) Modifier.fillMaxWidth() else Modifier.width(width),
  ) {
    FormTextField(value, onValueChange, placeholder, testTag, singleLine, minHeight, keyboardType)
    if (maxLength != null) {
      Text(
          stringResource(R.string.pet_field_counter, value.length, maxLength),
          style = fieldCounterStyle,
          modifier = Modifier.padding(top = 4.dp, end = 4.dp).testTag(counterTag(testTag)),
      )
    }
  }
}

/** Test tag of the counter of the [FormField] tagged [fieldTag]. */
internal fun counterTag(fieldTag: String) = "${fieldTag}_counter"

@Composable
private fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    singleLine: Boolean,
    minHeight: Dp,
    keyboardType: KeyboardType,
) {
  BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = singleLine,
      textStyle = fieldTextStyle,
      keyboardOptions =
          KeyboardOptions(
              capitalization = KeyboardCapitalization.Sentences,
              keyboardType = keyboardType,
          ),
      modifier = Modifier.fillMaxWidth().testTag(testTag),
      decorationBox = { innerTextField ->
        Box(
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = minHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SpottedTheme.colors.inputBackground)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
          if (value.isEmpty()) Text(placeholder, style = fieldPlaceholderStyle)
          innerTextField()
        }
      },
  )
}

/**
 * The main button ([primaryText], "Save & continue" by default), enabled by [primaryEnabled], and
 * "Save and add another pet" under it.
 */
@Composable
private fun AddPetsFooter(
    state: AddPetsUiState,
    onPrimaryClick: () -> Unit,
    onAddAnotherClick: () -> Unit,
    primaryEnabled: Boolean,
    @StringRes primaryText: Int = R.string.add_pets_save_and_continue,
    primaryTestTag: String = AddPetsScreenTestTags.SAVE_AND_CONTINUE_BUTTON,
) {
  Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth(),
  ) {
    Button(
        onClick = onPrimaryClick,
        enabled = primaryEnabled,
        shape = RoundedCornerShape(14.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = SpottedTheme.colors.blue,
                contentColor = SpottedTheme.colors.onAccent,
                disabledContainerColor = SpottedTheme.colors.blue.copy(alpha = 0.4f),
                disabledContentColor = SpottedTheme.colors.onAccent,
            ),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag(primaryTestTag),
    ) {
      if (state.isSaving) {
        CircularProgressIndicator(
            color = SpottedTheme.colors.onAccent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp).testTag(AddPetsScreenTestTags.LOADER),
        )
      } else {
        Text(
            stringResource(primaryText),
            style = jakarta(15, 20f, 700, SpottedTheme.colors.onAccent),
        )
      }
    }
    TextButton(
        onClick = onAddAnotherClick,
        enabled = state.canSave,
        modifier = Modifier.testTag(AddPetsScreenTestTags.ADD_ANOTHER_BUTTON),
    ) {
      val color = SpottedTheme.colors.blueText.copy(alpha = if (state.canSave) 1f else 0.4f)
      Text(stringResource(R.string.add_pets_add_another), style = jakarta(15, 20f, 600, color))
    }
  }
}

/**
 * Stateful entry point of the Add pets screen.
 *
 * Collects the [AddPetsViewModel] state, forwards user input to it, and calls [onDone] once the
 * step ends (after "Save & continue" or "Skip").
 */
@Composable
fun AddPetsScreen(
    viewModel: AddPetsViewModel = viewModel(factory = AddPetsViewModel.Factory),
    onBack: () -> Unit = {},
    onDone: () -> Unit = {},
    isOnboarding: Boolean = true,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  val currentOnDone by rememberUpdatedState(onDone)
  LaunchedEffect(state.isDone) {
    if (state.isDone) {
      viewModel.onDoneHandled()
      currentOnDone()
    }
  }
  // The system Back on the details page goes back to the first page, like the top Back button
  BackHandler(enabled = state.step == AddPetsStep.DETAILS, onBack = viewModel::backToBasics)

  AddPetsContent(
      state = state,
      isOnboarding = isOnboarding,
      onBackClick = onBack,
      onSkipClick = viewModel::skip,
      onNameChange = viewModel::onNameChanged,
      onSpeciesSelect = viewModel::onSpeciesChanged,
      onPhotoAdd = viewModel::onPhotoAdded,
      onPhotoRemove = viewModel::onPhotoRemoved,
      onDescriptionChange = viewModel::onDescriptionChanged,
      onBehaviorToggle = viewModel::onBehaviorToggled,
      onSaveAndContinueClick = viewModel::continueToDetails,
      onAddAnotherClick = viewModel::savePet,
      onPhotoError = viewModel::onPhotoPickerError,
      onBreedSelect = viewModel::onBreedIdChanged,
      onBirthYearChange = viewModel::onBirthYearChanged,
      onDetailsChange = viewModel::onDetailsChanged,
      onBackToBasicsClick = viewModel::backToBasics,
      onSavePetClick = viewModel::finish,
  )
}
