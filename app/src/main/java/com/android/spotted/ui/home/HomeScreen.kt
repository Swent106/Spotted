// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.ui.components.AvatarKind
import com.android.spotted.ui.components.DefaultAvatar
import com.android.spotted.ui.components.RequestLocationPermissionOnce
import com.android.spotted.ui.components.asString
import com.android.spotted.ui.components.avatarKind
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta
import java.text.BreakIterator

/** Test tags of the Home screen (`<feature>_<element>`). */
object HomeScreenTestTags {
  const val SCREEN = "home_screen"
  const val BODY = "home_body"
  const val SETTINGS_BUTTON = "home_settingsButton"
  const val SNACKBAR = "home_snackbar"
  const val NOTIFICATIONS_BUTTON = "home_notificationsButton"
  const val NOTIFICATIONS_BADGE = "home_notificationsBadge"
  const val ERROR_MESSAGE = "home_errorMessage"
  const val PETS_TITLE = "home_petsTitle"
  const val PETS_LOADER = "home_petsLoader"
  const val PETS_ERROR = "home_petsError"
  const val PETS_RETRY = "home_petsRetry"
  const val PETS_EMPTY = "home_petsEmpty"
  const val PETS_CAROUSEL = "home_petsCarousel"
  const val ALERTS_TITLE = "home_alertsTitle"
  const val ALERTS_LOADER = "home_alertsLoader"
  const val ALERTS_ERROR = "home_alertsError"
  const val ALERTS_RETRY = "home_alertsRetry"
  const val ALERTS_EMPTY = "home_alertsEmpty"
  const val ALERT_CAROUSEL = "home_alertCarousel"
  const val OFFLINE_BANNER = "home_offlineBanner"
  const val OFFLINE_RETRY = "home_offlineRetry"
  const val REPORT_MISSING_BUTTON = "home_reportMissingButton"
  const val SCAN_TAG_BUTTON = "home_scanTagButton"
  const val ADD_PET_BUTTON = "home_addPetButton"
  const val AVATAR = "home_avatar"
  const val TAB_BAR = "home_tabBar"
  const val TAB_HOME = "home_tabHome"
  const val TAB_MAP = "home_tabMap"
  const val TAB_CAMERA = "home_tabCamera"
  const val TAB_PROFILE = "home_tabProfile"
  const val WAITING_BANNER = "home_waitingBanner"
  const val WAITING_SHEET = "home_waitingSheet"
  const val WAITING_CLOSE = "home_waitingClose"
  const val WAITING_ERROR = "home_waitingError"
  const val DELETE_DIALOG = "home_deleteDialog"
  const val DELETE_CONFIRM = "home_deleteConfirm"
  const val DELETE_CANCEL = "home_deleteCancel"
  const val SENT_SNACKBAR = "home_sentSnackbar"

  fun petCard(petId: String) = "home_pet_$petId"

  /** "I have seen this pet" on the card of the alert [alertId]. */
  fun seenPetButton(alertId: String) = "home_seenPet_$alertId"

  fun missingBadge(petId: String) = "home_missingBadge_$petId"

  fun alertCard(alertId: String) = "home_alert_$alertId"

  fun alertDistance(alertId: String) = "home_alertDistance_$alertId"

  fun waitingRow(sightingId: String) = "home_waitingRow_$sightingId"

  fun waitingDelete(sightingId: String) = "home_waitingDelete_$sightingId"
}

/** String resources of the Home screen that tests check. */
object HomeScreenTexts {
  val PETS_TITLE = R.string.home_pets_title
  val NO_PETS = R.string.home_no_pets
  val NO_LOST_PETS = R.string.home_no_lost_pets
  val RETRY = R.string.retry
  /** The app-wide banner already says the phone is offline: this only says which alerts show. */
  val OFFLINE_ALERTS = R.string.home_offline_alerts
  val ADD_PET = R.string.home_add_pet
  val SEEN_PET = R.string.home_seen_pet
  val REPORT_MISSING = R.string.home_report_missing
  /** Read by accessibility services for the NFC button of the header. */
  val SCAN_TAG = R.string.home_scan_tag
}

