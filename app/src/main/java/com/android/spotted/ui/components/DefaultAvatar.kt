// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import com.android.spotted.R
import com.android.spotted.model.Pet.Species
import com.android.spotted.ui.theme.SpottedTheme

/** Who a [DefaultAvatar] stands for, and the illustration drawn for them. */
enum class AvatarKind(@DrawableRes val drawable: Int) {
  USER(R.drawable.avatar_person),
  CAT(R.drawable.avatar_cat),
  DOG(R.drawable.avatar_dog),
  /** A pet of another species: a paw. */
  OTHER_PET(R.drawable.avatar_paw),
}

/** The illustration of a pet of this species; a paw when the species is unknown (null). */
fun Species?.avatarKind(): AvatarKind =
    when (this) {
      Species.CAT -> AvatarKind.CAT
      Species.DOG -> AvatarKind.DOG
      Species.OTHER,
      null -> AvatarKind.OTHER_PET
    }

object DefaultAvatarTestTags {
  /** The illustration of [kind], e.g. `defaultAvatar_cat`. */
  fun illustration(kind: AvatarKind) = "defaultAvatar_${kind.name.lowercase()}"
}

/**
 * What stands for a user or a pet without a photo (#546): a flat illustration in the profile
 * avatar's colours, centred on their background, so it reads the same in light and dark mode.
 *
 * Screens draw the photo, if any, on top of it: the illustration then shows while the photo loads
 * and if it fails to load. The caller sets the size and shape through [modifier].
 *
 * @param illustrationFraction the illustration's size, as a share of the box's smaller side.
 * @param contentDescription read by TalkBack; null when the photo or a nearby text already names
 *   who it is.
 */
@Composable
fun DefaultAvatar(
    kind: AvatarKind,
    modifier: Modifier = Modifier,
    illustrationFraction: Float = 0.58f,
    contentDescription: String? = null,
) {
  val colors = SpottedTheme.colors
  Box(
      modifier
          // Named: one element for TalkBack, whose name is the illustration's, so the caller's
          // tag on this box finds the description too
          .then(
              if (contentDescription != null) Modifier.semantics(mergeDescendants = true) {}
              else Modifier
          )
          .background(colors.profileAvatar),
      contentAlignment = Alignment.Center,
  ) {
    // Icon keeps the illustration's proportions inside the space it gets
    Icon(
        painterResource(kind.drawable),
        contentDescription = contentDescription,
        tint = colors.profileInitial,
        modifier =
            Modifier.fillMaxSize(illustrationFraction)
                .testTag(DefaultAvatarTestTags.illustration(kind)),
    )
  }
}
