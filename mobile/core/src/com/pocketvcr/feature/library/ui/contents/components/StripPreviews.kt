package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.strip.StripBlock
import com.pocketvcr.ui.contents.strip.StripSlot
import com.pocketvcr.ui.contents.strip.TapeOverview
import com.pocketvcr.ui.contents.strip.stripTextScale
import kotlin.time.Duration.Companion.seconds

// One block of each kind: plays, being made ready, gone, a copy that failed, stopped, left off.
private class StripBlockProvider : PreviewParameterProvider<ContentsSample> {
  override val values =
    sequenceOf(
      ContentsSample.Several,
      ContentsSample.Preparing,
      ContentsSample.Gone,
      ContentsSample.Uncopied,
      ContentsSample.Stopped,
      ContentsSample.Failed,
    )
}

@Composable
private fun PreviewBlocks(sample: ContentsSample) {
  Row(
    modifier = Modifier.padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
  ) {
    contentsState(sample).rows.takeLast(4).forEach { entry ->
      val width =
        when (entry.kind) {
          RowKind.Plays -> Theme.sizes.stripBlockPreparing
          RowKind.Preparing -> Theme.sizes.stripBlockPreparing
          else -> Theme.sizes.stripBlockNarrow
        }
      StripBlock(entry, picture = null, width = width * stripTextScale())
    }
    StripSlot(number = 2, width = Theme.sizes.stripBlockMin)
  }
}

@Preview
@Composable
private fun StripBlockPreview(
  @PreviewParameter(StripBlockProvider::class) sample: ContentsSample,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewBlocks(sample) }
}

@LargeTextPreview
@Composable
private fun StripBlockLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewBlocks(ContentsSample.Preparing) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeOverviewPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    TapeOverview(
      rows = contentsState(ContentsSample.Several).rows,
      playhead = 10.seconds,
      inView = null,
      onSeek = { _, _ -> },
      modifier = Modifier.padding(Theme.spacing.lg),
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeOverviewWindowPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    TapeOverview(
      rows = contentsState(ContentsSample.Full).rows,
      playhead = 40.seconds,
      inView = 30.seconds..55.seconds,
      onSeek = { _, _ -> },
      modifier = Modifier.padding(Theme.spacing.lg),
    )
  }
}