/**
 * Home screen wired to its [HomeViewModel]. Navigation is done by the caller through the callbacks.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    onReportMissingClick: () -> Unit = {},
    onAlertClick: (alertId: String) -> Unit = {},
    /** "I have seen this pet" on an alert card: reports a sighting of that pet. */
    onSeenPetClick: (alertId: String) -> Unit = {},
    onAddPetClick: () -> Unit = {},
    onPetClick: (petId: String) -> Unit = {},
    onMissingPetClick: (alertId: String) -> Unit = {},
    onMapClick: () -> Unit = {},
    onCameraClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onScanTagClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  // Home stays in the back stack: reload it when coming back, so a pet just reported missing or
  // a profile change (radius, home) shows up. The first time, the ViewModel has just loaded
  var shownBefore by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(Unit) { if (shownBefore) viewModel.refresh() else shownBefore = true }
  // Once granted, reload so "600 m away" is measured from the GPS instead of the home area
  RequestLocationPermissionOnce(onGranted = viewModel::refresh)
  HomeScreenContent(
      state = state,
      onReportMissingClick = onReportMissingClick,
      onAddPetClick = onAddPetClick,
      onPetClick = onPetClick,
      onMissingPetClick = onMissingPetClick,
      onMapClick = onMapClick,
      onCameraClick = onCameraClick,
      onProfileClick = onProfileClick,
      onScanTagClick = onScanTagClick,
      onAlertClick = onAlertClick,
      onSeenPetClick = onSeenPetClick,
      onRetryClick = viewModel::refresh,
      onNotificationsClick = onNotificationsClick,
      onWaitingBannerClick = viewModel::openWaitingSheet,
      onWaitingSheetClose = viewModel::closeWaitingSheet,
      onWaitingDeleteClick = viewModel::askToDeleteWaiting,
      onWaitingDeleteConfirm = viewModel::confirmDeleteWaiting,
      onWaitingDeleteCancel = viewModel::cancelDeleteWaiting,
      onSentSightingShown = viewModel::sentSightingShown,
      onSettingsClick = onSettingsClick,
  )
}

/** Stateless Home ("Near you") screen, from the Figma frame "01 · Near you". */
@Composable
fun HomeScreenContent(
    state: HomeUiState,
    onReportMissingClick: () -> Unit = {},
    onAlertClick: (alertId: String) -> Unit = {},
    onSeenPetClick: (alertId: String) -> Unit = {},
    onRetryClick: () -> Unit = {},
    onAddPetClick: () -> Unit = {},
    onPetClick: (petId: String) -> Unit = {},
    onMissingPetClick: (alertId: String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onMapClick: () -> Unit = {},
    onCameraClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onScanTagClick: () -> Unit = {},
    onWaitingBannerClick: () -> Unit = {},
    onWaitingSheetClose: () -> Unit = {},
    onWaitingDeleteClick: (sightingId: String) -> Unit = {},
    onWaitingDeleteConfirm: () -> Unit = {},
    onWaitingDeleteCancel: () -> Unit = {},
    onSentSightingShown: () -> Unit = {},
) {
  var isOpeningPetProfile by remember { mutableStateOf(false) }
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) isOpeningPetProfile = false
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
  val snackbarHostState = remember { SnackbarHostState() }
  // "Your sighting of Milo was sent": marked as shown once it is gone, as a new state would cancel
  // it. It waits for the "Waiting to send" sheet to close, as it would be hidden behind it.
  val sentMessage = state.sentSighting?.let { sentMessage(it) }
  LaunchedEffect(state.sentSighting, state.isWaitingSheetOpen) {
    if (sentMessage != null && !state.isWaitingSheetOpen) {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(SentSnackbarVisuals(sentMessage))
      onSentSightingShown()
    }
  }

  Box(
      Modifier.fillMaxSize()
          .background(SpottedTheme.colors.screenBackground)
          .testTag(HomeScreenTestTags.SCREEN)
  ) {
    // The tab bar is the Scaffold's bottom bar, so the list ends above it: no item can be
    // hidden behind the tab bar, whatever the screen size or the number of items
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
          // The "sighting sent" message is the only snackbar on Home
          SnackbarHost(snackbarHostState, Modifier.testTag(HomeScreenTestTags.SNACKBAR)) { data ->
            SentSnackbar(data.visuals.message)
          }
        },
        bottomBar = {
          Box(Modifier.fillMaxWidth().navigationBarsPadding(), Alignment.Center) {
            TabBar(onClicks = listOf({}, onMapClick, onCameraClick, onProfileClick))
          }
        },
    ) { innerPadding ->
      HomeList(
          state = state,
          onReportMissingClick = onReportMissingClick,
          onAlertClick = onAlertClick,
          onSeenPetClick = onSeenPetClick,
          onRetryClick = onRetryClick,
          onAddPetClick = onAddPetClick,
          onPetClick = { petId ->
            if (!isOpeningPetProfile) {
              isOpeningPetProfile = true
              onPetClick(petId)
            }
          },
          // Same guard: a double tap must not open the alert twice
          onMissingPetClick = { alertId ->
            if (!isOpeningPetProfile) {
              isOpeningPetProfile = true
              onMissingPetClick(alertId)
            }
          },
          onSettingsClick = onSettingsClick,
          onNotificationsClick = onNotificationsClick,
          onScanTagClick = onScanTagClick,
          onWaitingBannerClick = onWaitingBannerClick,
          modifier = Modifier.padding(innerPadding),
      )
    }
  }

  if (state.isWaitingSheetOpen) {
    WaitingSightingsSheet(
        sightings = state.waitingSightings,
        errorMessage = state.waitingErrorMessage?.asString(),
        onDeleteClick = onWaitingDeleteClick,
        onClose = onWaitingSheetClose,
    )
  }
  if (state.waitingDeleteId != null) {
    DeleteWaitingDialog(onConfirm = onWaitingDeleteConfirm, onCancel = onWaitingDeleteCancel)
  }
}

