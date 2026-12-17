// Portions of this code were generated with the help of Claude (Anthropic).
// Portions of this code were generated with the help of Copilot.
package com.android.spotted

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.Coil
import coil.ImageLoader
import com.android.spotted.data.notification.SystemNotifier
import com.android.spotted.data.notification.SystemNotifier.Companion.EXTRA_ROUTE
import com.android.spotted.data.photo.FirestorePhotoFetcher
import com.android.spotted.model.alert.parseAlertLink
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.resources.C
import com.android.spotted.ui.MainViewModel
import com.android.spotted.ui.NearbyAlertsViewModel
import com.android.spotted.ui.StartDestination
import com.android.spotted.ui.SyncBanner
import com.android.spotted.ui.addpets.AddPetsScreen
import com.android.spotted.ui.alertdetail.AlertDetailScreen
import com.android.spotted.ui.alertdetail.AlertDetailViewModel
import com.android.spotted.ui.authentification.SignInScreen
import com.android.spotted.ui.blocked.BlockedUsersScreen
import com.android.spotted.ui.components.BannerStyle
import com.android.spotted.ui.components.OfflineBanner
import com.android.spotted.ui.components.RequestNotificationPermissionOnce
import com.android.spotted.ui.components.isResumed
import com.android.spotted.ui.components.popBackStackSafely
import com.android.spotted.ui.editpet.EditPetScreen
import com.android.spotted.ui.editpet.EditPetViewModel
import com.android.spotted.ui.home.HomeScreen
import com.android.spotted.ui.linktag.LinkTagScreen
import com.android.spotted.ui.linktag.LinkTagViewModel
import com.android.spotted.ui.map.AlertsMapScreen
import com.android.spotted.ui.myalert.FoundFormScreen
import com.android.spotted.ui.myalert.FoundFormViewModel
import com.android.spotted.ui.myalert.MyAlertScreen
import com.android.spotted.ui.myalert.MyAlertViewModel
import com.android.spotted.ui.mysightings.MySightingsScreen
import com.android.spotted.ui.notifications.NotificationsScreen
import com.android.spotted.ui.notifications.SightingNotifierViewModel
import com.android.spotted.ui.personalinfo.PersonalInfoScreen
import com.android.spotted.ui.petprofile.PetProfileScreen
import com.android.spotted.ui.petprofile.PetProfileViewModel
import com.android.spotted.ui.profile.HelperProfileNavigation
import com.android.spotted.ui.profile.HelperProfileScreen
import com.android.spotted.ui.report.ReportMissingScreen
import com.android.spotted.ui.scantag.ScanTagScreen
import com.android.spotted.ui.settings.SettingsScreen
import com.android.spotted.ui.sighting.ReportSightingScreen
import com.android.spotted.ui.sighting.ReportSightingViewModel
import com.android.spotted.ui.thanks.ThanksScreen
import com.android.spotted.ui.thanks.ThanksViewModel
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.isDarkTheme

