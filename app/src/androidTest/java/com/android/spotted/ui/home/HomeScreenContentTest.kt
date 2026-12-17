// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** UI tests for the stateless [HomeScreenContent], with hand-built states. */
class HomeScreenContentTest {
  private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

  @get:Rule val composeTestRule = createComposeRule()

  /** Number of times each callback was called, by name. */
  private val clicks = mutableMapOf<String, Int>()

  private fun click(name: String): () -> Unit = { clicks[name] = (clicks[name] ?: 0) + 1 }

  private fun setContent(state: HomeUiState) {
    composeTestRule.setContent {
      HomeScreenContent(
          state = state,
          onReportMissingClick = click("report"),
          onRetryClick = click("retry"),
          onAddPetClick = click("addPet"),
          onPetClick = { petId -> clicks["pet:$petId"] = (clicks["pet:$petId"] ?: 0) + 1 },
          onSettingsClick = click("settings"),
          onNotificationsClick = click("notifications"),
          onMapClick = click("map"),
          onCameraClick = click("camera"),
          onProfileClick = click("profile"),
          onScanTagClick = click("scanTag"),
      )
    }
  }

  private fun node(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)

  /** Scrolls the lazy Home list until the node tagged [tag] is composed, then returns it. */
  private fun scrollTo(tag: String): SemanticsNodeInteraction {
    composeTestRule.onNodeWithTag(HomeScreenTestTags.BODY).performScrollToNode(hasTestTag(tag))
    return node(tag)
  }

  /** The text [name] inside the card of [pet]. */
  private fun nameInCard(name: String, pet: Pet) =
      composeTestRule.onNode(
          hasText(name) and hasAnyAncestor(hasTestTag(HomeScreenTestTags.petCard(pet.id))),
          useUnmergedTree = true,
      )

  @Test
  fun allPetsAreListed_eachInItsOwnCard_underOneTitle() {
    setContent(HomeUiState(pets = HomeSection(listOf(LUNA, REX))))

    scrollTo(HomeScreenTestTags.petCard(LUNA.id)).assertIsDisplayed()
    scrollTo(HomeScreenTestTags.petCard(REX.id)).assertIsDisplayed()
    nameInCard("Luna", LUNA).assertExists()
    nameInCard("Rex", REX).assertExists()
    composeTestRule
        .onAllNodesWithText(resources.getString(HomeScreenTexts.PETS_TITLE))
        .assertCountEquals(1)
    node(HomeScreenTestTags.PETS_EMPTY).assertDoesNotExist()
  }

  @Test
  fun noPets_showsTheTitleAndTheEmptyState() {
    setContent(HomeUiState(pets = HomeSection()))

    node(HomeScreenTestTags.PETS_TITLE)
        .assertTextEquals(resources.getString(HomeScreenTexts.PETS_TITLE))
    scrollTo(HomeScreenTestTags.PETS_EMPTY)
        .assertTextEquals(resources.getString(HomeScreenTexts.NO_PETS))
  }

  @Test
  fun petCard_opensThatPet() {
    setContent(HomeUiState(pets = HomeSection(listOf(LUNA))))

    scrollTo(HomeScreenTestTags.petCard(LUNA.id)).performClick()

    assertEquals(1, clicks["pet:${LUNA.id}"])
  }

  @Test
  fun petCard_ignoresRepeatedTapsUntilHomeResumes() {
    setContent(HomeUiState(pets = HomeSection(listOf(LUNA))))
    val card = scrollTo(HomeScreenTestTags.petCard(LUNA.id))

    card.performClick()
    card.performClick()

    assertEquals(1, clicks["pet:${LUNA.id}"])
  }

  @Test
  fun addPetButton_isShownWithOrWithoutPets_andCallsBack() {
    setContent(HomeUiState(pets = HomeSection(listOf(LUNA))))

    scrollTo(HomeScreenTestTags.ADD_PET_BUTTON).performClick()

    assertEquals(1, clicks["addPet"])
  }

  @Test
  fun petsLoading_showsTheLoader_andNoEmptyState() {
    setContent(HomeUiState(pets = HomeSection(isLoading = true)))

    node(HomeScreenTestTags.PETS_LOADER).assertExists()
    node(HomeScreenTestTags.PETS_EMPTY).assertDoesNotExist()
  }

  @Test
  fun refreshWithPetsShown_keepsThePets_andShowsNoLoader() {
    setContent(HomeUiState(pets = HomeSection(listOf(LUNA), isLoading = true)))

    scrollTo(HomeScreenTestTags.petCard(LUNA.id)).assertIsDisplayed()
    node(HomeScreenTestTags.PETS_LOADER).assertDoesNotExist()
  }

  @Test
  fun petsError_showsTheError_andNoEmptyState() {
    setContent(HomeUiState(pets = HomeSection(errorMessage = HomeViewModel.PETS_LOAD_FAILED)))

    scrollTo(HomeScreenTestTags.PETS_ERROR).assertTextEquals(PETS_ERROR)
    node(HomeScreenTestTags.PETS_EMPTY).assertDoesNotExist()
  }

  @Test
  fun failedRefresh_keepsThePets_andShowsTheErrorUnderThem() {
    setContent(
        HomeUiState(pets = HomeSection(listOf(LUNA), errorMessage = HomeViewModel.PETS_LOAD_FAILED))
    )

    scrollTo(HomeScreenTestTags.petCard(LUNA.id)).assertIsDisplayed()
    scrollTo(HomeScreenTestTags.PETS_ERROR).assertTextEquals(PETS_ERROR)
  }