/** Header, "Your pets", "Lost near you" and the Report missing button, in one lazy list. */
@Composable
private fun HomeList(
    state: HomeUiState,
    onReportMissingClick: () -> Unit,
    onAlertClick: (alertId: String) -> Unit,
    onSeenPetClick: (alertId: String) -> Unit,
    onRetryClick: () -> Unit,
    onAddPetClick: () -> Unit,
    onPetClick: (petId: String) -> Unit,
    onMissingPetClick: (alertId: String) -> Unit,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onScanTagClick: () -> Unit,
    onWaitingBannerClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
  // Lazy, so that a long list of lost pets only composes what is on screen
  LazyColumn(
      modifier = modifier.fillMaxSize().testTag(HomeScreenTestTags.BODY),
      contentPadding =
          PaddingValues(start = LIST_SIDE_PADDING, end = LIST_SIDE_PADDING, bottom = 16.dp),
  ) {
    item(key = "header") {
      HomeHeader(
          state = state,
          onReportMissingClick = onReportMissingClick,
          onRetryClick = onRetryClick,
          onAddPetClick = onAddPetClick,
          onPetClick = onPetClick,
          onMissingPetClick = onMissingPetClick,
          onSettingsClick = onSettingsClick,
          onNotificationsClick = onNotificationsClick,
          onScanTagClick = onScanTagClick,
          modifier = Modifier.fullBleed(LIST_SIDE_PADDING),
      )
    }

    waitingBanner(state, onWaitingBannerClick)

    lostPetsSection(state, onAlertClick, onSeenPetClick, onRetryClick)
  }
}

/** Space between the screen's sides and Home's content, as in the Figma. */
internal val LIST_SIDE_PADDING = 20.dp

/**
 * Lets an item of a list padded by [sidePadding] on each side span the whole width anyway, like the
 * light blue header of the Figma, while the other items keep the padding.
 */
internal fun Modifier.fullBleed(sidePadding: Dp): Modifier = layout { measurable, constraints ->
  val extra = (sidePadding * 2).roundToPx()
  val width = constraints.maxWidth + extra
  val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
  layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/**
 * The light blue block at the top of Home (Figma "05 · Home"): the greeting and its buttons, "Your
 * pets", then "Report my pet missing". The red button sits under the user's pets, the ones it is
 * about, and scrolls away with them instead of floating over the alerts (a change from the Figma,
 * decided by the team).
 */
@Composable
private fun HomeHeader(
    state: HomeUiState,
    onReportMissingClick: () -> Unit,
    onRetryClick: () -> Unit,
    onAddPetClick: () -> Unit,
    onPetClick: (petId: String) -> Unit,
    onMissingPetClick: (alertId: String) -> Unit,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onScanTagClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
  val headerColor = SpottedTheme.colors.blueTint
  Column(modifier.fillMaxWidth()) {
    HeaderBlock(headerColor) {
      Header(
          state.userName,
          state.userPhotoUrl,
          state.pendingSightings,
          onScanTagClick,
          onSettingsClick,
          onNotificationsClick,
      )
      state.errorMessage?.let { message ->
        Spacer(Modifier.height(8.dp))
        Text(
            message.asString(),
            style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.error),
            modifier = Modifier.testTag(HomeScreenTestTags.ERROR_MESSAGE),
        )
      }
      PetsSection(state, onRetryClick, onAddPetClick, onPetClick, onMissingPetClick)
      Spacer(Modifier.height(16.dp))
      ReportMissingButton(onReportMissingClick)
    }
    // The drips hang in their own space under the block, inside the header item: they scroll
    // with it and never cover what comes next
    Canvas(Modifier.fillMaxWidth().height(Drips.SPACE)) { drawDrips(headerColor) }
  }
}

