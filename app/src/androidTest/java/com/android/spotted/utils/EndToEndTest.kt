// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.utils

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.credentials.CredentialManager
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.android.spotted.MainActivity
import com.android.spotted.data.location.LocationRepositoryFused
import com.android.spotted.data.location.LocationRepositoryProvider
import com.android.spotted.data.tag.NfcTagProvider
import com.android.spotted.data.tag.NfcTagReader
import com.android.spotted.data.tag.NfcTagWriter
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.location.LocationRepository
import com.android.spotted.ui.addpets.AddPetsScreenTestTags
import com.android.spotted.ui.alertdetail.AlertDetailTestTags
import com.android.spotted.ui.authentification.CredentialManagerProvider
import com.android.spotted.ui.authentification.SignInScreenTestTags
import com.android.spotted.ui.components.DefaultMapCenter
import com.android.spotted.ui.components.MapPickerTestTags
import com.android.spotted.ui.home.HomeScreenTestTags
import com.android.spotted.ui.personalinfo.PersonalInfoScreenTestTags
import com.android.spotted.ui.report.ReportMissingScreenTestTags
import com.android.spotted.ui.settings.SettingsScreenTestTags
import com.android.spotted.ui.sighting.ReportSightingScreenTestTags
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.net.HttpURLConnection
import java.net.URL
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule

/**
 * Base of the end-to-end tests, which drive the whole app against the Firebase Auth and Firestore
 * emulators (`firebase emulators:start --only auth,firestore`).
 *
 * Before each test it deletes every account and document in the emulators, then launches the app
 * signed out. Three test seams replace what a test can't drive: the system Google account chooser
 * ([credentials], signing in as its [TestCredentialManager.account]), the GPS (always [GPS]) and
 * NFC ([FakeNfc], since emulators have none).
 */
abstract class EndToEndTest {

  @get:Rule val composeTestRule = createEmptyComposeRule()

  /** Signs in as [TestAccount.DEFAULT]; set its account to sign in as someone else. */
  protected val credentials = TestCredentialManager(TestAccount.DEFAULT)

  private lateinit var scenario: ActivityScenario<MainActivity>

  @Before
  fun launchAppOnEmptyEmulators() {
    clearEmulators()
    FirebaseAuth.getInstance().signOut()
    CredentialManagerProvider.create = { credentials }
    LocationRepositoryProvider.create = { FixedLocationRepository }
    NfcTagProvider.createReader = { FakeNfc }
    NfcTagProvider.createWriter = { FakeNfc }
    grantLocationPermission()
    grantNotificationPermission()
    scenario = ActivityScenario.launch(MainActivity::class.java)
  }

  @After
  fun closeAppAndRestoreSeams() {
    if (::scenario.isInitialized) scenario.close()
    FirebaseAuth.getInstance().signOut()
    CredentialManagerProvider.create = { CredentialManager.create(it) }
    LocationRepositoryProvider.create = { LocationRepositoryFused(it) }
    NfcTagProvider.createReader = { NfcTagReader(it) }
    NfcTagProvider.createWriter = { NfcTagWriter(it) }
  }

  protected fun node(tag: String): SemanticsNodeInteraction =
      composeTestRule.onNodeWithTag(tag, useUnmergedTree = false)

  /**
   * Scrolls to the node when it is in a scrolling container, then clicks it. A click on a node
   * outside the screen is lost, and CI emulators have smaller screens than most phones.
   */
  protected fun SemanticsNodeInteraction.scrollToAndClick(): SemanticsNodeInteraction {
    // performScrollTo fails when no parent scrolls: the node is then always on screen
    runCatching { performScrollTo() }
    return performClick()
  }

  /** Waits until a node tagged [tag] exists, then checks that it is displayed. */
  protected fun waitFor(tag: String, message: String) {
    waitUntil(message) { exists(tag) }
    node(tag).assertIsDisplayed()
  }

  /**
   * Places the pin of the form's map in its middle: the small map only opens the full-screen one
   * (#540), where the tap places the pin, then Done closes it. [message] explains a missing pin.
   */
  protected fun placePinInTheMiddleOfTheMap(message: String) {
    node(MapPickerTestTags.MAP).scrollToAndClick()
    waitFor(MapPickerTestTags.FULL_SCREEN, "Tapping the map should open it in full screen")
    node(MapPickerTestTags.FULL_SCREEN).performClick()
    waitFor(MapPickerTestTags.RADIUS_LABEL, message)
    node(MapPickerTestTags.DONE).performClick()
  }

