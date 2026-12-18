// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.mysightings

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.alert.AlertRepository
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.sighting.Sighting
import com.android.spotted.model.sighting.SightingRepository
import com.android.spotted.model.sighting.SightingStatus
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for [MySightingsContent] with hand-built states and a fixed current time. */
@RunWith(AndroidJUnit4::class)
class MySightingsContentTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val opened = mutableListOf<String>()

  private val now = 1_700_000_000_000L
  private val hour = 3_600_000L

  private val milo =
      MySightingRow(
          id = "milo",
          petName = "Milo",
          seenAtMillis = now - 2 * hour,
          place = "Rue de Veyrier",
          status = SightingStatus.PENDING,
          alertId = "a1",
          isAlertOpen = true,
      )
  private val pepper =
      MySightingRow(
          id = "pepper",
          petName = "Pepper",
          seenAtMillis = now - 72 * hour,
          place = "Plainpalais",
          status = SightingStatus.CONFIRMED,
          alertId = "a2",
          isAlertOpen = false,
      )
  private val stray =
      MySightingRow(
          id = "stray",
          petName = null,
          seenAtMillis = now - 96 * hour,
          place = "Parc de la Grange",
          status = SightingStatus.PENDING,
          alertId = null,
          isAlertOpen = false,
      )
  /** Linked to an alert that was deleted or couldn't be read. */
  private val unavailable = stray.copy(id = "unavailable", alertId = "deleted")

  private fun setContent(state: MySightingsUiState) {
    composeTestRule.setContent {
      MySightingsContent(state, nowMillis = now, onOpen = { opened += it })
    }
  }

  private fun loaded(vararg rows: MySightingRow) =
      MySightingsUiState(sightings = rows.toList(), isLoading = false)

  /** Scrolls to the row and checks it shows [text]. */
  private fun assertRowShows(id: String, text: String) {
    composeTestRule
        .onNodeWithTag(MySightingsTestTags.LIST)
        .performScrollToNode(hasTestTag(MySightingsTestTags.row(id)))
    composeTestRule
        .onNode(
            hasAnyAncestor(hasTestTag(MySightingsTestTags.row(id))) and hasText(text),
            useUnmergedTree = true,
        )
        .assertIsDisplayed()
  }

  @Test
  fun list_showsEachRowsNameTimeAndPlace() {
    setContent(loaded(milo, pepper, stray, unavailable))

    assertRowShows("milo", "Milo")
    assertRowShows(
        "milo",
        context.getString(R.string.my_sightings_seen, "2 h ago", "Rue de Veyrier"),
    )
    assertRowShows("pepper", "Pepper")
    assertRowShows(
        "pepper",
        context.getString(R.string.my_sightings_seen, "3 days ago", "Plainpalais"),
    )
    assertRowShows("stray", context.getString(R.string.my_sightings_no_alert))
    assertRowShows(
        "stray",
        context.getString(R.string.my_sightings_seen, "4 days ago", "Parc de la Grange"),
    )
    assertRowShows("unavailable", context.getString(R.string.my_sightings_alert_unavailable))
  }

  @Test
  fun list_showsWhatTheOwnerDecided() {
    // One row per outcome, with the text it must show
    val expected =
        mapOf(
            milo to context.getString(R.string.my_sightings_waiting),
            milo.copy(id = "confirmed", status = SightingStatus.CONFIRMED) to
                context.getString(R.string.my_sightings_confirmed, "Milo"),
            pepper to context.getString(R.string.my_sightings_home, "Pepper"),
            pepper.copy(id = "notChecked", status = SightingStatus.PENDING) to
                context.getString(R.string.my_sightings_not_checked, "Pepper"),
            milo.copy(id = "notTheirs", status = SightingStatus.DISMISSED) to
                context.getString(R.string.my_sightings_not_their_pet, "Milo"),
            milo.copy(id = "hidden", status = SightingStatus.VOTED_FALSE) to
                context.getString(R.string.my_sightings_hidden),
            stray to context.getString(R.string.my_sightings_stray),
            unavailable to context.getString(R.string.my_sightings_unavailable),
        )
    setContent(loaded(*expected.keys.toTypedArray()))

    expected.forEach { (row, text) -> assertRowShows(row.id, text) }
  }

  @Test
  fun aSightingSeenAfterThePetWasFound_saysSo_andCannotBeOpened() {
    // #624: sent offline, it reached the server once the pet was home
    val late = pepper.copy(id = "late", status = SightingStatus.PENDING, seenAfterFound = true)
    setContent(loaded(milo, late))

    assertRowShows("late", context.getString(R.string.my_sightings_after_found, "Pepper"))
    composeTestRule
        .onNode(
            hasAnyAncestor(hasTestTag(MySightingsTestTags.row("late"))) and
                hasText(context.getString(R.string.my_sightings_not_checked, "Pepper")),
            useUnmergedTree = true,
        )
        .assertDoesNotExist()
    composeTestRule.onNodeWithTag(MySightingsTestTags.row("late")).assertHasNoClickAction()
  }

  @Test
  fun tappingARowWhoseAlertIsOpen_opensIt() {
    setContent(loaded(milo, pepper, stray))

    composeTestRule.onNodeWithTag(MySightingsTestTags.row("milo")).performClick()

    assertEquals(listOf("milo"), opened)
  }

  @Test
  fun rowsWithoutAnOpenAlert_cannotBeTapped() {
    setContent(loaded(milo, pepper, stray))

    for (id in listOf("pepper", "stray")) {
      composeTestRule
          .onNodeWithTag(MySightingsTestTags.LIST)
          .performScrollToNode(hasTestTag(MySightingsTestTags.row(id)))
      composeTestRule.onNodeWithTag(MySightingsTestTags.row(id)).assertHasNoClickAction()
    }
  }

  @Test
  fun noSightings_showsTheEmptyCard() {
    setContent(loaded())

    composeTestRule.onNodeWithTag(MySightingsTestTags.EMPTY).assertIsDisplayed()
    composeTestRule.onNodeWithTag(MySightingsTestTags.LIST).assertDoesNotExist()
  }

  @Test
  fun loadFailure_showsTheError_notTheEmptyCard() {
    setContent(
        MySightingsUiState(isLoading = false, errorMessage = MySightingsViewModel.LOAD_FAILED)
    )

    composeTestRule.onNodeWithText("Couldn't load your sightings").assertIsDisplayed()
    composeTestRule.onNodeWithTag(MySightingsTestTags.EMPTY).assertDoesNotExist()
  }

  @Test
  fun whileLoading_showsTheSpinner_notAnEmptyList() {
    setContent(MySightingsUiState())

    composeTestRule.onNodeWithTag(MySightingsTestTags.LOADING).assertIsDisplayed()
    composeTestRule
        .onNodeWithText(context.getString(R.string.my_sightings_count, 0))
        .assertDoesNotExist()
    composeTestRule.onNodeWithTag(MySightingsTestTags.EMPTY).assertDoesNotExist()
  }

  @Test
  fun longPetName_outcomeStaysOnTwoLines() {
    val name = "M".repeat(Pet.MAX_NAME_LENGTH)
    setContent(loaded(milo.copy(petName = name, status = SightingStatus.DISMISSED)))

    val lines = mutableListOf<TextLayoutResult>()
    composeTestRule
        .onNodeWithText("Owner says it’s not", substring = true)
        .fetchSemanticsNode()
        .config[SemanticsActions.GetTextLayoutResult]
        .action!!(lines)

    assertTrue(lines.single().lineCount <= 2)
  }

  @Test
  fun backButton_callsOnBack() {
    var backs = 0
    composeTestRule.setContent {
      MySightingsContent(loaded(milo), nowMillis = now, onBack = { backs++ })
    }

    composeTestRule.onNodeWithTag(MySightingsTestTags.BACK_BUTTON).performClick()

    assertEquals(1, backs)
  }

  @Test
  fun refreshFailure_keepsTheListAndShowsTheError() {
    setContent(loaded(milo).copy(errorMessage = MySightingsViewModel.LOAD_FAILED))

    composeTestRule.onNodeWithTag(MySightingsTestTags.ERROR).assertIsDisplayed()
    assertRowShows("milo", "Milo")
  }

  /** The real screen and its ViewModel: tapping a sighting of an open alert opens that alert. */
  @Test
  fun screen_tappingASightingOfAnOpenAlert_opensIt() {
    val auth = FakeAuthRepository()
    val uid = runBlocking { auth.signInWithGoogle("token") }.getOrThrow().uid
    val place = Location(46.2, 6.1)
    val sighting = Sighting("s1", uid, place, now - hour, Species.DOG, alertId = "a1")
    val alert = Alert("a1", "p1", "owner", place, 0L, petName = "Milo", petSpecies = Species.DOG)
    val sightings =
        object : SightingRepository by stub() {
          override fun observeSightingsByReporter(reporterId: String) =
              flowOf(Result.success(listOf(sighting)))
        }
    val alerts =
        object : AlertRepository by stub() {
          override suspend fun getAlertById(id: String) =
              Result.success(alert.takeIf { it.id == id })
        }
    val viewModel = MySightingsViewModel(auth, sightings, alerts)
    composeTestRule.setContent {
      MySightingsScreen(
          viewModel,
          onOpenAlert = { opened += it },
          now = { now },
      )
    }
    val row = MySightingsTestTags.row("s1")
    composeTestRule.waitUntil {
      composeTestRule.onAllNodesWithTag(row).fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithTag(row).performClick()
    composeTestRule.waitUntil { opened.isNotEmpty() }

    assertEquals(listOf("a1"), opened)
  }

  /** A repository where any call the test doesn't override fails it. */
  private inline fun <reified T> stub(): T =
      Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
        throw AssertionError("Unexpected call: ${method.name}")
      } as T
}