/** The light blue block with rounded bottom corners that holds the header's [content]. */
@Composable
private fun HeaderBlock(color: Color, content: @Composable ColumnScope.() -> Unit) {
  Column(
      Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
          .background(color)
          .padding(start = LIST_SIDE_PADDING, end = LIST_SIDE_PADDING, top = 12.dp, bottom = 20.dp),
      content = content,
  )
}

/** Shape of the two drips under the header, measured on the Figma. */
private object Drips {
  /** Height kept under the header for the drips: the long one and its drop end above it. */
  val SPACE = 60.dp

  /** The short drip, a rounded tail: its centre, as a fraction of the width, and its size. */
  const val SHORT_X_FRACTION = 0.38f
  val SHORT_WIDTH = 26.dp
  val SHORT_LENGTH = 14.dp
  /** How far from the centre the tail's curves bend, so its tip is round. */
  val SHORT_TIP_BEND = 6.dp

  /** The long drip, a rounded bar that starts inside the header, then a drop under it. */
  const val LONG_X_FRACTION = 0.845f
  val LONG_WIDTH = 16.dp
  val LONG_OVERLAP = 16.dp
  val LONG_LENGTH = 56.dp
  val DROP_OFFSET = 54.dp
  val DROP_RADIUS = 5.dp

  /** Starts the drips one pixel inside the header, so no seam shows between the two. */
  const val SEAM_PX = 1f
}

/**
 * The two decorative drips under the header, from the Figma, drawn from the top of their own space:
 * a short one at about 38 % of the width, and a long one near the right edge with a drop under it.
 */
private fun DrawScope.drawDrips(color: Color) {
  // Short drip: a rounded tail
  val shortX = size.width * Drips.SHORT_X_FRACTION
  val shortWidth = Drips.SHORT_WIDTH.toPx()
  val tipY = Drips.SHORT_LENGTH.toPx()
  val bend = Drips.SHORT_TIP_BEND.toPx()
  drawPath(
      Path().apply {
        moveTo(shortX - shortWidth / 2, -Drips.SEAM_PX)
        cubicTo(shortX - shortWidth / 4, 0f, shortX - bend, tipY, shortX, tipY)
        cubicTo(
            shortX + bend,
            tipY,
            shortX + shortWidth / 4,
            0f,
            shortX + shortWidth / 2,
            -Drips.SEAM_PX,
        )
        close()
      },
      color,
  )
  // Long drip and its drop
  val longX = size.width * Drips.LONG_X_FRACTION
  val longWidth = Drips.LONG_WIDTH.toPx()
  drawRoundRect(
      color,
      topLeft = Offset(longX - longWidth / 2, -Drips.LONG_OVERLAP.toPx()),
      size = Size(longWidth, Drips.LONG_LENGTH.toPx()),
      cornerRadius = CornerRadius(longWidth / 2),
  )
  drawCircle(
      color,
      radius = Drips.DROP_RADIUS.toPx(),
      center = Offset(longX, Drips.DROP_OFFSET.toPx()),
  )
}

/** "Report my pet missing": the only filled red button of Home, its most important action. */
@Composable
private fun ReportMissingButton(onClick: () -> Unit) {
  val red = SpottedTheme.colors.lostRed
  val shape = RoundedCornerShape(26.dp)
  Button(
      onClick = onClick,
      shape = shape,
      colors = ButtonDefaults.buttonColors(containerColor = red),
      contentPadding = PaddingValues(horizontal = 16.dp),
      modifier =
          Modifier.fillMaxWidth()
              .height(52.dp)
              .shadow(8.dp, shape, ambientColor = red, spotColor = red)
              .testTag(HomeScreenTestTags.REPORT_MISSING_BUTTON),
  ) {
    Image(
        painterResource(R.drawable.ic_alert_circle),
        contentDescription = null,
        colorFilter = ColorFilter.tint(SpottedTheme.colors.onAccent),
    )
    Spacer(Modifier.width(10.dp))
    Text(
        stringResource(HomeScreenTexts.REPORT_MISSING),
        style = jakarta(16, 20f, FontWeight.Bold, SpottedTheme.colors.onAccent),
    )
  }
}