object Route {
  const val SIGNIN = "signin"
  const val PERSONAL_INFO = "personal_info"
  const val ADD_PETS = "add_pets"
  const val HOME = "home"
  const val SCAN_TAG = "scan_tag"
  const val REPORT_MISSING = "report_missing"
  const val ALERT_ID = "alertId"
  private const val ALERT = "alert"
  const val ALERT_DETAIL = "$ALERT/{$ALERT_ID}"
  /** Report sighting opened from the Camera tab, for a pet not linked to an alert yet. */
  const val NEW_SIGHTING = "report_sighting"
  const val REPORT_SIGHTING = "$NEW_SIGHTING/{$ALERT_ID}"
  /** Add pets opened from Home: not an onboarding step, it goes back to Home when done. */
  const val ADD_PET = "add_pet"
  const val MAP = "map"
  const val PROFILE = "profile"
  /** The profile form, opened from the Helper profile to change name, area or radius. */
  const val EDIT_PROFILE = "edit_profile"
  const val PET_ID = "petId"
  private const val PET = "pet"
  const val PET_PROFILE = "$PET/{$PET_ID}"
  /** The edit form of one of the user's pets, opened from its profile. */
  private const val EDIT_PET_BASE = "edit_pet"
  const val EDIT_PET = "$EDIT_PET_BASE/{$PET_ID}"
  /** Links an NFC tag to one of the user's pets, opened from its profile. */
  private const val LINK_TAG_BASE = "link_tag"
  const val LINK_TAG = "$LINK_TAG_BASE/{$PET_ID}"
  /** The owner's view of their own alert: sightings, likely area, "My pet is home". */
  private const val MY_ALERT_BASE = "my_alert"
  const val MY_ALERT = "$MY_ALERT_BASE/{$ALERT_ID}"
  /** "Thank your helpers", opened from My alert once the owner's pet is home. */
  private const val THANKS_BASE = "thanks"
  const val THANKS = "$THANKS_BASE/{$ALERT_ID}"
  /** Optional details about how and where the owner's pet was found. */
  private const val FOUND_FORM_BASE = "found_form"
  const val FOUND_FORM = "$FOUND_FORM_BASE/{$ALERT_ID}"
  /** Set on My alert once the found form saved its details, so "Milo is home!" reads them. */
  const val FOUND_SENT_RESULT = "found_sent"
  /** New sightings on all the owner's alerts, opened from the Home bell. */
  const val NOTIFICATIONS = "notifications"
  /** The app settings, opened from the Home gear. */
  const val SETTINGS = "settings"
  /** The user's own sightings and what each owner decided, opened from the Helper profile. */
  const val MY_SIGHTINGS = "my_sightings"

  const val BLOCKED_USERS = "blocked_users"

  fun petProfile(petId: String) = "$PET/$petId"

  fun editPet(petId: String) = "$EDIT_PET_BASE/$petId"

  fun linkTag(petId: String) = "$LINK_TAG_BASE/$petId"

  fun myAlert(alertId: String) = "$MY_ALERT_BASE/$alertId"

  fun thanks(alertId: String) = "$THANKS_BASE/$alertId"

  fun foundForm(alertId: String) = "$FOUND_FORM_BASE/$alertId"

  fun alertDetail(alertId: String) = "$ALERT/$alertId"

  fun reportSighting(alertId: String) = "$NEW_SIGHTING/$alertId"
}

class MainActivity : ComponentActivity() {

  private val mainViewModel: MainViewModel by viewModels { MainViewModel.Factory }

  private val sightingNotifierViewModel: SightingNotifierViewModel by viewModels {
    SightingNotifierViewModel.Factory(SystemNotifier(applicationContext))
  }

  /**
   * The route of a notification the user tapped, or of an alert link they opened, until it has been
   * opened.
   */
  private var notificationRoute by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // After a rotation the intent is still the old one, already handled
    if (savedInstanceState == null) notificationRoute = routeOf(intent)
    // Created with the activity, so it watches for nearby alerts while the app runs
    ViewModelProvider(this, NearbyAlertsViewModel.factory(SystemNotifier(applicationContext)))[
        NearbyAlertsViewModel::class.java]
    // Photos are kept in Firestore: teach Coil to load their firestore:// references
    Coil.setImageLoader(
        ImageLoader.Builder(applicationContext)
            .components { add(FirestorePhotoFetcher.Factory()) }
            .build()
    )
    keepSplashWhileLoading()
    setContent {
      // The theme picked in Settings; the splash screen stays up until it is read
      val mainState by mainViewModel.uiState.collectAsState()
      SpottedTheme(darkTheme = mainState.themeMode.isDarkTheme(isSystemInDarkTheme())) {
        Surface(
            modifier = Modifier.fillMaxSize().semantics { testTag = C.Tag.main_screen_container },
            color = MaterialTheme.colorScheme.background,
        ) {
          val notifierState by sightingNotifierViewModel.uiState.collectAsState()
          if (notifierState.isSignedIn) RequestNotificationPermissionOnce()
          SpottedApp(
              viewModel = mainViewModel,
              notificationRoute = notificationRoute,
              onNotificationRouteOpened = { notificationRoute = null },
          )
        }
      }
    }
  }

  /** The app was already running when a notification or a link was tapped (it is `singleTop`). */
  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    routeOf(intent)?.let { notificationRoute = it }
  }

  /**
   * Keeps the system splash screen until [MainViewModel] knows the start screen and the theme, so a
   * signed-in user reopening the app goes straight to Home without a glimpse of Welcome or of the
   * wrong theme.
   */
  private fun keepSplashWhileLoading() {
    val content = findViewById<View>(android.R.id.content)
    content.viewTreeObserver.addOnPreDrawListener(
        object : ViewTreeObserver.OnPreDrawListener {
          override fun onPreDraw(): Boolean {
            if (mainViewModel.uiState.value.destination == StartDestination.LOADING) return false
            content.viewTreeObserver.removeOnPreDrawListener(this)
            return true
          }
        }
    )
  }
}