  @Test
  fun offlineAlerts_showBannerAndRetryReloads() {
    setContent(HomeUiState(isOffline = true))

    scrollTo(HomeScreenTestTags.OFFLINE_BANNER).assertIsDisplayed()
    composeTestRule
        .onNodeWithText(resources.getString(HomeScreenTexts.OFFLINE_ALERTS))
        .assertIsDisplayed()
    scrollTo(HomeScreenTestTags.OFFLINE_RETRY).performClick()

    assertEquals(1, clicks["retry"])
  }

  @Test
  fun retry_callsItsCallback() {
    setContent(HomeUiState(pets = HomeSection(errorMessage = HomeViewModel.PETS_LOAD_FAILED)))

    scrollTo(HomeScreenTestTags.PETS_RETRY).performClick()

    assertEquals(1, clicks["retry"])
  }

  @Test
  fun header_greetsTheUserByName() {
    setContent(HomeUiState(userName = "Rayen"))

    composeTestRule.onNodeWithText("Hey Rayen").assertIsDisplayed()
  }

  @Test
  fun header_withAFullName_greetsByFirstNameOnly() {
    setContent(HomeUiState(userName = "Rayen ELAFRIT"))

    composeTestRule.onNodeWithText("Hey Rayen").assertIsDisplayed()
  }

  @Test
  fun header_withoutAName_saysHey() {
    setContent(HomeUiState(userName = ""))

    composeTestRule.onNodeWithText("Hey").assertIsDisplayed()
  }

  @Test
  fun screenError_isShown() {
    setContent(HomeUiState(errorMessage = HomeViewModel.NOT_SIGNED_IN))

    node(HomeScreenTestTags.ERROR_MESSAGE).assertTextEquals(NOT_SIGNED_IN)
  }

  @Test
  fun headerButtons_callTheirCallbacks() {
    setContent(HomeUiState())

    node(HomeScreenTestTags.SCAN_TAG_BUTTON).performClick()
    node(HomeScreenTestTags.SETTINGS_BUTTON).performClick()
    node(HomeScreenTestTags.NOTIFICATIONS_BUTTON).performClick()

    assertEquals(1, clicks["scanTag"])
    assertEquals(1, clicks["settings"])
    assertEquals(1, clicks["notifications"])
  }

  @Test
  fun scanTagButton_hasItsContentDescription() {
    setContent(HomeUiState())

    // The NFC icon of the header is only an icon: accessibility services read what it does
    composeTestRule
        .onNodeWithContentDescription(resources.getString(HomeScreenTexts.SCAN_TAG))
        .assertIsDisplayed()
  }

  @Test
  fun tabs_callTheirCallbacks_andHomeIsSelected() {
    setContent(HomeUiState())

    node(HomeScreenTestTags.TAB_BAR).assertIsDisplayed()
    node(HomeScreenTestTags.TAB_HOME).assertIsSelected()
    node(HomeScreenTestTags.TAB_MAP).assertIsNotSelected().performClick()
    node(HomeScreenTestTags.TAB_CAMERA).performClick()
    node(HomeScreenTestTags.TAB_PROFILE).performClick()

    assertEquals(1, clicks["map"])
    assertEquals(1, clicks["camera"])
    assertEquals(1, clicks["profile"])
  }

  @Test
  fun tabBar_activeTabShowsItsName_andTheOthersAreDescribedIcons() {
    setContent(HomeUiState())

    // Only the selected tab shows its name
    composeTestRule
        .onNode(
            hasText("Home") and hasAnyAncestor(hasTestTag(HomeScreenTestTags.TAB_HOME)),
            useUnmergedTree = true,
        )
        .assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Map").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("Report").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("Profile").assertCountEquals(0)
    // The other tabs are icons that accessibility services can still name
    composeTestRule.onNodeWithTag(HomeScreenTestTags.TAB_MAP).assertContentDescriptionEquals("Map")
    composeTestRule
        .onNodeWithTag(HomeScreenTestTags.TAB_CAMERA)
        .assertContentDescriptionEquals("Report a sighting")
    composeTestRule
        .onNodeWithTag(HomeScreenTestTags.TAB_PROFILE)
        .assertContentDescriptionEquals("Profile")
  }

  /**
   * Opens Home with [pets] and checks that "Report my pet missing" is visible without scrolling and
   * opens Report missing. The pets card is in the header above the button, so each of its states
   * changes the header height.
   */
  private fun assertReportMissingShownWithoutScrolling(pets: HomeSection<Pet>) {
    setContent(HomeUiState(pets = pets))

    node(HomeScreenTestTags.REPORT_MISSING_BUTTON).assertIsDisplayed().performClick()
    composeTestRule
        .onNodeWithText(resources.getString(HomeScreenTexts.REPORT_MISSING))
        .assertIsDisplayed()

    assertEquals(1, clicks["report"])
  }

  @Test
  fun reportMissingButton_isShownWithoutScrolling_withPets() =
      assertReportMissingShownWithoutScrolling(HomeSection(listOf(LUNA, REX)))

  @Test
  fun reportMissingButton_isShownWithoutScrolling_whilePetsLoad() =
      assertReportMissingShownWithoutScrolling(HomeSection(isLoading = true))

  @Test
  fun reportMissingButton_isShownWithoutScrolling_whenPetsFailToLoad() =
      assertReportMissingShownWithoutScrolling(
          HomeSection(errorMessage = HomeViewModel.PETS_LOAD_FAILED)
      )

  @Test
  fun reportMissingButton_isShownWithoutScrolling_withNoPets() =
      assertReportMissingShownWithoutScrolling(HomeSection())

  private companion object {
    const val PETS_ERROR = "Couldn't load your pets. Please try again."
    const val NOT_SIGNED_IN = "You need to be signed in to see your pets."
    val LUNA = Pet(id = "luna", ownerId = "me", name = "Luna", species = Species.DOG)
    val REX = Pet(id = "rex", ownerId = "me", name = "Rex", species = Species.DOG)
  }
}
