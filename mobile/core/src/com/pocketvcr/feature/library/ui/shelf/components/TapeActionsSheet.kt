package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.AdaptiveSheet
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.summary
import com.pocketvcr.feature.library.ui.contents.components.BarAction
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.feature.library.ui.shelf.TapeMenuItem
import com.pocketvcr.feature.library.ui.shelf.menu
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_joined
import com.pocketvcr.resources.contents_videos
import com.pocketvcr.resources.tape_action_add_videos
import com.pocketvcr.resources.tape_action_contents
import com.pocketvcr.resources.tape_action_edit
import com.pocketvcr.resources.tape_action_export
import com.pocketvcr.resources.tape_action_play
import com.pocketvcr.resources.tape_action_remove
import com.pocketvcr.resources.tape_action_remove_note
import com.pocketvcr.resources.tape_action_trim
import com.pocketvcr.resources.tape_copy_only
import com.pocketvcr.resources.tape_copy_only_outside
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@Composable
internal fun TapeActionsSheet(
  tape: Tape?,
  summary: TapeSummary?,
  zone: TimeZone,
  anchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  // The sheet keeps showing the tape it was opened for while it slides away.
  var shown by remember { mutableStateOf(tape to summary) }
  if (tape != null && summary != null) shown = tape to summary

  AdaptiveSheet(
    visible = tape != null,
    onDismiss = dispatcher.rememberRelay(ShelfAction.CloseActions),
    anchor = anchor.bounds,
    modifier = modifier,
  ) {
    val (current, counts) = shown
    if (current == null || counts == null) return@AdaptiveSheet
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Column {
        Text(current.name ?: current.shotAt.toTapeDate(zone).date(), style = Theme.typography.title)
        Text(
          stringResource(
            Res.string.contents_joined,
            pluralStringResource(Res.plurals.contents_videos, counts.videos, counts.videos),
            counts.running.tapeLength(),
          ),
          color = Theme.colors.contentMuted,
          style = Theme.typography.caption,
        )
        if (counts.copyOnly > 0) {
          Text(
            pluralStringResource(
              if (counts.copyOnlyOutside) Res.plurals.tape_copy_only_outside else Res.plurals.tape_copy_only,
              counts.copyOnly,
              counts.copyOnly,
            ),
            color = Theme.colors.contentMuted,
            style = Theme.typography.caption,
          )
        }
      }
      val menu = counts.menu()
      val id = current.id
      if (TapeMenuItem.Play in menu) {
        Button(
          text = Res.string.tape_action_play,
          onClick = { dispatcher(ShelfAction.Play(id)) },
          modifier = Modifier.fillMaxWidth(),
          leadingIcon = Icons.Play,
        )
      }
      val tiles = menu.filter { it != TapeMenuItem.Play && it != TapeMenuItem.Remove }
      // Four tiles are two rows of two, and Trim as a fifth makes it three and two.
      tiles.chunked(if (tiles.size > MostTilesInTwos) WideRow else NarrowRow).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          row.forEach { item -> MenuTile(item, id, dispatcher, Modifier.weight(1f)) }
        }
      }
      if (TapeMenuItem.Remove in menu) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Button(
            text = Res.string.tape_action_remove,
            onClick = { dispatcher(ShelfAction.Remove(id)) },
            variant = ButtonVariant.DangerOutline,
            size = ButtonSize.Small,
          )
          // Left out for a tape that plays its own copies: removing it can delete the last one.
          if (counts.copyOnly == 0) {
            Text(
              Res.string.tape_action_remove_note,
              modifier = Modifier.weight(1f),
              color = Theme.colors.contentMuted,
              style = Theme.typography.caption,
            )
          }
        }
      }
    }
  }
}

private const val MostTilesInTwos = 4
private const val NarrowRow = 2
private const val WideRow = 3

@Composable
private fun MenuTile(
  item: TapeMenuItem,
  id: TapeId,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val (text, icon, action) =
    when (item) {
      TapeMenuItem.Trim -> Triple(Res.string.tape_action_trim, Icons.Trim, ShelfAction.Trim(id))
      TapeMenuItem.AddVideos -> Triple(Res.string.tape_action_add_videos, Icons.Add, ShelfAction.AddVideos(id))
      TapeMenuItem.OnThisTape -> Triple(Res.string.tape_action_contents, Icons.TapeList, ShelfAction.OpenContents(id))
      TapeMenuItem.Edit -> Triple(Res.string.tape_action_edit, Icons.Rename, ShelfAction.Edit(id))
      TapeMenuItem.Export -> Triple(Res.string.tape_action_export, Icons.Share, ShelfAction.Export(id))
      TapeMenuItem.Play, TapeMenuItem.Remove -> return
    }
  BarAction(stringResource(text), icon, onClick = { dispatcher(action) }, modifier = modifier)
}

private fun previewTape(parts: Int): Tape {
  val part = { index: Int -> wholeVideo(PartId("part-$index"), VideoRef.Kept("video-$index.mp4"), 3.minutes) }
  return tape(parts = List(parts, part))
}

private fun tape(parts: List<TapePart>): Tape =
  Tape(
    id = TapeId("tape"),
    name = "Lake weekend",
    parts = parts,
    frame = DefaultTapeFrame,
    addedAt = Instant.parse("2026-11-13T16:05:00Z"),
    sleeve = Sleeve.Teal,
  )

// Number of videos on the tape.
private class TapeActionsSheetProvider : PreviewParameterProvider<Int> {
  override val values = sequenceOf(1, 5)
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun TapeActionsSheetPreview(
  @PreviewParameter(TapeActionsSheetProvider::class) parts: Int,
) {
  val tape = previewTape(parts)
  PreviewTheme { TapeActionsSheet(tape, tape.summary(), TimeZone.UTC, rememberPanelAnchor(), dispatcher = {}) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun TapeActionsSheetCopyOnlyPreview() {
  val tape = previewTape(3)
  val summary = tape.summary(copyOnly = setOf(tape.parts[1].id))
  PreviewTheme { TapeActionsSheet(tape, summary, TimeZone.UTC, rememberPanelAnchor(), dispatcher = {}) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun TapeActionsSheetCopyOnlyLimitedPreview() {
  val tape = previewTape(3)
  val copied = setOf(tape.parts[1].id)
  val summary = tape.summary(copyOnly = copied, outside = copied)
  PreviewTheme { TapeActionsSheet(tape, summary, TimeZone.UTC, rememberPanelAnchor(), dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun TapeActionsSheetLargeTextPreview() {
  val tape = previewTape(5)
  PreviewTheme {
    TapeActionsSheet(tape, tape.summary(), TimeZone.UTC, rememberPanelAnchor(), dispatcher = {})
  }
}