/**
 * The first word of [userName], the full profile name (e.g. "Rayen ELAFRIT"), or an empty string
 * while there is no name.
 */
internal fun firstName(userName: String): String = userName.trim().split(Regex("\\s+")).first()

/**
 * The first character of [name] as the user sees it, in upper case: a whole emoji or accented
 * letter, never half of one. Empty for an empty name.
 */
internal fun avatarInitial(name: String): String {
  if (name.isEmpty()) return ""
  val iterator = BreakIterator.getCharacterInstance()
  iterator.setText(name)
  return name.substring(0, iterator.next()).uppercase()
}

/**
 * "Hey Rayen" (just "Hey" while there is no name), then the scan a tag, settings and notifications
 * buttons.
 */
@Composable
private fun Header(
    userName: String,
    photoUrl: String?,
    pendingSightings: Int,
    onScanTagClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
) {
  val firstName = firstName(userName)
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    // Avatar: the profile photo; else the initial on blue, as in the Figma; else the default one
    val avatarModifier = Modifier.size(44.dp).clip(CircleShape).testTag(HomeScreenTestTags.AVATAR)
    if (photoUrl == null && firstName.isNotEmpty()) {
      Box(
          contentAlignment = Alignment.Center,
          modifier = avatarModifier.background(SpottedTheme.colors.blue),
      ) {
        Text(
            avatarInitial(firstName),
            style = jakarta(18, 22f, FontWeight.Bold, SpottedTheme.colors.onAccent),
        )
      }
    } else {
      PetPhoto(
          photoUrl,
          avatarModifier.background(SpottedTheme.colors.avatarBackground),
          kind = AvatarKind.USER,
      )
    }
    Spacer(Modifier.width(12.dp))
    Text(
        if (firstName.isEmpty()) stringResource(R.string.home_greeting)
        else stringResource(R.string.home_greeting_name, firstName),
        style = jakarta(22, 28f, FontWeight.Bold, SpottedTheme.colors.ink),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
    )
    HeaderButton(
        R.drawable.ic_nfc,
        stringResource(HomeScreenTexts.SCAN_TAG),
        onScanTagClick,
        HomeScreenTestTags.SCAN_TAG_BUTTON,
    )
    HeaderButton(
        R.drawable.ic_gear,
        stringResource(R.string.home_settings),
        onSettingsClick,
        HomeScreenTestTags.SETTINGS_BUTTON,
    )
    HeaderButton(
        R.drawable.ic_bell,
        stringResource(R.string.home_notifications),
        onNotificationsClick,
        HomeScreenTestTags.NOTIFICATIONS_BUTTON,
        badgeCount = pendingSightings,
    )
  }
}

/**
 * A 40 dp white circle with a 20 dp icon as in the Figma, inside a 48 dp touch target, with a red
 * badge when [badgeCount] is above 0 ("9+" above 9).
 */
@Composable
private fun HeaderButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    tag: String,
    badgeCount: Int = 0,
) {
  Box(
      contentAlignment = Alignment.Center,
      modifier =
          Modifier.size(48.dp)
              .clip(RoundedCornerShape(24.dp))
              .clickable(onClick = onClick)
              .testTag(tag),
  ) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.size(40.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(SpottedTheme.colors.surface),
    ) {
      // Tinted: the drawable is black, invisible on the dark surface
      Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
        Image(
            painterResource(icon),
            description,
            colorFilter = ColorFilter.tint(SpottedTheme.colors.ink),
        )
      }
    }
    if (badgeCount > 0) {
      // Fully rounded: the corners are half its height
      val badgeShape = RoundedCornerShape(BADGE_SIZE / 2)
      Text(
          if (badgeCount > 9) "9+" else "$badgeCount",
          style = jakarta(10, 12f, FontWeight.Bold, SpottedTheme.colors.onAccent),
          textAlign = TextAlign.Center,
          modifier =
              // An 18 dp pill with a white ring, overlapping the top right of the circle (Figma)
              Modifier.align(Alignment.TopEnd)
                  .padding(end = 2.dp)
                  .defaultMinSize(minWidth = BADGE_SIZE, minHeight = BADGE_SIZE)
                  .clip(badgeShape)
                  .background(SpottedTheme.colors.lostRed)
                  .border(2.dp, SpottedTheme.colors.surface, badgeShape)
                  .padding(horizontal = 5.dp, vertical = 3.dp)
                  .testTag(HomeScreenTestTags.NOTIFICATIONS_BADGE),
      )
    }
  }
}

