package com.pocketvcr.feature.library.ui.contents

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_trim
import com.pocketvcr.resources.contents_count
import com.pocketvcr.resources.contents_joined
import com.pocketvcr.resources.contents_row_at
import com.pocketvcr.resources.contents_sheet_choose
import com.pocketvcr.resources.contents_sheet_line
import com.pocketvcr.resources.contents_sheet_not_ready
import com.pocketvcr.resources.contents_sheet_playing
import com.pocketvcr.resources.contents_sheet_skips
import com.pocketvcr.resources.contents_sheet_stopped
import com.pocketvcr.resources.contents_sheet_trim_description
import com.pocketvcr.resources.contents_tag_uncopied
import com.pocketvcr.resources.contents_title
import com.pocketvcr.resources.player_list_later
import com.pocketvcr.resources.player_list_unplayed
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.components.OrderMark
import com.pocketvcr.ui.components.PictureThumb
import com.pocketvcr.ui.components.clock
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Sheet
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * What is on the tape, as the player shows it: a sheet over the lower half of the screen with
 * no scrim, on the night ground. A tap on a video winds the tape to it ([onChoose], with the video's
 * [PartId], which stays right however many videos failed to be added), and "Trim" sends it to be
 * trimmed ([onTrim]). It says that the order is changed from the shelf, and it has no handles and
 * no controls that are dead.
 */
@Composable
internal fun ContentsSheet(
  visible: Boolean,
  entries: List<ContentsEntry>,
  pictures: Map<PartId, ImageBitmap>,
  running: Duration,
  playing: PartId?,
  zone: TimeZone,
  onChoose: (PartId) -> Unit,
  onTrim: (PartId) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CompositionLocalProvider(LocalColors provides Ground.Night.colors) {
    Sheet(visible = visible, onDismiss = onDismiss, modifier = modifier, scrim = false) {
      ContentsSheetBody(entries, pictures, running, playing, zone, onChoose, onTrim)
    }
  }
}

/** The inside of [ContentsSheet], which is also what its previews and the gallery draw. */
@Composable
internal fun ContentsSheetBody(
  entries: List<ContentsEntry>,
  pictures: Map<PartId, ImageBitmap>,
  running: Duration,
  playing: PartId?,
  zone: TimeZone,
  onChoose: (PartId) -> Unit,
  onTrim: (PartId) -> Unit,
  modifier: Modifier = Modifier,
) {
  val shown = sheetEntries(entries)
  val videos = shown.size
  Column(modifier.fillMaxWidth()) {
    // The count goes under the title, not beside it: beside it the two touch on a narrow phone and the title wraps.
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.lg),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
      Text(Res.string.contents_title, style = Theme.typography.title, maxLines = 1)
      Text(
        stringResource(
          Res.string.contents_joined,
          stringResource(Res.string.contents_count, videos, TapeLimits.MostVideos),
          running.tapeLength(),
        ),
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
    Text(
      Res.string.contents_sheet_line,
      modifier = Modifier.padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.xs),
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
    )
    shown.forEachIndexed { index, entry ->
      Separator(thickness = Theme.borders.thin)
      SheetRow(entry, index, pictures[entry.id], entry.id == playing, zone, onChoose, onTrim)
    }
  }
}

/** The rows the sheet lists: the videos of the tape, and not those that failed to be added and were left off it. */
internal fun sheetEntries(entries: List<ContentsEntry>): List<ContentsEntry> =
  entries.filter { it.kind != RowKind.Failed }

@Composable
private fun SheetRow(
  entry: ContentsEntry,
  index: Int,
  picture: ImageBitmap?,
  playing: Boolean,
  zone: TimeZone,
  onChoose: (PartId) -> Unit,
  onTrim: (PartId) -> Unit,
) {
  val colors = Theme.colors
  val chooses = entry.plays
  // Text takes the content colour and the Trim key its outline, so both change on the highlight, not only the colours.
  val onRow =
    if (playing) {
      colors.copy(content = colors.onHighlight, contentMuted = colors.onHighlight, outline = colors.onHighlight)
    } else {
      colors
    }
  val choose = stringResource(Res.string.contents_sheet_choose, entry.number ?: (index + 1))
  CompositionLocalProvider(LocalColors provides onRow, LocalContentColor provides onRow.content) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .then(if (playing) Modifier.background(colors.highlight) else Modifier)
          .heightIn(min = Theme.sizes.contentsRow)
          .padding(start = Theme.spacing.lg, end = Theme.spacing.sm),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier =
          Modifier
            .weight(1f)
            .heightIn(min = Theme.sizes.touchTarget)
            .then(
              if (chooses) {
                Modifier.clickable(onClickLabel = choose, role = Role.Button) { onChoose(entry.id) }
              } else {
                Modifier
              },
            ).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OrderMark(entry.markKind())
        PictureThumb(picture.takeIf { entry.kind != RowKind.Gone })
        Column(Modifier.weight(1f)) {
          entry.recordedAt?.let { Text(it.toTapeDate(zone).date(), style = Theme.typography.label) }
          Text(entry.sheetText(playing), color = Theme.colors.contentMuted, style = Theme.typography.caption)
        }
        if (entry.kind == RowKind.Gone) {
          Tag(stringResource(Res.string.tape_missing), color = Theme.colors.danger, style = Theme.typography.caption)
        }
      }
      if (entry.canTrim) {
        RowAction(
          text = stringResource(Res.string.contents_action_trim),
          onClick = { onTrim(entry.id) },
          description = stringResource(Res.string.contents_sheet_trim_description, entry.number ?: (index + 1)),
        )
      }
    }
  }
}

@Composable
private fun ContentsEntry.sheetText(playing: Boolean): String =
  when (sheetLine(playing)) {
    SheetLine.Skips -> {
      stringResource(Res.string.contents_sheet_skips)
    }
    SheetLine.Unplayed -> {
      stringResource(Res.string.player_list_unplayed)
    }
    SheetLine.Later -> {
      stringResource(Res.string.player_list_later)
    }
    SheetLine.Uncopied -> {
      stringResource(Res.string.contents_tag_uncopied)
    }
    SheetLine.Stopped -> {
      stringResource(Res.string.contents_sheet_stopped)
    }
    SheetLine.NotReady -> {
      stringResource(Res.string.contents_sheet_not_ready)
    }
    SheetLine.Playing -> {
      stringResource(Res.string.contents_sheet_playing)
    }
    SheetLine.Length -> {
      stringResource(
        Res.string.contents_joined,
        length.clock(),
        stringResource(Res.string.contents_row_at, start?.clock().orEmpty()),
      )
    }
  }