  protected fun waitUntil(message: String, condition: () -> Boolean) {
    try {
      composeTestRule.waitUntil(TIMEOUT_MILLIS, condition)
    } catch (e: Throwable) {
      throw AssertionError("Timed out after $TIMEOUT_MILLIS ms: $message", e)
    }
  }

  protected fun exists(tag: String): Boolean =
      composeTestRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

  /**
   * Documents of [collection] whose [field] is [value], read from the Firestore emulator. Each map
   * also holds the document's id under [DOCUMENT_ID].
   */
  protected fun documents(
      collection: String,
      field: String,
      value: String,
  ): List<Map<String, Any>> =
      Tasks.await(
              FirebaseFirestore.getInstance()
                  .collection(collection)
                  .whereEqualTo(field, value)
                  .limit(100)
                  .get()
          )
          .documents
          .mapNotNull { document -> document.data?.plus(DOCUMENT_ID to document.id) }

  // ------------------------------- Steps shared by the flows -------------------------------

  /** Signs in with [account], which has no profile yet, and creates it. Ends on Add pets. */
  protected fun signInAsNewUser(account: TestAccount, firstName: String) {
    signIn(account)
    waitFor(PersonalInfoScreenTestTags.SCREEN, "Personal info should open for a new account")
    node(PersonalInfoScreenTestTags.FIRST_NAME_INPUT).performScrollTo().performTextInput(firstName)
    node(PersonalInfoScreenTestTags.LAST_NAME_INPUT).performScrollTo().performTextInput("Tester")
    node(PersonalInfoScreenTestTags.USERNAME_INPUT)
        .performScrollTo()
        .performTextInput(firstName.lowercase())
    node(PersonalInfoScreenTestTags.HOME_AREA_INPUT).performScrollTo().performTextInput("Lausanne")
    // Home searches alerts around the home pin. Without one it geocodes the home area, which
    // fails on emulators. A tap in the middle of the map pins the home where the alert will be
    placePinInTheMiddleOfTheMap("Tapping the map should place the home pin")
    node(PersonalInfoScreenTestTags.CREATE_PROFILE_BUTTON).assertIsEnabled().scrollToAndClick()
    waitFor(AddPetsScreenTestTags.SCREEN, "Add pets should open once the profile is saved")
  }

  /** Signs in with [account], which already has a profile: the app goes straight to Home. */
  protected fun signInAgain(account: TestAccount) {
    signIn(account)
    waitFor(HomeScreenTestTags.SCREEN, "Home should open for an account with a profile")
  }

  /** On Add pets, adds a dog named [petName] without the optional details. Ends on Home. */
  protected fun addPet(petName: String) {
    node(AddPetsScreenTestTags.NAME_INPUT).performScrollTo().performTextInput(petName)
    node(AddPetsScreenTestTags.speciesChip(Species.DOG)).performScrollTo().performClick()
    node(AddPetsScreenTestTags.SAVE_AND_CONTINUE_BUTTON).assertIsEnabled().scrollToAndClick()
    // The optional details page: saved without them
    node(AddPetsScreenTestTags.SAVE_PET_BUTTON).assertIsEnabled().scrollToAndClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should open once the pet is saved")
  }