/**
 * The screen [intent] asks for: the route of a tapped notification, or the alert of an alert link
 * (see [parseAlertLink]); null for any other intent (e.g. the launcher's). Like a notification, a
 * link reopened from Recents opens nothing.
 */
fun routeOf(intent: Intent): String? {
  if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return null
  return notificationRouteOf(intent)
      ?: parseAlertLink(intent.dataString).getOrNull()?.let(Route::alertDetail)
}

/**
 * The route a notification asks [intent] to open, if any. A relaunch from Recents repeats the old
 * intent, so it opens nothing. MainActivity is exported, so only the alert screens are allowed.
 */
internal fun notificationRouteOf(intent: Intent): String? {
  if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return null
  return intent.getStringExtra(EXTRA_ROUTE)?.takeIf {
    it.startsWith(Route.myAlert("")) || it.startsWith(Route.alertDetail(""))
  }
}

@Composable
fun SpottedApp(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    notificationRoute: String? = null,
    onNotificationRouteOpened: () -> Unit = {},
) {
  val state by viewModel.uiState.collectAsState()
  val destination = state.destination
  val navController = rememberNavController()

  // Watch the connection only while the app is in the foreground (started)
  LifecycleStartEffect(viewModel) {
    viewModel.startWatchingNetwork()
    onStopOrDispose { viewModel.stopWatchingNetwork() }
  }

  StartRouting(destination, navController)
  NotificationRouting(notificationRoute, destination, navController, onNotificationRouteOpened)

  // Added here once, so every screen gets it without adding it itself
  WithAppOfflineBanner(state.isOnline, navController, modifier, state.syncBanner) {
    AppNavHost(navController, it)
  }
}

/** Every screen of the app, starting from Sign in. */
@Composable
private fun AppNavHost(navController: NavHostController, modifier: Modifier) {
  NavHost(
      navController = navController,
      startDestination = Route.SIGNIN,
      modifier = modifier,
  ) {
    composable(Route.SIGNIN) {
      // No navigation here: once signed in, MainViewModel picks Home or Personal info depending
      // on whether the profile exists, and the LaunchedEffect above navigates there
      SignInScreen()
    }
    composable(Route.PERSONAL_INFO) {
      // Personal info stays below Add pets, so Back from Add pets returns to it
      PersonalInfoScreen(onSaved = { navController.navigate(Route.ADD_PETS) })
    }
    addPetsDestination(navController)
    homeDestinations(navController)
  }
}

/** Sign in and onboarding: there is no saved data to show yet, so no "showing saved data". */
private val ROUTES_BEFORE_SIGN_IN = setOf(Route.SIGNIN, Route.PERSONAL_INFO, Route.ADD_PETS)

/**
 * Whether the app-wide banner may show on the screen at [route]: never before the first screen is
 * open, and never before sign-in is done.
 */
fun showsAppBanner(route: String?): Boolean = route != null && route !in ROUTES_BEFORE_SIGN_IN

/**
 * Whether the app-wide banner says "You're offline" on the screen at [route]: only offline, where
 * [showsAppBanner] allows it. It is the only "You're offline" in the app and follows the connection
 * live: Home and Report sighting keep their own notes (saved alerts with Retry, sighting kept on
 * the phone), without saying it again.
 */
fun showsAppOfflineBanner(isOnline: Boolean, route: String?): Boolean =
    !isOnline && showsAppBanner(route)

/**
 * The app-wide [OfflineBanner] (Figma 14b and 14c) at the top, above the current screen of
 * [navController]: offline (see [showsAppOfflineBanner]), or online when [syncBanner] has something
 * to say about syncing (see [showsAppBanner]). The screen is pushed down instead of covered, so the
 * banner never hides anything whatever the screen's top bar. "Sending…" is neutral, the rest amber.
 *
 * @param content the screens, drawn with the modifier it is given.
 */
