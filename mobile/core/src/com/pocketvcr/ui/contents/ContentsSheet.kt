package com.pocketvcr.ui.contents

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.overlay.Sheet
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalColors
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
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
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.sleeve.OrderMark
import com.pocketvcr.ui.sleeve.PictureThumb
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Shows the tape's contents in the player, with no scrim. [onChoose] takes a [PartId], not an index, so it stays right
 * however many videos failed to be added. It has no handles and no dead controls: the order is changed from the shelf.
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
  // Text takes the content colour and the Trim key its outline, so both must change on the highlight.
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

private class PreviewContentsSheet(
  val entries: List<ContentsEntry>,
  val playing: Int? = null,
)

private fun previewContentsEntry(
  index: Int,
  kind: RowKind = RowKind.Plays,
): ContentsEntry =
  ContentsEntry(
    id = PartId("part-$index"),
    kind = kind,
    recordedAt = Instant.fromEpochSeconds(1_720_000_000L + index * 86_400L),
    number = (index + 1).takeIf { kind == RowKind.Plays },
    length = (index + 1).minutes,
    sourceLength = (index + 2).minutes,
    trimmed = index % 3 == 0,
    unfit = false,
    start = index.minutes.takeIf { kind == RowKind.Plays },
    progress = null,
    outside = false,
  )

private class ContentsSheetProvider : PreviewParameterProvider<PreviewContentsSheet> {
  override val values =
    sequenceOf(
      PreviewContentsSheet(listOf(previewContentsEntry(0)), playing = 0),
      PreviewContentsSheet(
        listOf(
          previewContentsEntry(0),
          previewContentsEntry(1),
          previewContentsEntry(2, RowKind.Gone),
          previewContentsEntry(3, RowKind.Skipped),
          previewContentsEntry(4, RowKind.Later),
          previewContentsEntry(5, RowKind.Uncopied),
          previewContentsEntry(6, RowKind.Stopped),
          previewContentsEntry(7, RowKind.Preparing),
        ),
        playing = 1,
      ),
      PreviewContentsSheet(List(TapeLimits.MostVideos) { previewContentsEntry(it) }, playing = 5),
    )
}

@Composable
private fun ContentsSheetBodySample(sheet: PreviewContentsSheet) {
  ContentsSheetBody(
    entries = sheet.entries,
    pictures = emptyMap(),
    running = sheet.entries.fold(Duration.ZERO) { sum, entry -> sum + entry.length },
    playing = sheet.playing?.let { sheet.entries[it].id },
    zone = TimeZone.UTC,
    onChoose = {},
    onTrim = {},
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsSheetBodyPreview(
  @PreviewParameter(ContentsSheetProvider::class) sheet: PreviewContentsSheet,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) { ContentsSheetBodySample(sheet) }
}

@LargeTextPreview
@Composable
private fun ContentsSheetBodyLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    ContentsSheetBodySample(ContentsSheetProvider().values.elementAt(1))
  }
}
