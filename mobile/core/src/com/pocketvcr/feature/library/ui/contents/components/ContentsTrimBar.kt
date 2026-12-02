package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.feature.library.ui.contents.TrimLane
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_done
import com.pocketvcr.resources.contents_fine_trim
import com.pocketvcr.resources.contents_keeps
import com.pocketvcr.resources.contents_order_mark
import com.pocketvcr.resources.contents_undo
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.trim.TrimDraft
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

/**
 * Holds the trim's bar at the foot of a narrow screen.
 */
@Composable
internal fun ContentsTrimStrip(
  entry: ContentsEntry,
  lane: TrimLane,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  BarSheet(modifier) { ContentsTrim(entry, lane, dispatcher) }
}

/**
 * Holds the trim's bar as a card, for the wide screen's pane.
 */
@Composable
internal fun ContentsTrimCard(
  entry: ContentsEntry,
  lane: TrimLane,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  BarCard(modifier) { ContentsTrim(entry, lane, dispatcher) }
}

/**
 * Says how much of the video the trim keeps, over Fine trim, Undo and Done. Undo is dead until an end has moved.
 */
@Composable
private fun ContentsTrim(
  entry: ContentsEntry,
  lane: TrimLane,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        stringResource(Res.string.contents_order_mark, entry.number ?: 1),
        modifier = Modifier.weight(1f),
        style = Theme.typography.cardTitle,
      )
      Text(
        stringResource(Res.string.contents_keeps, lane.draft.part.tapeLength(), lane.draft.length.tapeLength()),
        color = Theme.colors.contentMuted,
        style = Theme.typography.label,
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      val each = Modifier.weight(1f)
      TrimButton(
        Res.string.contents_fine_trim,
        dispatcher.rememberRelay(TapeContentsAction.TrimFine),
        each,
        ButtonVariant.Outline,
      )
      TrimButton(
        Res.string.contents_undo,
        dispatcher.rememberRelay(TapeContentsAction.TrimUndo),
        each,
        ButtonVariant.Outline,
        enabled = lane.changed,
      )
      TrimButton(
        Res.string.contents_action_done,
        dispatcher.rememberRelay(TapeContentsAction.TrimDone),
        each,
        ButtonVariant.Primary,
      )
    }
  }
}

@Composable
private fun TrimButton(
  text: StringResource,
  onClick: () -> Unit,
  modifier: Modifier,
  variant: ButtonVariant,
  enabled: Boolean = true,
) {
  Button(
    onClick = onClick,
    modifier = modifier,
    variant = variant,
    size = ButtonSize.Medium,
    enabled = enabled,
    elevation = if (variant == ButtonVariant.Primary) Theme.elevation.sm else Theme.elevation.none,
  ) {
    FittedText(stringResource(text))
  }
}

@Composable
private fun PreviewTrim(wide: Boolean = false) {
  val entry = contentsState(ContentsSample.Several).rows[1]
  val whole = TrimDraft.whole(entry.sourceLength)
  val lane = TrimLane(entry.id, whole.withStart(3.seconds).draft, baseline = whole)
  if (wide) {
    ContentsTrimCard(entry, lane, dispatcher = {}, modifier = Modifier.padding(Theme.spacing.lg))
  } else {
    ContentsTrimStrip(entry, lane, dispatcher = {})
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsTrimStripPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewTrim() }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsTrimCardPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewTrim(wide = true) }
}

@LargeTextPreview
@Composable
private fun ContentsTrimStripLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewTrim() }
}