@Composable
fun WithAppOfflineBanner(
    isOnline: Boolean,
    navController: NavController,
    modifier: Modifier = Modifier,
    syncBanner: SyncBanner? = null,
    content: @Composable (Modifier) -> Unit,
) {
  val route = navController.currentBackStackEntryAsState().value?.destination?.route
  // The sync status (#623) also shows online: what is being sent, or a refused change
  val showsBanner =
      showsAppOfflineBanner(isOnline, route) || (syncBanner != null && showsAppBanner(route))
  // The screens' background behind the banner, so the strip above the screen looks like part of it
  // in both themes
  Box(modifier.fillMaxSize().background(SpottedTheme.colors.screenBackground)) {
    Column(Modifier.fillMaxSize()) {
      if (showsBanner) {
        val bannerModifier =
            Modifier.statusBarsPadding().padding(start = 20.dp, top = 8.dp, end = 20.dp)
        OfflineBanner(
            bannerModifier,
            syncBannerText(syncBanner) ?: stringResource(R.string.offline_banner_text),
            // Sending is good news, so it doesn't use the amber of a warning (#673). Exhaustive, so
            // a new banner type must pick its style
            when (syncBanner) {
              is SyncBanner.Sending -> BannerStyle.Neutral
              null,
              is SyncBanner.Waiting,
              is SyncBanner.Refused -> BannerStyle.Warning
            },
        )
      }
      // The banner already leaves room for the status bar: the screens must not add it again
      val insets =
          if (showsBanner) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier
      content(Modifier.fillMaxWidth().weight(1f).then(insets))
    }
  }
}

/** The app-wide banner's words for [banner], or null to keep the plain "You're offline". */
@Composable
private fun syncBannerText(banner: SyncBanner?): String? =
    when (banner) {
      null -> null
      is SyncBanner.Waiting ->
          pluralStringResource(R.plurals.sync_banner_waiting, banner.count, banner.count)
      is SyncBanner.Sending ->
          pluralStringResource(R.plurals.sync_banner_sending, banner.count, banner.count)
      is SyncBanner.Refused ->
          stringResource(
              R.string.sync_banner_refused,
              stringResource(
                  when (banner.kind) {
                    WriteKind.PET -> R.string.sync_what_pet
                    WriteKind.ALERT -> R.string.sync_what_alert
                    WriteKind.PROFILE -> R.string.sync_what_profile
                    WriteKind.BLOCK -> R.string.sync_what_block
                    WriteKind.SIGHTING -> R.string.sync_what_sighting
                    WriteKind.PHOTO -> R.string.sync_what_photo
                    WriteKind.REPORT -> R.string.sync_what_report
                    WriteKind.PREFERENCES -> R.string.sync_what_preferences
                  }
              ),
          )
    }

/**
 * Opens the screen for [destination] whenever it changes, clearing the back stack. The last
 * destination handled is saved, so recreating the activity (e.g. rotating the phone) keeps the
 * current screen instead of going back to the start one.
 */
@Composable
fun StartRouting(destination: StartDestination, navController: NavController) {
  var routedDestination by rememberSaveable { mutableStateOf<StartDestination?>(null) }

  LaunchedEffect(destination) {
    if (destination == routedDestination) return@LaunchedEffect
    val targetRoute =
        when (destination) {
          // The splash screen hides the app until the start screen is known
          StartDestination.LOADING -> return@LaunchedEffect
          StartDestination.SIGNIN -> Route.SIGNIN
          StartDestination.PERSONAL_INFO -> Route.PERSONAL_INFO
          StartDestination.HOME -> Route.HOME
        }
    routedDestination = destination
    navController.navigate(targetRoute) {
      popUpTo(0) { inclusive = true }
      launchSingleTop = true
    }
  }
}

/**
 * Opens the [route] of a tapped notification or an opened alert link, above Home. It waits for
 * Home, so a cold start isn't undone by [StartRouting] clearing the back stack, and a signed-out
 * user signs in first. Must come after [StartRouting].
 */
