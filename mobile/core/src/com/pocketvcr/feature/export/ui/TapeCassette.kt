package com.pocketvcr.feature.export.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.fadedFill
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_count
import com.pocketvcr.resources.export_count_of
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteView
import com.pocketvcr.ui.sleeve.color
import com.pocketvcr.ui.sleeve.labelStripes
import com.pocketvcr.ui.sleeve.sleeveBlocks
import org.jetbrains.compose.resources.stringResource

/**
 * Shows the tape as a cassette, no wider than [widest].
 */
@Composable
internal fun TapeCassette(
  tape: Tape,
  played: () -> Float,
  widest: Dp,
  modifier: Modifier = Modifier,
) {
  val missing = tape.sleeve.color.fadedFill
  val stripes =
    remember(tape.sleeve, tape.parts, missing) {
      sleeveBlocks(tape.sleeve, tape.parts, gone = emptySet())?.labelStripes(missing)
    }
  Cassette(
    label = tape.displayName(),
    sleeveColor = tape.sleeve.color,
    stripes = { stripes },
    view = CassetteView.Top,
    played = played,
    modifier =
      modifier
        .widthIn(max = widest)
        .fillMaxWidth()
        .padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg),
    elevation = Theme.elevation.lg,
    shadowColor = Theme.colors.primary,
  )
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

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeCassettePreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    TapeCassette(previewTape(), played = { 0.35f }, widest = Theme.sizes.dialogMaxWidth)
  }
}

@LargeTextPreview
@Composable
private fun TapeCassetteLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    TapeCassette(previewTape(), played = { 0.35f }, widest = Theme.sizes.dialogMaxWidth)
  }
}
