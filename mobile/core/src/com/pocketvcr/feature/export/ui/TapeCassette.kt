package com.pocketvcr.feature.export.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_count
import com.pocketvcr.resources.export_count_of
import com.pocketvcr.resources.export_done
import com.pocketvcr.resources.export_recording_tag
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteView
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes

private const val RecordingTagTiltDegrees = 4f

internal enum class CassetteMark { Renamable, Recording, Done, None }

internal fun ExportStep.mark(): CassetteMark =
  when (this) {
    is ExportStep.Options -> CassetteMark.Renamable
    is ExportStep.Progress -> CassetteMark.Recording
    is ExportStep.Done -> CassetteMark.Done
    is ExportStep.Failed -> CassetteMark.None
  }

@Composable
internal fun TapeCassette(
  tape: Tape,
  mark: CassetteMark,
  played: () -> Float,
  dispatcher: Dispatcher<ExportAction>,
  widest: Dp,
  modifier: Modifier = Modifier,
) {
  val rename = dispatcher.rememberRelay(ExportAction.Rename)
  Box(
    modifier
      .widthIn(max = widest)
      .fillMaxWidth()
      .padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg),
  ) {
    Cassette(
      label = tape.displayName(),
      sleeveColor = tape.sleeve.color,
      view = CassetteView.Top,
      played = played,
      modifier = Modifier.fillMaxWidth(),
      elevation = Theme.elevation.lg,
      shadowColor = Theme.colors.primary,
      onLabelClick = rename.takeIf { mark == CassetteMark.Renamable },
    )
    when (mark) {
      CassetteMark.Recording -> {
        Tag(
          text = Res.string.export_recording_tag,
          modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.xs, y = -Theme.spacing.sm),
          tiltDegrees = RecordingTagTiltDegrees,
        )
      }
      CassetteMark.Done -> {
        Sticker(
          text = stringResource(Res.string.export_done),
          modifier = Modifier.align(Alignment.TopEnd),
        )
      }
      CassetteMark.Renamable, CassetteMark.None -> {}
    }
  }
}

@Composable
internal fun ContentsTags(
  contents: ExportContents,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    CountTag(contents)
    Tag(text = contents.length.tapeLength(), color = Color.Transparent, style = Theme.typography.caption)
  }
}

@Composable
internal fun CountTag(
  contents: ExportContents,
  modifier: Modifier = Modifier,
) {
  Tag(
    text =
      if (contents.gone > 0) {
        stringResource(Res.string.export_count_of, contents.videos, contents.of)
      } else {
        stringResource(Res.string.export_count, contents.videos)
      },
    modifier = modifier,
    color = Color.Transparent,
    style = Theme.typography.caption,
  )
}

private class CassetteMarkProvider : PreviewParameterProvider<CassetteMark> {
  override val values = CassetteMark.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeCassettePreview(
  @PreviewParameter(CassetteMarkProvider::class) mark: CassetteMark,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    TapeCassette(previewTape(), mark, played = { 0.35f }, dispatcher = {}, widest = Theme.sizes.dialogMaxWidth)
  }
}

@LargeTextPreview
@Composable
private fun TapeCassetteLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    Column {
      TapeCassette(
        previewTape(),
        CassetteMark.Renamable,
        played = { 0.35f },
        dispatcher = {},
        widest = Theme.sizes.dialogMaxWidth,
      )
      ContentsTags(ExportContents(videos = 4, of = 5, length = 10.minutes))
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsTagsPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ContentsTags(ExportContents(videos = 4, of = 5, length = 10.minutes))
  }
}