@Composable
fun NotificationRouting(
    route: String?,
    destination: StartDestination,
    navController: NavController,
    onOpened: () -> Unit,
) {
  LaunchedEffect(route, destination) {
    if (route == null || destination != StartDestination.HOME) return@LaunchedEffect
    try {
      navController.navigate(route) { launchSingleTop = true }
    } catch (_: IllegalArgumentException) {
      // MainActivity is exported, so the route may come from another app and not exist
    }
    onOpened()
  }
}

/**
 * The Add pets onboarding step. [addPetsContent] draws the screen; tests replace it to avoid the
 * real ViewModel and Firebase.
 */
fun NavGraphBuilder.addPetsDestination(
    navController: NavController,
    addPetsContent: @Composable (onBack: () -> Unit, onDone: () -> Unit) -> Unit =
        { onBack, onDone ->
          AddPetsScreen(onBack = onBack, onDone = onDone)
        },
) {
  composable(Route.ADD_PETS) {
    addPetsContent(
        { navController.popBackStackSafely() },
        {
          // Onboarding is over: Back from Home must not return to it
          navController.navigate(Route.HOME) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
          }
        },
    )
  }
}

/**
 * Home and the screens it opens. [homeContent] draws Home, [reportMissingContent] the Report
 * missing screen, [alertDetailContent] an alert's detail, [addPetContent] Add pets opened from
 * Home, [petProfileContent] one of the user's pets, [reportSightingContent] Report sighting (for an
 * alert, or none from the Camera tab), [mapContent] the Map tab, [profileContent] the Helper
 * profile (Profile tab), [editProfileContent] the profile form it opens, [mySightingsContent] the
 * user's own sightings, also opened from the Helper profile, [editPetContent] the edit form of a
 * pet, [linkTagContent] the screen linking an NFC tag to a pet, [myAlertContent] the owner's own
 * alert, opened from a missing pet on Home, [thanksContent] "Thank your helpers", opened from My
 * alert once the pet is home, [settingsContent] the Settings screen, and [blockedUsersContent] the
 * user's block list, opened from the Helper profile and from Settings; tests replace them to use
 * hand-built states instead of the real ViewModels.
 */
