package com.pocketvcr.feature.library.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.tape_action_add_videos
import com.pocketvcr.resources.tape_action_contents
import com.pocketvcr.resources.tape_action_edit
import com.pocketvcr.resources.tape_action_export
import com.pocketvcr.resources.tape_action_play
import com.pocketvcr.resources.tape_action_remove
import com.pocketvcr.resources.tape_action_remove_note
import com.pocketvcr.resources.tape_action_trim
import com.pocketvcr.resources.tape_menu_count
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.AdaptiveSheet
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.rememberPanelAnchor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The menu of a tape on the shelf. Its items are [menu], and under its name it counts the videos against the tape's limit. */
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
            Res.string.tape_menu_count,
            counts.videos,
            TapeLimits.MostVideos,
            counts.running.tapeLength(),
          ),
          color = Theme.colors.contentMuted,
          style = Theme.typography.caption,
        )
      }
      counts.menu().forEach { item -> MenuItem(item, current, dispatcher) }
      Text(
        Res.string.tape_action_remove_note,
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
  }
}

@Composable
private fun MenuItem(
  item: TapeMenuItem,
  tape: Tape,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val id = tape.id
  when (item) {
    TapeMenuItem.Play -> {
      Button(
        text = Res.string.tape_action_play,
        onClick = { dispatcher(ShelfAction.Play(id)) },
        fullWidth = true,
        leadingIcon = Icons.Play,
      )
    }
    TapeMenuItem.Trim -> {
      OutlineItem(Res.string.tape_action_trim) { dispatcher(ShelfAction.Trim(id)) }
    }
    TapeMenuItem.AddVideos -> {
      OutlineItem(Res.string.tape_action_add_videos, Icons.Add) { dispatcher(ShelfAction.AddVideos(id)) }
    }
    TapeMenuItem.OnThisTape -> {
      OutlineItem(Res.string.tape_action_contents, Icons.TapeList) { dispatcher(ShelfAction.OpenContents(id)) }
    }
    TapeMenuItem.Edit -> {
      OutlineItem(Res.string.tape_action_edit, Icons.Rename) { dispatcher(ShelfAction.Edit(id)) }
    }
    TapeMenuItem.Export -> {
      OutlineItem(Res.string.tape_action_export) { dispatcher(ShelfAction.Export(id)) }
    }
    TapeMenuItem.Remove -> {
      OutlineItem(Res.string.tape_action_remove) { dispatcher(ShelfAction.Remove(id)) }
    }
  }
}

@Composable
private fun OutlineItem(
  text: StringResource,
  icon: ImageVector? = null,
  onClick: () -> Unit,
) {
  Button(text = text, onClick = onClick, variant = ButtonVariant.Outline, fullWidth = true, leadingIcon = icon)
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

@Preview
@Composable
private fun TapeActionsSheetOfSeveralPreview() {
  val tape = previewTape(5)
  Theme { TapeActionsSheet(tape, tape.summary(), TimeZone.UTC, rememberPanelAnchor(), dispatcher = {}) }
}

@Preview
@Composable
private fun TapeActionsSheetOfOnePreview() {
  val tape = previewTape(1)
  Theme { TapeActionsSheet(tape, tape.summary(), TimeZone.UTC, rememberPanelAnchor(), dispatcher = {}) }
}
