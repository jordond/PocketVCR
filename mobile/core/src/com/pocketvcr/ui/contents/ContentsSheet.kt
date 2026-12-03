package com.pocketvcr.ui.contents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Sheet
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalColors
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_trim
import com.pocketvcr.resources.contents_count
import com.pocketvcr.resources.contents_joined
import com.pocketvcr.resources.contents_order_of
import com.pocketvcr.resources.contents_sheet_line
import com.pocketvcr.resources.contents_sheet_playing
import com.pocketvcr.resources.contents_title
import com.pocketvcr.ui.contents.strip.PlayingStrip
import com.pocketvcr.ui.contents.strip.TapeOverview
import com.pocketvcr.ui.contents.strip.bleed
import com.pocketvcr.ui.contents.strip.rememberTapeStripState
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Shows the tape's contents in the player, with no scrim: the tape as a strip to look along, with the place being
 * played marked on it. [at] gives that place. [onChoose] takes a [PartId], not an index, so it stays right however
 * many videos failed to be added. The order is changed from the shelf.
 */
@Composable
internal fun ContentsSheet(
  visible: Boolean,
  entries: List<ContentsEntry>,
  pictures: Map<PartId, ImageBitmap>,
  running: Duration,
  playing: PartId?,
  at: () -> Duration,
  zone: TimeZone,
  onChoose: (PartId) -> Unit,
  onTrim: (PartId) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CompositionLocalProvider(LocalColors provides Ground.Night.colors) {
    Sheet(visible = visible, onDismiss = onDismiss, modifier = modifier, scrim = false) {
      ContentsSheetBody(entries, pictures, running, playing, at, zone, onChoose, onTrim)
    }
  }
}

@Composable
internal fun ContentsSheetBody(
  entries: List<ContentsEntry>,
  pictures: Map<PartId, ImageBitmap>,
  running: Duration,
  playing: PartId?,
  at: () -> Duration,
  zone: TimeZone,
  onChoose: (PartId) -> Unit,
  onTrim: (PartId) -> Unit,
  modifier: Modifier = Modifier,
) {
  val shown = sheetEntries(entries)
  val videos = shown.size
  val strip = rememberTapeStripState()
  val scope = rememberCoroutineScope()
  val reduced = LocalReducedMotion.current
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    // The count goes under the title, not beside it: beside it the two touch on a narrow phone and the title wraps.
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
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
    // The tape runs off both edges of the sheet.
    PlayingStrip(shown, pictures, playing, at, strip, onChoose, Modifier.bleed(Theme.spacing.screenSide))
    TapeOverview(shown, at(), strip.inView, { time, animate ->
      scope.launch { strip.seek(time, animate = animate && !reduced) }
    })
    val index = shown.indexOfFirst { it.id == playing }
    shown.getOrNull(index)?.let { now -> PlayingRow(now, index, videos, zone, onTrim) }
    Text(Res.string.contents_sheet_line, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

internal fun sheetEntries(entries: List<ContentsEntry>): List<ContentsEntry> =
  entries.filter { it.kind != RowKind.Failed }

/**
 * Names the video being played, with the one thing to do to it here.
 */
@Composable
private fun PlayingRow(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  zone: TimeZone,
  onTrim: (PartId) -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        stringResource(Res.string.contents_order_of, entry.number ?: (index + 1), videos),
        style = Theme.typography.label,
        maxLines = 1,
      )
      val playing = stringResource(Res.string.contents_sheet_playing)
      val length = stringResource(Res.string.contents_joined, entry.length.tapeLength(), playing)
      Text(
        entry.recordedAt?.let { stringResource(Res.string.contents_joined, it.toTapeDate(zone).date(), length) }
          ?: length,
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
    if (entry.canTrim) {
      Button(
        text = Res.string.contents_action_trim,
        onClick = { onTrim(entry.id) },
        variant = ButtonVariant.Highlight,
        size = ButtonSize.Small,
        leadingIcon = Icons.Trim,
      )
    }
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
    at = { Duration.ZERO },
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
