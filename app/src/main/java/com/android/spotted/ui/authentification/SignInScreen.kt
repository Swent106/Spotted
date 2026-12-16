// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.authentification

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.spotted.R
import com.android.spotted.ui.theme.SpottedIllustration
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

/** Test tags used by UI tests to find the elements of the Sign-In screen. */
object SignInScreenTestTags {
  const val SCREEN = "signInScreen"
  const val GOOGLE_BUTTON = "signInGoogleButton"
  const val LOADER = "signInLoader"
  const val ERROR_MESSAGE = "signInErrorMessage"
}

/**
 * Stateless Sign-In screen: shows a loader while [SignInUiState.isLoading] and the error message on
 * failure.
 *
 * When the content fits, the screen doesn't scroll: the free height is shared out so it stays
 * centred. On a short screen or with a large font it scrolls, so the button stays reachable. In
 * landscape (wider than tall) the illustration goes on the left and the sign-in part on the right.
 */
@Composable
fun SignInContent(state: SignInUiState, onSignInClick: () -> Unit) {
  BoxWithConstraints(
      modifier =
          Modifier.fillMaxSize()
              .background(SpottedTheme.colors.screenBackground)
              .testTag(SignInScreenTestTags.SCREEN)
  ) {
    if (maxWidth > maxHeight) {
      // Read here: inside the Row, BoxWithConstraints' maxHeight isn't reachable
      val screenHeight = maxHeight
      Row(
          horizontalArrangement = Arrangement.spacedBy(24.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
      ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
        ) {
          Hero()
          CommunityCount()
        }
        // Same fallback as portrait: centred when it fits, scrolls on a short screen or with a
        // large font, so the button and the error stay reachable
        Column(
            verticalArrangement = Arrangement.Center,
            modifier =
                Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = screenHeight)
                    .padding(vertical = 12.dp),
        ) {
          Brand()
          Spacer(Modifier.height(12.dp))
          Heading()
          Spacer(Modifier.height(16.dp))
          SignInAction(state, onSignInClick)
          Spacer(Modifier.height(16.dp))
          Footer()
        }
      }
    } else {
      // Fills the screen and doesn't scroll when the content fits; on a short screen or with a
      // large font it scrolls instead of pushing the button and the error off screen
      Column(
          verticalArrangement = Arrangement.SpaceBetween,
          modifier =
              Modifier.fillMaxSize()
                  .verticalScroll(rememberScrollState())
                  .heightIn(min = maxHeight)
                  .padding(horizontal = 24.dp, vertical = 16.dp),
      ) {
        // Empty first child: SpaceBetween then leaves the same free space above the content
        Spacer(Modifier)
        Column {
          Brand()
          Spacer(Modifier.height(22.dp))
          Heading()
          Spacer(Modifier.height(22.dp))
          Hero(Modifier.align(Alignment.CenterHorizontally))
        }
        Column {
          CommunityCount()
          Spacer(Modifier.height(24.dp))
          SignInAction(state, onSignInClick)
        }
        Footer()
      }
    }
  }
}

@Composable
private fun Brand() {
  Row(
      horizontalArrangement = Arrangement.spacedBy(12.27.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.height(54.dp),
  ) {
    Image(
        painterResource(R.drawable.spotted_logo),
        contentDescription = stringResource(R.string.sign_in_logo_description),
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.width(53.dp),
    )
    Text(
        stringResource(R.string.app_name),
        style = jakarta(27, 35.59f, 800, SpottedTheme.colors.ink),
    )
  }
}

@Composable
private fun Heading() {
  Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
        "Nobody finds a lost pet alone",
        Modifier.fillMaxWidth(),
        style = jakarta(30, 37f, 800, SpottedTheme.colors.ink),
    )
    Text(
        "Sign in to post an alert for your own pet, and to be told when one goes missing close to you.",
        Modifier.fillMaxWidth(),
        style = jakarta(15, 20f, 500, SpottedTheme.colors.textSecondary),
    )
  }
}

