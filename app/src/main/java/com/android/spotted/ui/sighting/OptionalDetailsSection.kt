// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.sighting

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.android.spotted.R
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object OptionalDetailsSectionTestTags {
  /** The "More details (optional)" row that opens and folds the details. */
  const val TOGGLE = "reportSighting_moreDetails"
  /** "3 details added", only while some are chosen. */
  const val COUNT = "reportSighting_moreDetailsCount"
  /** The direction and the chips, only while open. */
  const val CONTENT = "reportSighting_moreDetailsContent"
}

/**
 * How far a finger must drag down on the row to open it, so a small slip while scrolling doesn't.
 */
private const val OPEN_DRAG_DP = 24

/**
 * The optional part of Report a sighting (#677): the direction and the detail chips, folded behind
 * a "More details (optional)" row so that Send stays close to the required fields. A tap opens or
 * folds it, a drag down opens it. While folded, the row says how many details are chosen, so
 * nothing is hidden by surprise. [expanded] is kept by the caller, so it survives rotation.
 */
@Composable
internal fun OptionalDetailsSection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    detailsCount: Int,
    content: @Composable () -> Unit,
) {
  val chevronRotation by
      animateFloatAsState(targetValue = if (expanded) 90f else -90f, label = "chevron")
  val stateText =
      stringResource(
          if (expanded) R.string.sighting_details_expanded else R.string.sighting_details_collapsed
      )
  val openDragPx = with(LocalDensity.current) { OPEN_DRAG_DP.dp.toPx() }
  var dragged by remember { mutableFloatStateOf(0f) }
  val dragState = rememberDraggableState { delta ->
    dragged += delta
    if (!expanded && dragged > openDragPx) {
      dragged = 0f
      onExpandedChange(true)
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(SpottedTheme.colors.surface)
                .clickable(role = Role.Button) { onExpandedChange(!expanded) }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStarted = { dragged = 0f },
                )
                .semantics { stateDescription = stateText }
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag(OptionalDetailsSectionTestTags.TOGGLE),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
            stringResource(R.string.sighting_more_details),
            style = jakarta(15, 20f, 700, SpottedTheme.colors.ink),
        )
        if (detailsCount > 0) {
          Text(
              pluralStringResource(
                  R.plurals.sighting_details_added,
                  detailsCount,
                  detailsCount,
              ),
              style = jakarta(12, 16f, 600, SpottedTheme.colors.blueText),
              modifier = Modifier.testTag(OptionalDetailsSectionTestTags.COUNT),
          )
        }
      }
      Icon(
          painterResource(R.drawable.ic_chevron_left),
          contentDescription = null,
          tint = SpottedTheme.colors.textSecondary,
          modifier = Modifier.size(20.dp).rotate(chevronRotation),
      )
    }
    AnimatedVisibility(visible = expanded) {
      Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.testTag(OptionalDetailsSectionTestTags.CONTENT),
      ) {
        content()
      }
    }
  }
}