/**
 * "Your pets · N", from the Figma frame "05 · Home": a row of round photos, each with its name and
 * a "Missing" or "Safe" pill, ending with "Add" so pets can still be added after skipping that
 * onboarding step. A missing pet opens its alert; the others open their profile. The row scrolls
 * past four pets, edge to edge, and has its own loading, error and empty state.
 */
@Composable
private fun PetsSection(
    state: HomeUiState,
    onRetryClick: () -> Unit,
    onAddPetClick: () -> Unit,
    onPetClick: (petId: String) -> Unit,
    onMissingPetClick: (alertId: String) -> Unit,
) {
  val pets = state.pets
  val error = pets.errorMessage
  val titleStyle = jakarta(14, 18f, FontWeight.SemiBold, SpottedTheme.colors.textSecondary)
  Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
  ) {
    // "Your pets" keeps its own node, so it can still be found by its exact text
    Row {
      Text(
          stringResource(HomeScreenTexts.PETS_TITLE),
          style = titleStyle,
          modifier = Modifier.testTag(HomeScreenTestTags.PETS_TITLE),
      )
      if (pets.items.isNotEmpty()) Text(" · ${pets.items.size}", style = titleStyle)
    }
    when {
      pets.isLoading && pets.items.isEmpty() -> SectionLoader(HomeScreenTestTags.PETS_LOADER)
      error != null && pets.items.isEmpty() -> PetsError(error.asString(), onRetryClick)
      pets.isEmpty ->
          SectionMessage(
              stringResource(HomeScreenTexts.NO_PETS),
              SpottedTheme.colors.textSecondary,
              HomeScreenTestTags.PETS_EMPTY,
          )
    }
    if (!(pets.isLoading && pets.items.isEmpty())) {
      LazyRow(
          horizontalArrangement = Arrangement.spacedBy(18.dp),
          // Edge to edge, so a scrolled row isn't cut 20 dp before the screen edge; the top padding
          // leaves room for the photos' shadow
          contentPadding = PaddingValues(horizontal = LIST_SIDE_PADDING, vertical = 4.dp),
          modifier =
              Modifier.fullBleed(LIST_SIDE_PADDING)
                  .fillMaxWidth()
                  .testTag(HomeScreenTestTags.PETS_CAROUSEL),
      ) {
        items(pets.items, key = { "pet_${it.id}" }) { pet ->
          val alert = state.alertByPetId[pet.id]
          PetBubble(pet.id, pet.name, pet.photoUrl, pet.species, alert, state.nowMillis) {
            if (alert != null) onMissingPetClick(alert.id) else onPetClick(pet.id)
          }
        }
        // A missing pet whose profile is not loaded still gets its bubble, drawn from its alert
        items(state.lostPetsNotListed, key = { "lost_${it.id}" }) { alert ->
          PetBubble(
              alert.petId,
              alert.petName,
              alert.petPhotoUrl,
              alert.petSpecies,
              alert,
              state.nowMillis,
          ) {
            onMissingPetClick(alert.id)
          }
        }
        item(key = "addPet") { AddPetBubble(onAddPetClick) }
      }
    }
    // A refresh that failed keeps the pets and shows the error under them
    if (error != null && pets.items.isNotEmpty()) PetsError(error.asString(), onRetryClick)
  }
}

@Composable
private fun PetsError(message: String, onRetryClick: () -> Unit) {
  SectionError(message, HomeScreenTestTags.PETS_ERROR, HomeScreenTestTags.PETS_RETRY, onRetryClick)
}

/** An error message, with a button to try loading again. */
@Composable
internal fun SectionError(
    message: String,
    tag: String,
    retryTag: String,
    onRetryClick: () -> Unit,
) {
  Column {
    SectionMessage(message, SpottedTheme.colors.error, tag)
    TextButton(onClick = onRetryClick, modifier = Modifier.testTag(retryTag)) {
      Text(
          stringResource(HomeScreenTexts.RETRY),
          style = jakarta(14, 18f, FontWeight.SemiBold, SpottedTheme.colors.blueText),
      )
    }
  }
}

/**
 * One pet of the row: its round photo, its name and a pill. A pet with an open [alert] has a red
 * "Missing" pill, and TalkBack says since when it is lost; the others are "Safe".
 */
