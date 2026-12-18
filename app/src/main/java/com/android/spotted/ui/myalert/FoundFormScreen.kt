// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.myalert

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.spotted.R
import com.android.spotted.model.Location
import com.android.spotted.model.alert.FoundCondition
import com.android.spotted.model.alert.FoundHow
import com.android.spotted.ui.addpets.ChipFlow
import com.android.spotted.ui.addpets.FormChip
import com.android.spotted.ui.components.MapPicker
import com.android.spotted.ui.components.SpottedTopBar
import com.android.spotted.ui.components.asString
import com.android.spotted.ui.theme.SpottedTheme
import com.android.spotted.ui.theme.jakarta

object FoundFormScreenTestTags {
  const val SCREEN = "foundFormScreen"
  const val BACK = "foundFormBack"
  const val LOCATION_CARD = "foundFormLocationCard"
  const val HOW_CARD = "foundFormHowCard"
  const val CONDITION_CARD = "foundFormConditionCard"
  const val SEND = "foundFormSend"
  const val SKIP = "foundFormSkip"
  const val LOADING = "foundFormLoading"
  const val ERROR = "foundFormError"

  fun howChip(how: FoundHow) = "foundFormHow_${how.name}"

  fun conditionChip(condition: FoundCondition) = "foundFormCondition_${condition.name}"
}

@Composable
fun FoundFormScreen(
    viewModel: FoundFormViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  LaunchedEffect(state.sent) { if (state.sent) onDone() }
  FoundFormContent(
      state = state,
      petName = state.alert?.petName ?: stringResource(R.string.found_form_your_pet),
      onLocationChange = viewModel::setLocation,
      onHowChange = viewModel::setHow,
      onConditionChange = viewModel::setCondition,
      onSend = viewModel::submit,
      // Skip saves nothing: back to "Milo is home!"
      onSkip = onBack,
      onBack = onBack,
  )
}

@Composable
fun FoundFormContent(
    state: FoundFormUiState,
    petName: String,
    onLocationChange: (Location) -> Unit = {},
    onHowChange: (FoundHow) -> Unit = {},
    onConditionChange: (FoundCondition) -> Unit = {},
    onSend: () -> Unit = {},
    onSkip: () -> Unit = {},
    onBack: () -> Unit = {},
) {
  // Leaving while Send runs would lose its "details saved" signal, and "Milo is home!" would still
  // offer the form: Back waits for the save, like Skip. Still handled, so it doesn't leave anyway.
  val back = { if (state.canSkip) onBack() }
  BackHandler(onBack = back)
  val colors = SpottedTheme.colors
  Column(
      modifier =
          Modifier.fillMaxSize()
              .background(colors.screenBackground)
              .paint(
                  painterResource(R.drawable.background_textures),
                  contentScale = ContentScale.Crop,
              )
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 52.dp)
              .testTag(FoundFormScreenTestTags.SCREEN),
      verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SpottedTopBar(
        title = stringResource(R.string.found_form_title, petName),
        subtitle = stringResource(R.string.found_form_subtitle),
        onBack = back,
        backTestTag = FoundFormScreenTestTags.BACK,
    )

    if (state.isLoading) {
      CircularProgressIndicator(modifier = Modifier.testTag(FoundFormScreenTestTags.LOADING))
    } else {
      state.errorMessage?.let { message ->
        Text(
            message.asString(),
            style = jakarta(13, 18f, FontWeight.Medium, colors.error),
            modifier = Modifier.testTag(FoundFormScreenTestTags.ERROR),
        )
      }

      FoundFormCard(
          title = stringResource(R.string.found_form_where, petName),
          testTag = FoundFormScreenTestTags.LOCATION_CARD,
      ) {
        MapPicker(
            location = state.foundLocation,
            radiusKm = 0,
            onLocationChange = onLocationChange,
            title = stringResource(R.string.found_form_where, petName),
            modifier = Modifier.fillMaxWidth().height(96.dp),
        )
      }

      FoundFormCard(
          title = stringResource(R.string.found_form_title, petName),
          testTag = FoundFormScreenTestTags.HOW_CARD,
      ) {
        ChipFlow {
          FoundHow.entries
              .filter { it != FoundHow.UNKNOWN }
              .forEach { how ->
                FormChip(
                    text = stringResource(foundHowLabel(how)),
                    selected = state.how == how,
                    role = Role.RadioButton,
                    testTag = FoundFormScreenTestTags.howChip(how),
                    onClick = { onHowChange(how) },
                )
              }
        }
      }

      FoundFormCard(
          title = stringResource(R.string.found_form_how_is, petName),
          testTag = FoundFormScreenTestTags.CONDITION_CARD,
      ) {
        ChipFlow {
          FoundCondition.entries.forEach { condition ->
            FormChip(
                text =
                    stringResource(
                        when (condition) {
                          FoundCondition.FINE -> R.string.found_form_condition_fine
                          FoundCondition.INJURED -> R.string.found_form_condition_injured
                          FoundCondition.UNKNOWN -> R.string.found_form_dont_know
                        }
                    ),
                selected = state.condition == condition,
                role = Role.RadioButton,
                testTag = FoundFormScreenTestTags.conditionChip(condition),
                onClick = { onConditionChange(condition) },
            )
          }
        }
        Text(
            stringResource(R.string.found_form_computed, petName),
            style = jakarta(12, 16f, FontWeight.Medium, colors.textSecondary),
        )
      }

      Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Button(
            onClick = onSend,
            enabled = state.canSubmit,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = colors.blue,
                    contentColor = colors.onAccent,
                ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag(FoundFormScreenTestTags.SEND),
        ) {
          if (state.isSubmitting) {
            CircularProgressIndicator(
                color = colors.onAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.height(20.dp),
            )
          } else {
            Text(
                stringResource(R.string.found_form_send),
                style = jakarta(15, 20f, FontWeight.Bold, colors.onAccent),
            )
          }
        }
        TextButton(
            onClick = onSkip,
            enabled = state.canSkip,
            modifier = Modifier.fillMaxWidth().testTag(FoundFormScreenTestTags.SKIP),
        ) {
          Text(
              stringResource(R.string.found_form_skip),
              style = jakarta(14, 18f, FontWeight.Bold, colors.textSecondary),
          )
        }
      }
    }
  }
}

@Composable
private fun FoundFormCard(title: String, testTag: String, content: @Composable () -> Unit) {
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .background(SpottedTheme.colors.surface, RoundedCornerShape(22.dp))
              .padding(16.dp)
              .testTag(testTag),
      verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
        title.uppercase(),
        style = jakarta(11, 16f, FontWeight.Bold, SpottedTheme.colors.textLabel),
    )
    content()
  }
}

@StringRes
private fun foundHowLabel(how: FoundHow): Int =
    when (how) {
      FoundHow.CAME_HOME_ALONE -> R.string.found_form_how_came_home_alone
      FoundHow.APP_SIGHTING -> R.string.found_form_how_app_sighting
      FoundHow.TAG_SCAN -> R.string.found_form_how_tag_scan
      FoundHow.NEIGHBOUR_OR_POSTER -> R.string.found_form_how_neighbour_or_poster
      FoundHow.SHELTER_OR_VET -> R.string.found_form_how_shelter_or_vet
      FoundHow.OTHER -> R.string.add_pets_species_other
      FoundHow.UNKNOWN -> R.string.found_form_dont_know
    }