@Composable
private fun CommunityCount() {
  Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
          Modifier.fillMaxWidth()
              .height(59.dp)
              .background(SpottedTheme.colors.inputBackground, RoundedCornerShape(100.dp))
              .padding(start = 14.dp, end = 16.dp),
  ) {
    Image(
        painterResource(R.drawable.ic_watching),
        contentDescription = null,
        modifier = Modifier.padding(1.dp).size(18.dp),
        contentScale = ContentScale.None,
    )
    Text(
        "1 240 people already watching out in Geneva",
        style = jakarta(12, 16f, 600, SpottedTheme.colors.inkSoft),
    )
  }
}

/** The Google button, or a loader in its place while signing in, and the error below. */
@Composable
private fun SignInAction(state: SignInUiState, onSignInClick: () -> Unit) {
  Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth(),
  ) {
    if (state.isLoading) {
      val loadingDescription = stringResource(R.string.sign_in_loading)
      Box(Modifier.height(64.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier =
                Modifier.size(40.dp).testTag(SignInScreenTestTags.LOADER).semantics {
                  contentDescription = loadingDescription
                },
            color = SpottedTheme.colors.ink,
        )
      }
    } else {
      GoogleSignInButton(onSignInClick)
    }

    state.errorMessage?.let { message ->
      Spacer(Modifier.height(8.dp))
      Text(
          message,
          Modifier.fillMaxWidth().testTag(SignInScreenTestTags.ERROR_MESSAGE),
          style = jakarta(13, 18f, 600, SpottedTheme.colors.error, TextAlign.Center),
      )
    }
  }
}

@Composable
private fun Footer() {
  Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
        "Why an account? It keeps alerts tied to a real owner, so only you can confirm sightings of your pet.",
        Modifier.fillMaxWidth(),
        style = jakarta(12, 16f, 500, SpottedTheme.colors.textLabel, TextAlign.Center),
    )
    Text(
        "By continuing you accept the terms and the privacy notice",
        Modifier.fillMaxWidth(),
        style = jakarta(11, 14f, 500, SpottedTheme.colors.textFaint, TextAlign.Center),
    )
  }
}

@Composable
private fun Hero(modifier: Modifier = Modifier) {
  Box(
      modifier
          .width(342.dp)
          .height(220.dp)
          .clip(RoundedCornerShape(27.dp))
          .background(SpottedIllustration.bubbleBlue)
  ) {
    // Carte en fond
    Image(
        painterResource(R.drawable.hero_map),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset((-125).dp, (-9).dp)
                .size(492.dp, 491.dp),
    )
    // Cercles
    Ring(96, 35, 150)
    Ring(60, -1, 222)
    // Photos
    PetPhoto(
        R.drawable.hero_pet_lost,
        138,
        77,
        66.dp,
        SpottedIllustration.bubbleBeige,
        98.dp,
        174.51.dp,
        mirror = true,
    )
    PetPhoto(R.drawable.hero_helper_1, 58, 44, 44.dp, SpottedIllustration.bubbleSlate, 46.dp, 70.dp)
    PetPhoto(
        R.drawable.hero_helper_2,
        240,
        52,
        44.dp,
        SpottedIllustration.bubbleGreen,
        38.dp,
        50.87.dp,
    )
    PetPhoto(
        R.drawable.hero_helper_3,
        78,
        142,
        44.dp,
        SpottedIllustration.bubblePurple,
        68.dp,
        44.dp,
        mirror = true,
    )
    PetPhoto(
        R.drawable.hero_helper_4,
        252,
        140,
        44.dp,
        SpottedIllustration.bubbleGrey,
        40.dp,
        64.dp,
        mirror = true,
    )
    // Pins
    listOf(
            Triple(85, 30, 22),
            Triple(103, 129, 22),
            Triple(282, 129, 22),
            Triple(179, 55, 33),
            Triple(263, 38, 22),
        )
        .forEach { (x, y, s) ->
          Image(
              painterResource(R.drawable.hero_pin),
              contentDescription = null,
              modifier = Modifier.offset(x.dp, y.dp).size(s.dp),
          )
        }
  }
}