  /** Publishes an alert for the owner's only pet, named [petName], and returns the alert's id. */
  protected fun reportPetMissing(ownerId: String, petName: String): String {
    node(HomeScreenTestTags.BODY)
        .performScrollToNode(hasTestTag(HomeScreenTestTags.REPORT_MISSING_BUTTON))
    node(HomeScreenTestTags.REPORT_MISSING_BUTTON).scrollToAndClick()
    waitFor(ReportMissingScreenTestTags.SCREEN, "Report missing should open")
    waitUntil("\"$petName\" should be offered as the missing pet") {
      composeTestRule.onAllNodes(hasText(petName)).fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNode(hasText(petName)).performScrollTo().performClick()
    // Where the pet was last seen: the map opens in full screen, a tap in its middle places the pin
    placePinInTheMiddleOfTheMap("Tapping the map should place the last seen pin")
    node(ReportMissingScreenTestTags.NEXT_BUTTON).performScrollTo().assertIsEnabled().performClick()
    // The optional "What happened?" step: skipped here
    waitFor(ReportMissingScreenTestTags.SKIP, "Publishing should ask what happened first")
    node(ReportMissingScreenTestTags.SKIP).performScrollTo().performClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should show again once the alert is published")

    val alert = documents("alerts", "ownerId", ownerId).single()
    val alertId = alert[DOCUMENT_ID] as String
    val petId = documents("pets", "ownerId", ownerId).single()[DOCUMENT_ID] as String
    waitUntil("The owner should see their pet as missing") { showsMissing(petId) }
    return alertId
  }

  /**
   * True when Home shows the pet's card as missing. The "Missing" chip is merged into the clickable
   * card, so it is looked up in the unmerged tree.
   */
  protected fun showsMissing(petId: String): Boolean =
      hasUnmergedNode(HomeScreenTestTags.missingBadge(petId))

  /**
   * Whether a node tagged [tag] exists in the unmerged tree, showing [text] when one is given: for
   * nodes inside a clickable one, whose semantics are merged into it.
   */
  protected fun hasUnmergedNode(tag: String, text: String? = null): Boolean {
    val matcher = if (text == null) hasTestTag(tag) else hasTestTag(tag) and hasText(text)
    return composeTestRule
        .onAllNodes(matcher, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()
  }

  /**
   * The passerby finds the alert in the Home carousel, opens it, and reports seeing the pet from
   * Alert detail. Returns the id of this new sighting, also when the passerby already reported
   * some.
   */
  protected fun reportSightingOf(alertId: String, reporterId: String): String {
    val reportedBefore = sightingIdsOf(reporterId)
    val card = HomeScreenTestTags.alertCard(alertId)
    waitUntil("The passerby should see the alert in \"Lost near you\"") {
      runCatching {
            node(HomeScreenTestTags.BODY)
                .performScrollToNode(hasTestTag(HomeScreenTestTags.ALERT_CAROUSEL))
            node(HomeScreenTestTags.ALERT_CAROUSEL).performScrollToNode(hasTestTag(card))
            true
          }
          .getOrDefault(false)
    }
    node(card).performClick()
    waitFor(AlertDetailTestTags.REPORT_SIGHTING, "Tapping the card should open Alert detail")
    node(AlertDetailTestTags.REPORT_SIGHTING).scrollToAndClick()
    waitFor(ReportSightingScreenTestTags.SCREEN, "\"I have seen this pet\" should open the form")
    node(ReportSightingScreenTestTags.LOCATION_CARD).performScrollTo().performClick()
    waitUntil("The GPS position should fill the sighting's location") {
      composeTestRule.onAllNodes(hasText("Taken from your GPS")).fetchSemanticsNodes().isNotEmpty()
    }
    // The passerby says the pet went north-east: NE is 45 degrees clockwise from north
    node(DIRECTION_NE_TAG).performScrollTo().performClick()
    waitUntil("\"Submit\" should be enabled after the alert loads") {
      runCatching {
            node(ReportSightingScreenTestTags.SUBMIT_BUTTON).performScrollTo().assertIsEnabled()
            true
          }
          .getOrDefault(false)
    }
    node("${ReportSightingScreenTestTags.PET_OPTION_PREFIX}$alertId").assertDoesNotExist()
    node(ReportSightingScreenTestTags.NO_MATCH_OPTION).assertDoesNotExist()
    node(ReportSightingScreenTestTags.SUBMIT_BUTTON)
        .performScrollTo()
        .assertIsEnabled()
        .performClick()
    // The form closes back to where it was opened from: Alert detail, then back to Home
    waitFor(AlertDetailTestTags.SCREEN, "Alert detail should show again once the sighting is sent")
    node(AlertDetailTestTags.BACK).performClick()
    waitFor(HomeScreenTestTags.SCREEN, "Home should show again after leaving Alert detail")

    val sighting =
        documents("sightings", "reporterId", reporterId).single {
          it[DOCUMENT_ID] !in reportedBefore
        }
    assertEquals("The sighting should be for the alert", alertId, sighting["alertId"])
    assertEquals("The sighting should record the NE heading", 45L, sighting["headingDegrees"])
    return sighting[DOCUMENT_ID] as String
  }

  /** Signs out from Settings, which opens from Home. Ends on Sign in. */
  protected fun signOut() {
    // Sign out lives in Settings only (#504), which opens from Home
    node(HomeScreenTestTags.TAB_HOME).performClick()
    waitFor(HomeScreenTestTags.SCREEN, "The Home tab should open Home")
    // Home keeps its scroll: after the carousel, the header with Settings is off screen
    node(HomeScreenTestTags.BODY)
        .performScrollToNode(hasTestTag(HomeScreenTestTags.SETTINGS_BUTTON))
    node(HomeScreenTestTags.SETTINGS_BUTTON).performClick()
    waitFor(SettingsScreenTestTags.SCREEN, "The Settings button should open Settings")
    node(SettingsScreenTestTags.SIGN_OUT).scrollToAndClick()
    waitFor(SignInScreenTestTags.SCREEN, "The Sign in screen should show after signing out")
    waitUntil("Firebase should have no signed-in user after signing out") {
      FirebaseAuth.getInstance().currentUser == null
    }
  }

  protected fun currentUid(): String =
      checkNotNull(FirebaseAuth.getInstance().currentUser?.uid) { "A user should be signed in" }

  /** Whether a node tagged [tag] shows [label], e.g. a sighting's status chip. */
  protected fun hasStatus(tag: String, label: String): Boolean =
      composeTestRule
          .onAllNodes(hasTestTag(tag) and hasText(label))
          .fetchSemanticsNodes()
          .isNotEmpty()

  private fun signIn(account: TestAccount) {
    credentials.account = account
    waitFor(SignInScreenTestTags.SCREEN, "The Sign in screen should show")
    node(SignInScreenTestTags.GOOGLE_BUTTON).scrollToAndClick()
    waitUntil("${account.email} should be signed in") {
      FirebaseAuth.getInstance().currentUser?.email == account.email
    }
  }

  private fun sightingIdsOf(reporterId: String): Set<Any?> =
      documents("sightings", "reporterId", reporterId).map { it[DOCUMENT_ID] }.toSet()

  private fun grantLocationPermission() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val packageName = instrumentation.targetContext.packageName
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .forEach { instrumentation.uiAutomation.grantRuntimePermission(packageName, it) }
  }

  /** Otherwise the system dialog would cover the app right after sign-in. */
  private fun grantNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.uiAutomation.grantRuntimePermission(
        instrumentation.targetContext.packageName,
        Manifest.permission.POST_NOTIFICATIONS,
    )
  }