fun NavGraphBuilder.homeDestinations(
    navController: NavController,
    homeContent: @Composable (HomeNavigation) -> Unit = { navigation ->
      HomeScreen(
          onReportMissingClick = navigation.onReportMissingClick,
          onAlertClick = navigation.onAlertClick,
          onSeenPetClick = navigation.onSeenPetClick,
          onAddPetClick = navigation.onAddPetClick,
          onPetClick = navigation.onPetClick,
          onMissingPetClick = navigation.onMissingPetClick,
          onMapClick = navigation.onMapClick,
          onCameraClick = navigation.onCameraClick,
          onProfileClick = navigation.onProfileClick,
          onScanTagClick = navigation.onScanTagClick,
          onNotificationsClick = navigation.onNotificationsClick,
          onSettingsClick = navigation.onSettingsClick,
      )
    },
    notificationsContent:
        @Composable
        (onBack: () -> Unit, onOpenAlert: (alertId: String) -> Unit) -> Unit =
        { onBack, onOpenAlert ->
          NotificationsScreen(onBack = onBack, onOpenAlert = onOpenAlert)
        },
    myAlertContent:
        @Composable
        (
            alertId: String,
            foundSent: Boolean,
            onFoundSentHandled: () -> Unit,
            onHowFound: () -> Unit,
            onBack: () -> Unit,
        ) -> Unit =
        { alertId, foundSent, onFoundSentHandled, onHowFound, onBack ->
          MyAlertScreen(
              viewModel = viewModel(key = alertId, factory = MyAlertViewModel.Factory(alertId)),
              onBack = onBack,
              onHowFound = onHowFound,
              reloadAfterFound = foundSent,
              onReloadAfterFoundHandled = onFoundSentHandled,
              onThankHelpers = { navController.navigate(Route.thanks(alertId)) },
          )
        },
    thanksContent: @Composable (alertId: String, onDone: () -> Unit) -> Unit = { alertId, onDone ->
      ThanksScreen(
          viewModel = viewModel(key = alertId, factory = ThanksViewModel.Factory(alertId)),
          onDone = onDone,
      )
    },
    foundFormContent:
        @Composable
        (alertId: String, onDone: () -> Unit, onBack: () -> Unit) -> Unit =
        { alertId, onDone, onBack ->
          FoundFormScreen(
              viewModel =
                  viewModel(key = "found-$alertId", factory = FoundFormViewModel.Factory(alertId)),
              onDone = onDone,
              onBack = onBack,
          )
        },
    reportMissingContent: @Composable (onDone: () -> Unit) -> Unit = { onDone ->
      ReportMissingScreen(
          onBack = onDone,
          onPublished = onDone,
          // My alert replaces Report missing, so Back from it returns to Home
          onOpenAlert = { alertId ->
            navController.navigate(Route.myAlert(alertId)) {
              popUpTo(Route.REPORT_MISSING) { inclusive = true }
            }
          },
      )
    },
    alertDetailContent:
        @Composable
        (alertId: String, onReportSighting: () -> Unit, onBack: () -> Unit) -> Unit =
        { alertId, onReportSighting, onBack ->
          AlertDetailScreen(
              viewModel = viewModel(factory = AlertDetailViewModel.Factory),
              alertId = alertId,
              onReportSighting = onReportSighting,
              onBack = onBack,
          )
        },
    addPetContent: @Composable (onDone: () -> Unit) -> Unit = { onDone ->
      AddPetsScreen(onBack = onDone, onDone = onDone, isOnboarding = false)
    },
    reportSightingContent: @Composable (alertId: String?, onDone: () -> Unit) -> Unit =
        { alertId, onDone ->
          val viewModel: ReportSightingViewModel =
              viewModel(factory = ReportSightingViewModel.Factory)
          LaunchedEffect(alertId) { alertId?.let(viewModel::preselectAlert) }
          ReportSightingScreen(viewModel = viewModel, onSubmitted = onDone, onBack = onDone)
        },
    scanTagContent:
        @Composable
        (onBack: () -> Unit, onReportSighting: (alertId: String?) -> Unit) -> Unit =
        { onBack, onReportSighting ->
          ScanTagScreen(onBack = onBack, onReportSighting = onReportSighting)
        },
    petProfileContent:
        @Composable
        (
            petId: String,
            onBack: () -> Unit,
            onEdit: (String) -> Unit,
            onLinkTag: (String) -> Unit,
            onDeleted: () -> Unit,
        ) -> Unit =
        { petId, onBack, onEdit, onLinkTag, onDeleted ->
          PetProfileScreen(
              viewModel = viewModel(factory = PetProfileViewModel.Factory),
              petId = petId,
              deleteViewModel = viewModel(key = petId, factory = EditPetViewModel.factory(petId)),
              onBack = onBack,
              onEdit = onEdit,
              onLinkTag = onLinkTag,
              onDeleted = onDeleted,
          )
        },
    linkTagContent: @Composable (petId: String, onDone: () -> Unit) -> Unit = { petId, onDone ->
      LinkTagScreen(
          viewModel = viewModel(key = petId, factory = LinkTagViewModel.factory(petId)),
          onDone = onDone,
          onCancel = onDone,
      )
    },
    editPetContent: @Composable (petId: String, onDone: () -> Unit) -> Unit = { petId, onDone ->
      EditPetScreen(petId = petId, onBack = onDone, onSaved = onDone)
    },
    mapContent: @Composable (onBack: () -> Unit, onAlertClick: (String) -> Unit) -> Unit =
        { onBack, onAlertClick ->
          AlertsMapScreen(onBack = onBack, onAlertClick = onAlertClick)
        },
    profileContent: @Composable (HelperProfileNavigation) -> Unit = { navigation ->
      HelperProfileScreen(navigation = navigation)
    },
    editProfileContent: @Composable (onDone: () -> Unit) -> Unit = { onDone ->
      PersonalInfoScreen(onBack = onDone, onSaved = onDone)
    },
    mySightingsContent:
        @Composable
        (onBack: () -> Unit, onOpenAlert: (alertId: String) -> Unit) -> Unit =
        { onBack, onOpenAlert ->
          MySightingsScreen(onBack = onBack, onOpenAlert = onOpenAlert)
        },
    settingsContent: @Composable (onBack: () -> Unit, onBlockedUsersClick: () -> Unit) -> Unit =
        { onBack, onBlockedUsersClick ->
          SettingsScreen(onBack = onBack, onBlockedUsersClick = onBlockedUsersClick)
        },
    blockedUsersContent: @Composable (onBack: () -> Unit) -> Unit = { onBack ->
      BlockedUsersScreen(onBack = onBack)
    },
) {
  // Every click below is ignored while a transition is running (the screen is not RESUMED), so
  // two quick taps open one screen. Callbacks with an argument check the entry themselves, as
  // dropUnlessResumed only wraps () -> Unit.
  composable(Route.HOME) { entry ->
    homeContent(
        HomeNavigation(
            onReportMissingClick =
                dropUnlessResumed { navController.navigate(Route.REPORT_MISSING) },
            onAlertClick = { alertId ->
              if (entry.isResumed()) navController.navigate(Route.alertDetail(alertId))
            },
            onSeenPetClick = { alertId ->
              if (entry.isResumed()) navController.navigate(Route.reportSighting(alertId))
            },
            onAddPetClick = dropUnlessResumed { navController.navigate(Route.ADD_PET) },
            onPetClick = { petId ->
              if (entry.isResumed()) navController.navigate(Route.petProfile(petId))
            },
            onMissingPetClick = { alertId ->
              if (entry.isResumed()) navController.navigate(Route.myAlert(alertId))
            },
            onMapClick = dropUnlessResumed { navController.navigate(Route.MAP) },
            onCameraClick = dropUnlessResumed { navController.navigate(Route.NEW_SIGHTING) },
            onProfileClick = dropUnlessResumed { navController.navigate(Route.PROFILE) },
            onNotificationsClick =
                dropUnlessResumed { navController.navigate(Route.NOTIFICATIONS) },
            onScanTagClick = dropUnlessResumed { navController.navigate(Route.SCAN_TAG) },
            onSettingsClick = dropUnlessResumed { navController.navigate(Route.SETTINGS) },
        )
    )
  }
  composable(Route.SETTINGS) {
    settingsContent(
        dropUnlessResumed { navController.popBackStackSafely() },
        dropUnlessResumed { navController.navigate(Route.BLOCKED_USERS) },
    )
  }
  composable(Route.BLOCKED_USERS) {
    blockedUsersContent(dropUnlessResumed { navController.popBackStackSafely() })
  }
  composable(Route.NOTIFICATIONS) { entry ->
    notificationsContent({ navController.popBackStackSafely() }) { alertId ->
      if (entry.isResumed()) navController.navigate(Route.myAlert(alertId))
    }
  }
  composable(Route.SCAN_TAG) { entry ->
    scanTagContent(
        dropUnlessResumed { navController.popBackStackSafely() },
        { alertId ->
          if (entry.isResumed()) {
            navController.navigate(
                if (alertId == null) Route.NEW_SIGHTING else Route.reportSighting(alertId)
            )
          }
        },
    )
  }

  composable(Route.PROFILE) {
    profileContent(
        HelperProfileNavigation(
            onHomeClick =
                dropUnlessResumed { navController.popBackStack(Route.HOME, inclusive = false) },
            onMapClick = dropUnlessResumed { navController.navigate(Route.MAP) },
            onCameraClick = dropUnlessResumed { navController.navigate(Route.NEW_SIGHTING) },
            onEditProfileClick = dropUnlessResumed { navController.navigate(Route.EDIT_PROFILE) },
            onMySightingsClick = dropUnlessResumed { navController.navigate(Route.MY_SIGHTINGS) },
            onBlockedUsersClick = dropUnlessResumed { navController.navigate(Route.BLOCKED_USERS) },
        )
    )
  }
  composable(Route.EDIT_PROFILE) { editProfileContent { navController.popBackStackSafely() } }
  composable(Route.MY_SIGHTINGS) { entry ->
    mySightingsContent({ navController.popBackStackSafely() }) { alertId ->
      if (entry.isResumed()) navController.navigate(Route.alertDetail(alertId))
    }
  }
  composable(Route.MAP) { entry ->
    mapContent({ navController.popBackStackSafely() }) { alertId ->
      if (entry.isResumed()) navController.navigate(Route.alertDetail(alertId))
    }
  }
  composable(Route.ADD_PET) { addPetContent { navController.popBackStackSafely() } }
  composable(Route.PET_PROFILE) { entry ->
    petProfileContent(
        entry.arguments?.getString(Route.PET_ID).orEmpty(),
        { navController.popBackStackSafely() },
        { petId -> if (entry.isResumed()) navController.navigate(Route.editPet(petId)) },
        { petId -> if (entry.isResumed()) navController.navigate(Route.linkTag(petId)) },
        // The pet no longer exists: back to Home, with its profile removed from the back stack
        { navController.popBackStack(Route.HOME, inclusive = false) },
    )
  }
  composable(Route.LINK_TAG) { entry ->
    linkTagContent(entry.arguments?.getString(Route.PET_ID).orEmpty()) {
      navController.popBackStackSafely()
    }
  }
  composable(Route.EDIT_PET) { entry ->
    editPetContent(entry.arguments?.getString(Route.PET_ID).orEmpty()) {
      navController.popBackStackSafely()
    }
  }
  composable(Route.REPORT_MISSING) { reportMissingContent { navController.popBackStackSafely() } }
  composable(Route.ALERT_DETAIL) { entry ->
    val alertId = entry.arguments?.getString(Route.ALERT_ID).orEmpty()
    alertDetailContent(
        alertId,
        dropUnlessResumed { navController.navigate(Route.reportSighting(alertId)) },
        // Back to the screen it was opened from: Home, the Map or a notification
        { navController.popBackStackSafely() },
    )
  }
  composable(Route.REPORT_SIGHTING) { entry ->
    reportSightingContent(entry.arguments?.getString(Route.ALERT_ID)) {
      navController.popBackStackSafely()
    }
  }
  composable(Route.NEW_SIGHTING) {
    reportSightingContent(null) { navController.popBackStackSafely() }
  }
  composable(Route.MY_ALERT) { entry ->
    val alertId = entry.arguments?.getString(Route.ALERT_ID).orEmpty()
    // Set by the found form; read as a flow and cleared once handled, not during composition
    val foundSent by
        entry.savedStateHandle
            .getStateFlow(Route.FOUND_SENT_RESULT, false)
            .collectAsStateWithLifecycle()
    // "Yes, Milo is home" closes the alert in My alert itself (#666); only "How was Milo found?"
    // on the "Milo is home!" screen opens the form
    myAlertContent(
        alertId,
        foundSent,
        { entry.savedStateHandle[Route.FOUND_SENT_RESULT] = false },
        dropUnlessResumed { navController.navigate(Route.foundForm(alertId)) },
    ) {
      navController.popBackStackSafely()
    }
  }
  // Back to the "My pet is home" screen
  composable(Route.THANKS) { entry ->
    thanksContent(entry.arguments?.getString(Route.ALERT_ID).orEmpty()) {
      navController.popBackStackSafely()
    }
  }
  // Send, Skip and Back all return to "Milo is home!" in My alert
  composable(Route.FOUND_FORM) { entry ->
    val alertId = entry.arguments?.getString(Route.ALERT_ID).orEmpty()
    foundFormContent(
        alertId,
        {
          navController
              .getBackStackEntry(Route.MY_ALERT)
              .savedStateHandle
              .set(Route.FOUND_SENT_RESULT, true)
          navController.popBackStackSafely()
        },
        { navController.popBackStackSafely() },
    )
  }
}

/** Where Home can send the user. */
data class HomeNavigation(
    val onReportMissingClick: () -> Unit,
    val onAlertClick: (alertId: String) -> Unit,
    /** Opens Report sighting for an alert's pet ("I have seen this pet"). */
    val onSeenPetClick: (alertId: String) -> Unit = {},
    val onAddPetClick: () -> Unit = {},
    val onPetClick: (petId: String) -> Unit = {},
    /** Opens My alert for one of the user's missing pets. */
    val onMissingPetClick: (alertId: String) -> Unit = {},
    val onMapClick: () -> Unit = {},
    val onCameraClick: () -> Unit = {},
    val onProfileClick: () -> Unit = {},
    val onScanTagClick: () -> Unit = {},
    /** Opens the Notifications screen (the bell). */
    val onNotificationsClick: () -> Unit = {},
    /** Opens the Settings screen (the gear). */
    val onSettingsClick: () -> Unit = {},
)