@Composable
private fun PetBubble(
    petId: String,
    name: String,
    photoUrl: String?,
    species: Species,
    alert: Alert?,
    nowMillis: Long,
    onClick: () -> Unit,
) {
  val colors = SpottedTheme.colors
  val resources = LocalResources.current
  Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
          Modifier.width(PET_BUBBLE_SIZE)
              .clickable(
                  onClickLabel =
                      stringResource(
                          if (alert != null) R.string.home_see_alert else R.string.home_see_profile,
                          name,
                      ),
                  onClick = onClick,
              )
              .semantics {
                if (alert != null)
                    stateDescription = missingDetail(alert.lostAtMillis, nowMillis, resources)
              }
              .testTag(HomeScreenTestTags.petCard(petId)),
  ) {
    // A white ring around the photo, with a soft shadow
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.size(PET_BUBBLE_SIZE)
                .shadow(4.dp, CircleShape, ambientColor = BUBBLE_SHADOW, spotColor = BUBBLE_SHADOW)
                .background(colors.surface, CircleShape),
    ) {
      PetPhoto(
          photoUrl,
          Modifier.size(PET_BUBBLE_SIZE - PET_BUBBLE_RING * 2)
              .clip(CircleShape)
              .background(colors.avatarBackground),
          kind = species.avatarKind(),
      )
    }
    Spacer(Modifier.height(6.dp))
    Text(
        name,
        style = jakarta(13, 17f, FontWeight.SemiBold, colors.ink),
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(3.dp))
    if (alert != null) {
      StatusPill(
          stringResource(R.string.home_pet_missing),
          colors.missingChipBackground,
          colors.missingChipText,
          Modifier.testTag(HomeScreenTestTags.missingBadge(petId)),
      )
    } else {
      StatusPill(
          stringResource(R.string.home_pet_safe),
          colors.safeChipBackground,
          colors.safeChipText,
      )
    }
  }
}

/** "Missing", "Safe" or "Lost 2 h ago": a small rounded pill. */
@Composable
internal fun StatusPill(
    label: String,
    background: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
  Text(
      label,
      style = jakarta(11, 14f, FontWeight.SemiBold, textColor),
      maxLines = 1,
      modifier =
          modifier
              .clip(RoundedCornerShape(99.dp))
              .background(background)
              .padding(horizontal = 10.dp, vertical = 3.dp),
  )
}

/** "+" in a dashed blue circle, then "Add": the last bubble of the row. */
@Composable
private fun AddPetBubble(onClick: () -> Unit) {
  val blue = SpottedTheme.colors.blue
  val addPet = stringResource(HomeScreenTexts.ADD_PET)
  Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
          Modifier.width(PET_BUBBLE_SIZE)
              .testTag(HomeScreenTestTags.ADD_PET_BUTTON)
              .clickable(onClick = onClick)
              // Read as one "Add a pet" button, not as "+" and "Add"
              .clearAndSetSemantics {
                contentDescription = addPet
                role = Role.Button
                onClick {
                  onClick()
                  true
                }
              },
  ) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.size(PET_BUBBLE_SIZE).drawBehind {
              val stroke = 2.dp.toPx()
              drawCircle(
                  color = blue,
                  radius = (size.minDimension - stroke) / 2,
                  style =
                      Stroke(
                          width = stroke,
                          pathEffect =
                              PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                      ),
              )
            },
    ) {
      Image(
          painterResource(R.drawable.ic_plus),
          contentDescription = null,
          colorFilter = ColorFilter.tint(blue),
          modifier = Modifier.size(26.dp),
      )
    }
    Spacer(Modifier.height(6.dp))
    Text(
        stringResource(R.string.home_pet_add),
        style = jakarta(13, 17f, FontWeight.SemiBold, SpottedTheme.colors.ink),
    )
  }
}

/** Size of a pet's round photo, with its white ring, in "Your pets". */
private val PET_BUBBLE_SIZE = 72.dp

/** Width of the white ring around a pet's photo, inside [PET_BUBBLE_SIZE]. */
private val PET_BUBBLE_RING = 3.dp

/** Height of the notification badge, and its minimum width. */
private val BADGE_SIZE = 18.dp

/** Shadow of the pets' photos: the Figma's rgba(20, 22, 26, 0.12). */
private val BUBBLE_SHADOW = Color(0x1F14161A)

@Composable
internal fun SectionLoader(tag: String) {
  Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(Modifier.testTag(tag))
  }
}