  /** Deletes every account and document in the emulators, so each run starts from nothing. */
  private fun clearEmulators() {
    val projectId = FirebaseApp.getInstance().options.projectId
    delete("http://$EMULATOR_HOST:9099/emulator/v1/projects/$projectId/accounts")
    delete(
        "http://$EMULATOR_HOST:8080/emulator/v1/projects/$projectId/databases/(default)/documents"
    )
  }

  private fun delete(url: String) {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
      connection.requestMethod = "DELETE"
      val code = connection.responseCode
      assertTrue(
          "Could not clear the emulator ($url answered $code). Are the Firebase emulators running?",
          code in 200..299,
      )
    } finally {
      connection.disconnect()
    }
  }

  /** A fixed position, so the tests don't depend on the device's GPS. */
  private object FixedLocationRepository : LocationRepository {
    override suspend fun getCurrentLocation() = Result.success(GPS)
  }

  companion object {
    /**
     * Where the fake GPS puts every user. It matches [DefaultMapCenter], where a tap in the middle
     * of the map lands, so a sighting reported at the GPS is at the same place as the alert's last
     * seen pin and stays within the sighting-plausibility distance.
     */
    val GPS = DefaultMapCenter

    /** Key of the document id in the maps [documents] returns. */
    const val DOCUMENT_ID = "documentId"

    /** The pet's owner in the flows with two users. */
    val OWNER = TestAccount(name = "Owner Tester", email = "owner@spotted.test", sub = "e2e-owner")

    /** The other user in the flows with two users, who sees the alert and reports sightings. */
    val PASSERBY =
        TestAccount(name = "Passerby Tester", email = "passerby@spotted.test", sub = "e2e-passerby")

    /** The north-east tile of the sighting form's DirectionPicker (see DirectionPicker). */
    private const val DIRECTION_NE_TAG = "sighting_direction_ne"

    private const val TIMEOUT_MILLIS = 20_000L
    private const val EMULATOR_HOST = "10.0.2.2"
  }
}