@Composable
private fun Ring(x: Int, y: Int, size: Int) =
    Box(
        Modifier.offset(x.dp, y.dp)
            .size(size.dp)
            .border(1.dp, SpottedIllustration.ring, CircleShape)
    )

@Composable
private fun PetPhoto(
    res: Int,
    x: Int,
    y: Int,
    size: Dp,
    bg: Color,
    imgW: Dp,
    imgH: Dp,
    mirror: Boolean = false,
) {
  Box(
      contentAlignment = Alignment.Center,
      modifier =
          Modifier.offset(x.dp, y.dp)
              .size(size)
              .clip(CircleShape)
              .background(bg)
              .border(3.dp, SpottedIllustration.photoBorder, CircleShape),
  ) {
    Image(
        painterResource(res),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier.wrapContentSize(unbounded = true)
                .size(imgW, imgH)
                .graphicsLayer(scaleX = if (mirror) -1f else 1f),
    )
  }
}

@Composable
private fun GoogleSignInButton(onSignInClick: () -> Unit) {
  Button(
      onClick = onSignInClick,
      colors =
          ButtonDefaults.buttonColors(containerColor = SpottedTheme.colors.surface), // Button color
      shape = RoundedCornerShape(50), // Circular edges for the button
      border = BorderStroke(1.dp, SpottedTheme.colors.buttonBorder),
      modifier = Modifier.padding(8.dp).height(48.dp).testTag(SignInScreenTestTags.GOOGLE_BUTTON),
  ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth(),
    ) {
      // Load the Google logo from resources
      Image(
          painter = painterResource(id = R.drawable.google_logo),
          contentDescription = stringResource(R.string.sign_in_google_logo_description),
          modifier = Modifier.size(30.dp).padding(end = 8.dp),
      )

      // Text for the button
      Text(
          text = stringResource(R.string.sign_in_with_google),
          color = SpottedTheme.colors.ink,
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
      )
    }
  }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SignInContentPreview() {
  SignInContent(state = SignInUiState(), onSignInClick = {})
}

@Preview(name = "Small screen", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun SignInContentSmallPreview() {
  SignInContent(state = SignInUiState(), onSignInClick = {})
}

@Preview(name = "Landscape", showBackground = true, widthDp = 844, heightDp = 390)
@Composable
private fun SignInContentLandscapePreview() {
  SignInContent(state = SignInUiState(), onSignInClick = {})
}

@Preview(name = "Loading", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SignInContentLoadingPreview() {
  SignInContent(state = SignInUiState(isLoading = true), onSignInClick = {})
}

@Preview(name = "Error", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SignInContentErrorPreview() {
  SignInContent(state = SignInUiState(errorMessage = "Sign-in cancelled"), onSignInClick = {})
}

/**
 * Stateful entry point of the Sign-In screen.
 *
 * Collects the [SignInViewModel] state, forwards clicks to it, and calls [onSignedIn] once a user
 * is signed in. All the UI lives in the stateless [SignInContent].
 */
@Composable
fun SignInScreen(
    viewModel: SignInViewModel = viewModel(factory = SignInViewModel.Factory),
    credentialManager: CredentialManager? = null,
    onSignedIn: () -> Unit = {},
) {
  val context = LocalContext.current
  val manager = credentialManager ?: remember { CredentialManagerProvider.create(context) }
  val state by viewModel.uiState.collectAsState()

  val currentOnSignedIn by rememberUpdatedState(onSignedIn)
  LaunchedEffect(state.user) { if (state.user != null) currentOnSignedIn() }

  SignInContent(state = state, onSignInClick = { viewModel.signIn(context, manager) })
}