@Composable
internal fun SectionMessage(message: String, color: Color, tag: String) {
  Text(
      message,
      style = jakarta(14, 18f, FontWeight.SemiBold, color),
      modifier =
          Modifier.padding(top = 12.dp)
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(SpottedTheme.colors.surface)
              .padding(16.dp)
              .testTag(tag),
  )
}

/**
 * Photo loaded from its URL with Coil, over the [kind]'s default avatar (#546), which shows alone
 * when [url] is null, and while the photo loads or if it fails. Without [kind] (a sighting's photo,
 * not someone's), only the background shows then. Coil loads nothing in Android Studio previews, so
 * the fake "preview://" URLs use local drawables there.
 */
@Composable
internal fun PetPhoto(url: String?, modifier: Modifier, kind: AvatarKind? = null) {
  Box(modifier) {
    kind?.let { DefaultAvatar(it, Modifier.matchParentSize()) }
    val previewRes = if (LocalInspectionMode.current) PREVIEW_PHOTOS[url] else null
    if (previewRes != null) {
      Image(
          painterResource(previewRes),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.matchParentSize(),
      )
    } else if (url != null) {
      AsyncImage(
          model = url,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.matchParentSize(),
      )
    }
  }
}

// ------------------------------------------ Preview ------------------------------------------

private val PREVIEW_PHOTOS =
    mapOf(
        "preview://luna" to R.drawable.hero_helper_4,
        "preview://milo" to R.drawable.hero_pet_lost,
        "preview://nala" to R.drawable.hero_helper_2,
    )

private const val PREVIEW_NOW = 1_000_000_000_000L
private const val HOUR = 3_600_000L

private val previewState =
    HomeUiState(
        userName = "Rayen",
        homeArea = "Geneva",
        pets =
            HomeSection(
                listOf(
                    Pet(
                        id = "pixel",
                        ownerId = "me",
                        name = "Pixel",
                        species = Species.CAT,
                        photoUrls = listOf("preview://milo"),
                    ),
                    Pet(
                        id = "luna",
                        ownerId = "me",
                        name = "Luna",
                        species = Species.DOG,
                        photoUrls = listOf("preview://luna"),
                    ),
                )
            ),
        // Pixel is missing: its card is red
        ownLostPets =
            listOf(
                Alert(
                    id = "pixel-alert",
                    petId = "pixel",
                    ownerId = "me",
                    lastKnownLocation = Location(latitude = 46.2, longitude = 6.14),
                    lostAtMillis = PREVIEW_NOW - 2 * HOUR,
                    petName = "Pixel",
                    petSpecies = Species.CAT,
                    petPhotoUrls = listOf("preview://milo"),
                )
            ),
        carouselAlerts =
            HomeSection(
                listOf(
                    Alert(
                        id = "milo",
                        petId = "milo",
                        ownerId = "someone",
                        lastKnownLocation = Location(latitude = 46.2, longitude = 6.14),
                        lostAtMillis = PREVIEW_NOW - 2 * HOUR,
                        petName = "Milo",
                        petSpecies = Species.CAT,
                        petPhotoUrls = listOf("preview://milo"),
                    ),
                    Alert(
                        id = "nala",
                        petId = "nala",
                        ownerId = "someone-else",
                        lastKnownLocation = Location(latitude = 46.19, longitude = 6.14),
                        lostAtMillis = PREVIEW_NOW - 30 * HOUR,
                        petName = "Nala",
                        petSpecies = Species.DOG,
                        petPhotoUrls = listOf("preview://nala"),
                    ),
                )
            ),
        lostPetsCount = 2,
        nowMillis = PREVIEW_NOW,
    )

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeScreenContentPreview() {
  HomeScreenContent(state = previewState)
}

/** Larger system font: the carousel cards grow and keep their distance chip. */
@Preview(
    name = "Font scale 1.3",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    fontScale = 1.3f,
)
@Composable
private fun HomeScreenContentLargeFontPreview() {
  HomeScreenContent(state = previewState)
}

@Preview(name = "Empty", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeScreenContentEmptyPreview() {
  HomeScreenContent(state = HomeUiState(userName = "Rayen", homeArea = "Geneva"))
}

@Preview(name = "Loading", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeScreenContentLoadingPreview() {
  HomeScreenContent(
      state =
          HomeUiState(
              userName = "Rayen",
              pets = HomeSection(isLoading = true),
              carouselAlerts = HomeSection(isLoading = true),
          )
  )
}
