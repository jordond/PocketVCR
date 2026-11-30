package com.pocketvcr.feature.export.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.components.ExportPreviewPane
import com.pocketvcr.feature.export.ui.components.ExportStepContent
import com.pocketvcr.feature.export.ui.components.StepButton
import com.pocketvcr.ui.hardware.deck.TapeToTape
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher

@Composable
internal fun ExportPanes(
  tape: Tape,
  step: ExportStep,
  destinations: List<SaveDestination>,
  played: () -> Float,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  val options = step as? ExportStep.Options
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide),
    horizontalArrangement = Arrangement.spacedBy(Theme.sizes.paneSpacer),
  ) {
    // The preview gives up height before the cassette under it leaves a short window.
    Column(
      modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (options != null) {
        ExportPreviewPane(
          options.preview,
          options.aspect,
          Modifier.weight(1f, fill = false).widthIn(max = Theme.sizes.exportPreviewMax),
        )
      }
      // While the copy is made, the tape plays in one cassette and records in the other.
      if (step is ExportStep.Progress) {
        TapeToTape(
          label = tape.displayName(),
          sleeveColor = tape.sleeve.color,
          played = played,
          modifier = Modifier.weight(1f, fill = false).widthIn(max = Theme.sizes.exportPreviewMax),
          waiting = step.waiting,
          picture = step.picture,
          aspect = step.aspect,
        )
      } else {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(Modifier.weight(1f, fill = false)) {
            TapeCassette(
              tape = tape,
              mark = step.mark(),
              played = played,
              dispatcher = dispatcher,
              widest = if (options != null) Theme.sizes.exportTapeBeside else Theme.sizes.exportPreviewMax,
            )
          }
          options?.contents?.let { ContentsTags(it) }
        }
      }
    }
    Column(
      modifier =
        Modifier
          .width(Theme.sizes.paneWidth)
          .fillMaxHeight()
          .verticalScroll(rememberScrollState())
          .padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl, Alignment.CenterVertically),
    ) {
      ExportStepContent(
        step = step,
        destinations = destinations,
        dispatcher = dispatcher,
        modifier = Modifier.fillMaxWidth(),
        preview = false,
      )
      StepButton(
        step,
        dispatcher,
        Modifier.fillMaxWidth().padding(end = Theme.elevation.sm, bottom = Theme.elevation.sm),
      )
    }
  }
}
