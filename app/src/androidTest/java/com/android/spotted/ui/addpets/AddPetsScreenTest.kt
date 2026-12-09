// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.addpets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.R
import com.android.spotted.model.Pet.Behavior
import com.android.spotted.model.Pet.Lifestyle
import com.android.spotted.model.Pet.Microchipped
import com.android.spotted.model.Pet.Neutered
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepositoryLocal
import com.android.spotted.model.Pet.PetSize
import com.android.spotted.model.Pet.Sex
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.User
import com.android.spotted.model.photo.FakePhotoRepository
import com.android.spotted.ui.components.PetDetailsInput
import com.android.spotted.ui.theme.LightSpottedColors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AddPetsScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val names = mutableListOf<String>()
  private val speciesSelected = mutableListOf<Species>()
  private val descriptions = mutableListOf<String>()
  private val behaviorsToggled = mutableListOf<Behavior>()
  private val birthYears = mutableListOf<Int?>()
  private val detailsChanged = mutableListOf<PetDetailsInput>()
  private var backClicks = 0
  private var skipClicks = 0
  private var saveAndContinueClicks = 0
  private var addAnotherClicks = 0
  private var backToBasicsClicks = 0
  private var savePetClicks = 0

  private fun setContent(state: AddPetsUiState) {
    composeTestRule.setContent { FormContent(state) }
  }

  /** The form in [state], counting the callbacks. */
  @Composable
  private fun FormContent(state: AddPetsUiState, isOnboarding: Boolean = true) {
    AddPetsContent(
        state = state,
        onBackClick = { backClicks++ },
        onSkipClick = { skipClicks++ },
        onNameChange = { names += it },
        onSpeciesSelect = { speciesSelected += it },
        onPhotoAdd = {},
        onPhotoRemove = {},
        onDescriptionChange = { descriptions += it },
        onBehaviorToggle = { behaviorsToggled += it },
        onSaveAndContinueClick = { saveAndContinueClicks++ },
        onAddAnotherClick = { addAnotherClicks++ },
        onBirthYearChange = { birthYears += it },
        onDetailsChange = { detailsChanged += it },
        onBackToBasicsClick = { backToBasicsClicks++ },
        onSavePetClick = { savePetClicks++ },
        isOnboarding = isOnboarding,
    )
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag)

  private fun saveAndContinue() = node(AddPetsScreenTestTags.SAVE_AND_CONTINUE_BUTTON)

  private fun addAnother() = node(AddPetsScreenTestTags.ADD_ANOTHER_BUTTON)

  private fun stepBar() = node(AddPetsScreenTestTags.STEP_BAR)

  /** The colours drawn in the middle of the two parts of the step bar. */
  private fun stepBarColors(): List<Color> {
    val pixels = stepBar().captureToImage().toPixelMap()
    return listOf(1, 3).map { quarter -> pixels[pixels.width * quarter / 4, pixels.height / 2] }
  }

  private val completeForm = AddPetsUiState(name = "Rex", species = Species.DOG)

  // ---------- Stateless content ----------

  @Test
  fun emptyForm_showsAllSections_andCanContinueWithoutAPet() {
    setContent(AddPetsUiState())

    listOf(
            AddPetsScreenTestTags.BACK_BUTTON,
            AddPetsScreenTestTags.SKIP_BUTTON,
            AddPetsScreenTestTags.NAME_INPUT,
            AddPetsScreenTestTags.speciesChip(Species.DOG),
            PetPhotoPickerTestTags.ADD_BUTTON,
            AddPetsScreenTestTags.DESCRIPTION_INPUT,
            AddPetsScreenTestTags.behaviorChip(Behavior.FEARFUL_OF_STRANGERS),
        )
        .forEach { node(it).performScrollTo().assertIsDisplayed() }
    saveAndContinue().assertIsDisplayed().assertIsEnabled()
    addAnother().assertIsDisplayed().assertIsNotEnabled()
    node(AddPetsScreenTestTags.ADDED_PETS).assertDoesNotExist()
    node(AddPetsScreenTestTags.ERROR_MESSAGE).assertDoesNotExist()
  }

  @Test
  fun incompleteForm_disablesBothSaveButtons() {
    setContent(AddPetsUiState(description = "Brown dog"))

    saveAndContinue().assertIsNotEnabled()
    addAnother().assertIsNotEnabled()
  }

  @Test
  fun completeForm_enablesBothSaveButtons_andClicksCallTheirCallbacks() {
    setContent(completeForm)

    saveAndContinue().assertIsEnabled().performClick()
    addAnother().assertIsEnabled().performClick()

    assertEquals(1, saveAndContinueClicks)
    assertEquals(1, addAnotherClicks)
  }

  @Test
  fun addAnother_isATextButton_onBothPages() {
    var state by mutableStateOf(completeForm)
    composeTestRule.setContent { FormContent(state) }

    addAnother().assertTextEquals("Save and add another pet").assertIsEnabled()

    state = completeForm.copy(step = AddPetsStep.DETAILS)
    addAnother().assertTextEquals("Save and add another pet").assertIsEnabled().performClick()
    assertEquals(1, addAnotherClicks)
  }

  @Test
  fun stepBar_followsThePage() {
    var state by mutableStateOf(completeForm)
    composeTestRule.setContent { FormContent(state) }

    stepBar().assertIsDisplayed().assertRangeInfoEquals(ProgressBarRangeInfo(1f, 0f..2f))
    assertEquals(listOf(LightSpottedColors.blue, LightSpottedColors.greyTint), stepBarColors())
    composeTestRule.onNodeWithText("Step 1 of 2 · you can edit it later").assertIsDisplayed()

    state = completeForm.copy(step = AddPetsStep.DETAILS)
    stepBar().assertIsDisplayed().assertRangeInfoEquals(ProgressBarRangeInfo(2f, 0f..2f))
    assertEquals(listOf(LightSpottedColors.blue, LightSpottedColors.blue), stepBarColors())
    composeTestRule.onNodeWithText("Step 2 of 2 · all optional, helps finders").assertIsDisplayed()
  }

  @Test
  fun savingState_showsLoader_andDisablesButtonsAndSkip() {
    setContent(completeForm.copy(isSaving = true))

    node(AddPetsScreenTestTags.LOADER).assertIsDisplayed()
    node(PetPhotoPickerTestTags.ADD_BUTTON).performScrollTo().assertIsNotEnabled()
    saveAndContinue().assertIsNotEnabled()
    addAnother().assertIsNotEnabled()
    node(AddPetsScreenTestTags.SKIP_BUTTON).assertIsNotEnabled()
  }

  @Test
  fun skipAndBack_callTheirCallbacks() {
    setContent(AddPetsUiState())

    node(AddPetsScreenTestTags.SKIP_BUTTON).performClick()
    node(AddPetsScreenTestTags.BACK_BUTTON).performClick()

    assertEquals(1, skipClicks)
    assertEquals(1, backClicks)
  }

  @Test
  fun speciesChips_showSelection_andReportClicks() {
    setContent(AddPetsUiState(species = Species.CAT))

    node(AddPetsScreenTestTags.speciesChip(Species.CAT)).assertIsSelected()
    node(AddPetsScreenTestTags.speciesChip(Species.DOG)).assertIsNotSelected()
    node(AddPetsScreenTestTags.speciesChip(Species.OTHER)).assertIsNotSelected()

    node(AddPetsScreenTestTags.speciesChip(Species.DOG)).performClick()

    assertEquals(listOf(Species.DOG), speciesSelected)
  }

  @Test
  fun behaviorChips_showSelection_andReportToggles() {
    setContent(AddPetsUiState(behaviors = setOf(Behavior.STRESSED_IN_CROWDS)))

    node(AddPetsScreenTestTags.behaviorChip(Behavior.STRESSED_IN_CROWDS))
        .performScrollTo()
        .assertIsOn()
    node(AddPetsScreenTestTags.behaviorChip(Behavior.FEARFUL_OF_STRANGERS))
        .performScrollTo()
        .assertIsOff()
        .performClick()

    assertEquals(listOf(Behavior.FEARFUL_OF_STRANGERS), behaviorsToggled)
  }

  @Test
  fun nameAndDescription_showHowManyCharactersAreLeft() {
    setContent(AddPetsUiState(name = "Rex", description = ""))

    node(counterTag(AddPetsScreenTestTags.NAME_INPUT)).assertTextEquals("3/${Pet.MAX_NAME_LENGTH}")
    node(counterTag(AddPetsScreenTestTags.DESCRIPTION_INPUT))
        .performScrollTo()
        .assertTextEquals("0/${Pet.MAX_NOTE_LENGTH}")
  }

  @Test
  fun typingInTheFields_callsTheirCallbacks() {
    setContent(AddPetsUiState())

    node(AddPetsScreenTestTags.NAME_INPUT).performTextInput("Rex")
    node(AddPetsScreenTestTags.DESCRIPTION_INPUT).performScrollTo().performTextInput("Brown")

    // The state is fixed in this test, so a field may report its unchanged value again when it
    // loses focus: only the first value is the typed text.
    assertEquals("Rex", names.first())
    assertEquals("Brown", descriptions.first())
  }

  // ---------- Details page (Figma 03c) ----------

  private val detailsPage = completeForm.copy(step = AddPetsStep.DETAILS)

  private fun detailChip(value: Enum<*>) =
      node(PetDetailsSectionTestTags.chip(AddPetsScreenTestTags.DETAILS_TAG_PREFIX, value))
          .performScrollTo()

  @Test
  fun detailsPage_eachChipSendsItsOwnDetail() {
    setContent(detailsPage)

    detailChip(Sex.MALE).performClick()
    detailChip(PetSize.LARGE).performClick()
    detailChip(Neutered.YES).performClick()
    detailChip(Microchipped.NO).performClick()
    detailChip(Lifestyle.OUTDOOR_ONLY).performClick()

    // Neutered and microchipped get different answers, so a chip wired to the other row fails
    assertEquals(
        listOf(
            PetDetailsInput(sex = Sex.MALE),
            PetDetailsInput(size = PetSize.LARGE),
            PetDetailsInput(neutered = Neutered.YES),
            PetDetailsInput(microchipped = Microchipped.NO),
            PetDetailsInput(lifestyle = Lifestyle.OUTDOOR_ONLY),
        ),
        detailsChanged,
    )
  }

  @Test
  fun detailsPage_typingTheBirthYear_sendsItAsANumber() {
    setContent(detailsPage)

    node(PetDetailsSectionTestTags.birthYearInput(AddPetsScreenTestTags.DETAILS_TAG_PREFIX))
        .performScrollTo()
        .performTextInput("2022")

    assertEquals(2022, birthYears.first())
  }

  @Test
  fun detailsPage_showsWhyTheBirthYearIsRefused() {
    setContent(
        detailsPage.copy(
            birthYear = 1900,
            birthYearError =
                AddPetsMessage.Resource(R.string.add_pets_birth_year_invalid, listOf(1950, 2026)),
        )
    )

    node(PetDetailsSectionTestTags.birthYearError(AddPetsScreenTestTags.DETAILS_TAG_PREFIX))
        .performScrollTo()
        .assertTextEquals("Enter a birth year between 1950 and 2026")
  }

  @Test
  fun firstPage_aRefusedBirthYear_stillLetsTheUserContinue() {
    setContent(
        completeForm.copy(
            birthYear = 1800,
            birthYearError =
                AddPetsMessage.Resource(R.string.add_pets_birth_year_invalid, listOf(1950, 2026)),
        )
    )

    node(AddPetsScreenTestTags.SAVE_AND_CONTINUE_BUTTON).assertIsEnabled().performClick()

    assertEquals(1, saveAndContinueClicks)
  }

  @Test
  fun detailsPage_backGoesToTheFirstPage_insteadOfLeaving() {
    setContent(detailsPage)

    node(AddPetsScreenTestTags.BACK_BUTTON).performClick()

    // Leaving the whole form here would lose the pet typed on the first page
    assertEquals(1, backToBasicsClicks)
    assertEquals(0, backClicks)
  }

  @Test
  fun detailsPage_savePetSaves_andSkipIsGone() {
    setContent(detailsPage)

    node(AddPetsScreenTestTags.SAVE_PET_BUTTON).performClick()

    assertEquals(1, savePetClicks)
    assertEquals(0, saveAndContinueClicks)
    // Skip would end the step and drop the pet typed on the first page
    node(AddPetsScreenTestTags.SKIP_BUTTON).assertDoesNotExist()
  }

  @Test
  fun addedPets_areListed() {
    val rex = Pet(id = "1", ownerId = "owner-1", name = "Rex", species = Species.DOG)
    val milo = Pet(id = "2", ownerId = "owner-1", name = "Milo", species = Species.CAT)
    setContent(AddPetsUiState(addedPets = listOf(rex, milo)))

    node(AddPetsScreenTestTags.ADDED_PETS).assertTextEquals("Added: Rex, Milo")
  }

  @Test
  fun localizedErrorMessage_isShown() {
    setContent(
        completeForm.copy(
            errorMessage = AddPetsMessage.Resource(com.android.spotted.R.string.add_pets_save_error)
        )
    )

    val context = InstrumentationRegistry.getInstrumentation().targetContext
    node(AddPetsScreenTestTags.ERROR_MESSAGE)
        .assertTextEquals(context.getString(R.string.add_pets_save_error))
  }

  @Test
  fun startedPetWithoutAnimal_explainsWhyItCannotBeSaved() {
    setContent(AddPetsUiState(name = "Rex"))

    node(AddPetsScreenTestTags.ERROR_MESSAGE).assertTextEquals("Choose an animal to save Rex")
    addAnother().assertIsNotEnabled()
  }

  @Test
  fun photos_areAllShownWhenChosen() {
    setContent(completeForm.copy(photoUris = listOf("content://test/1", "content://test/2")))

    node(PetPhotoPickerTestTags.preview(0)).performScrollTo().assertIsDisplayed()
    node(PetPhotoPickerTestTags.preview(1)).assertIsDisplayed()
    node(PetPhotoPickerTestTags.ADD_BUTTON).assertExists()
  }

  @Test
  fun photos_atTheLimit_hideTheAddButton() {
    setContent(completeForm.copy(photoUris = List(Pet.MAX_PHOTOS) { "content://test/$it" }))

    node(PetPhotoPickerTestTags.LIMIT_MESSAGE).performScrollTo().assertIsDisplayed()
    node(PetPhotoPickerTestTags.ADD_BUTTON).assertDoesNotExist()
  }

  // ---------- Screen wired to the ViewModel ----------

  private val user = User(uid = "owner-1", email = "jamie@example.com")

  private fun viewModel() = AddPetsViewModel(user, PetRepositoryLocal(), FakePhotoRepository())

  /** Names of the pets saved so far: the ViewModel only lists a pet once the save succeeded. */
  private fun AddPetsViewModel.savedNames() = uiState.value.addedPets.map { it.name }

  @Test
  fun addPetsScreen_withViewModel_removesTheChosenPhoto() {
    val viewModel = viewModel()
    composeTestRule.setContent { AddPetsScreen(viewModel = viewModel) }
    composeTestRule.runOnIdle {
      viewModel.onPhotoAdded("content://test/1")
      viewModel.onPhotoAdded("content://test/2")
    }

    node(PetPhotoPickerTestTags.removeButton(0)).performScrollTo().performClick()

    node(PetPhotoPickerTestTags.preview(1)).assertDoesNotExist()
    assertEquals(listOf("content://test/2"), viewModel.uiState.value.photoUris)
  }

  @Test
  fun addPetsScreen_withViewModel_addsSeveralPets() {
    val viewModel = viewModel()
    composeTestRule.setContent { AddPetsScreen(viewModel = viewModel) }

    node(AddPetsScreenTestTags.NAME_INPUT).performTextInput("Rex")
    node(AddPetsScreenTestTags.speciesChip(Species.DOG)).performClick()
    addAnother().performClick()
    composeTestRule.waitUntil { viewModel.savedNames() == listOf("Rex") }

    // The form is cleared for the next pet, and the saved one is listed
    node(AddPetsScreenTestTags.ADDED_PETS).assertTextEquals("Added: Rex")
    addAnother().assertIsNotEnabled()

    node(AddPetsScreenTestTags.NAME_INPUT).performScrollTo().performTextInput("Milo")
    node(AddPetsScreenTestTags.speciesChip(Species.CAT)).performClick()
    addAnother().performClick()
    composeTestRule.waitUntil { viewModel.savedNames() == listOf("Rex", "Milo") }
  }

  @Test
  fun addPetsScreen_withViewModel_savesThePetWithTheDetailsOfThe2ndPage() {
    val repository = PetRepositoryLocal()
    val viewModel = AddPetsViewModel(user, repository, FakePhotoRepository())
    var doneCalls = 0
    composeTestRule.setContent { AddPetsScreen(viewModel = viewModel, onDone = { doneCalls++ }) }

    node(AddPetsScreenTestTags.NAME_INPUT).performTextInput("Rex")
    node(AddPetsScreenTestTags.speciesChip(Species.DOG)).performClick()
    saveAndContinue().performClick()
    node(PetDetailsSectionTestTags.chip(AddPetsScreenTestTags.DETAILS_TAG_PREFIX, PetSize.LARGE))
        .performScrollTo()
        .performClick()
    node(AddPetsScreenTestTags.SAVE_PET_BUTTON).performClick()
    composeTestRule.waitUntil { doneCalls == 1 }

    val saved = runBlocking { repository.getPetsByOwner(user.uid).getOrThrow() }.single()
    assertEquals("Rex", saved.name)
    assertEquals(PetSize.LARGE, saved.size)
  }

  @Test
  fun addPetsScreen_callsOnDoneOnce_evenWhenShownAgain() {
    val viewModel = viewModel()
    var doneCalls = 0
    var isShown by mutableStateOf(true)
    composeTestRule.setContent {
      if (isShown) AddPetsScreen(viewModel = viewModel, onDone = { doneCalls++ })
    }

    node(AddPetsScreenTestTags.SKIP_BUTTON).performClick()
    composeTestRule.waitUntil { doneCalls == 1 }

    // Simulates coming back to this screen: it is composed again.
    isShown = false
    composeTestRule.waitForIdle()
    isShown = true
    composeTestRule.waitForIdle()

    assertEquals(1, doneCalls)
  }

  @Test
  fun openedFromHome_hidesSkip_andKeepsTheSteps() {
    composeTestRule.setContent { FormContent(AddPetsUiState(), isOnboarding = false) }

    node(AddPetsScreenTestTags.SKIP_BUTTON).assertDoesNotExist()
    // The steps are the two pages of this form, whether it is part of the onboarding or not
    stepBar().assertIsDisplayed()
    composeTestRule.onNodeWithText("Step 1 of 2 · you can edit it later").assertIsDisplayed()
  }
}
