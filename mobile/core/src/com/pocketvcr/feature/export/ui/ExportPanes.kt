package com.pocketvcr.feature.export.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.components.CopyCaption
import com.pocketvcr.feature.export.ui.components.CopyFrame
import com.pocketvcr.feature.export.ui.components.ExportPreviewPane
import com.pocketvcr.feature.export.ui.components.ExportStepContent
import com.pocketvcr.feature.export.ui.components.StepButton
import com.pocketvcr.ui.hardware.deck.TapeToTape
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay

/**
 * Lays the step out in two panes: its hero in the first, with the copy's caption under it once the copy is done, and
 * its controls in the second with the step's button held at the foot.
 */
@Composable
internal fun ExportPanes(
  tape: Tape,
  step: ExportStep,
  destinations: List<SaveDestination>,
  played: () -> Float,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
  video: @Composable (Modifier) -> Unit = {},
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide),
    horizontalArrangement = Arrangement.spacedBy(Theme.sizes.paneSpacer),
  ) {
    // The hero gives up height before it leaves a short window.
    Column(
      modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      when (step) {
        is ExportStep.Options -> {
          ExportPreviewPane(
            step.preview,
            step.aspect,
            Modifier
              .weight(1f, fill = false)
              .widthIn(max = Theme.sizes.exportHeroWidth)
              .heightIn(max = Theme.sizes.exportHeroHeight),
            playing = step.previewPlaying,
            shown = step.previewShown,
            onToggle = dispatcher.rememberRelay(ExportAction.TogglePreview),
            video = video,
          )
        }
        // While the copy is made, the tape plays in one cassette and records in the other.
        is ExportStep.Progress -> {
          TapeToTape(
            label = tape.displayName(),
            sleeveColor = tape.sleeve.color,
            played = played,
            modifier = Modifier.weight(1f, fill = false).widthIn(max = Theme.sizes.tapeToTape),
            waiting = step.waiting,
            picture = step.picture,
            aspect = step.aspect,
          )
        }
        is ExportStep.Done -> {
          CopyFrame(
            step.picture,
            step.aspect,
            step.length,
            Modifier
              .weight(1f, fill = false)
              .widthIn(max = Theme.sizes.exportHeroWidth)
              .heightIn(max = Theme.sizes.exportCopyHeight),
          )
          CopyCaption(
            name = tape.displayName(),
            choices = step.choices,
            modifier = Modifier.widthIn(max = Theme.sizes.exportHeroWidth),
            centred = true,
          )
        }
        // A copy that failed has no controls to put beside it, so it is laid out in one column.
        is ExportStep.Failed -> {}
      }
    }
    Column(Modifier.width(Theme.sizes.paneWidth).fillMaxHeight()) {
      // The controls start at the top, so they stay put from one step to the next.
      ExportStepContent(
        step = step,
        destinations = destinations,
        dispatcher = dispatcher,
        tapeName = tape.displayName(),
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .scrollUnderBars(rememberScrollState(), WindowInsetsSides.Bottom)
            .padding(vertical = Theme.spacing.md),
        hero = false,
      )
      StepButton(
        step,
        dispatcher,
        Modifier.fillMaxWidth().padding(
          end = Theme.elevation.sm,
          top = Theme.spacing.md,
          bottom = Theme.spacing.screenSide,
        ),
      )
    }
  }
}
