package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_done
import com.pocketvcr.resources.contents_action_picture
import com.pocketvcr.resources.contents_order_mark
import com.pocketvcr.resources.contents_picture_flip
import com.pocketvcr.resources.contents_picture_reset
import com.pocketvcr.resources.contents_picture_turn
import com.pocketvcr.ui.contents.ContentsEntry
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource

/**
 * Holds the picture's bar at the foot of a narrow screen.
 */
@Composable
internal fun ContentsPictureStrip(
  entry: ContentsEntry,
  turn: PictureTurn,
  onDone: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  BarSheet(modifier) { ContentsPicture(entry, turn, onDone, dispatcher) }
}

/**
 * Holds the picture's bar as a card, for the wide screen's pane.
 */
@Composable
internal fun ContentsPictureCard(
  entry: ContentsEntry,
  turn: PictureTurn,
  onDone: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  BarCard(modifier) { ContentsPicture(entry, turn, onDone, dispatcher) }
}

/**
 * Names the video over Turn, Flip and Reset. Each takes effect at once. Reset is dead while the picture is as its
 * video has it.
 */
@Composable
private fun ContentsPicture(
  entry: ContentsEntry,
  turn: PictureTurn,
  onDone: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val colors = Theme.colors
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs / 2)) {
        Text(stringResource(Res.string.contents_action_picture), style = Theme.typography.cardTitle)
        Text(
          stringResource(Res.string.contents_order_mark, entry.number ?: 1),
          color = colors.contentMuted,
          style = Theme.typography.label,
        )
      }
      IconButton(Icons.Check, stringResource(Res.string.contents_action_done), onClick = onDone)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      val tile = Modifier.weight(1f)
      BarAction(
        stringResource(Res.string.contents_picture_turn),
        Icons.Turn,
        onClick = { dispatcher(TapeContentsAction.Turn(entry.id)) },
        modifier = tile,
        fill = colors.highlight,
      )
      BarAction(
        stringResource(Res.string.contents_picture_flip),
        Icons.Flip,
        onClick = { dispatcher(TapeContentsAction.Flip(entry.id)) },
        modifier = tile,
      )
      BarAction(
        stringResource(Res.string.contents_picture_reset),
        Icons.Reset,
        onClick = { dispatcher(TapeContentsAction.ResetPicture(entry.id)) },
        modifier = tile,
        enabled = turn != PictureTurn.None,
      )
    }
  }
}

@Composable
private fun PreviewPicture(
  turn: PictureTurn = PictureTurn.None,
  wide: Boolean = false,
) {
  val entry = contentsState(ContentsSample.Several).rows[1]
  if (wide) {
    ContentsPictureCard(entry, turn, onDone = {}, dispatcher = {}, modifier = Modifier.padding(Theme.spacing.lg))
  } else {
    ContentsPictureStrip(entry, turn, onDone = {}, dispatcher = {})
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsPictureStripPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewPicture() }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsPictureTurnedPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewPicture(PictureTurn(quarters = 1)) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsPictureCardPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewPicture(wide = true) }
}

@LargeTextPreview
@Composable
private fun ContentsPictureStripLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewPicture() }
}
