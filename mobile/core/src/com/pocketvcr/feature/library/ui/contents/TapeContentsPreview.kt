package com.pocketvcr.feature.library.ui.contents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.ui.components.contents.ContentsSheetBody
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.minutes

private class ContentsSampleProvider : PreviewParameterProvider<ContentsSample> {
  override val values = ContentsSample.entries.asSequence()
}

@Composable
private fun SampleScreen(
  sample: ContentsSample,
  modifier: Modifier = Modifier,
) {
  val state = contentsState(sample)
  TapeContentsScreen(
    tape = state.tape,
    summary = state.summary,
    rows = state.rows,
    pictures = emptyMap(),
    band = state.band,
    allGone = state.allGone,
    note = state.note,
    zone = TimeZone.UTC,
    dispatcher = {},
    modifier = modifier,
  )
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TapeContentsScreenPreview(
  @PreviewParameter(ContentsSampleProvider::class) sample: ContentsSample,
) {
  Theme { SampleScreen(sample) }
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun TapeContentsScreenWidePreview() {
  Theme { SampleScreen(ContentsSample.Several) }
}

@Preview(widthDp = 844, heightDp = 390)
@Composable
private fun TapeContentsScreenLandscapePreview() {
  Theme { SampleScreen(ContentsSample.Several) }
}

@Preview(widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
private fun TapeContentsScreenLargeTextPreview() {
  Theme { SampleScreen(ContentsSample.Preparing) }
}

/** The row that is held and dragged, on its shadow in the highlight colour (`ContentsDragging`). */
@Preview(widthDp = 390)
@Composable
private fun ContentsRowLiftedPreview() {
  val state = contentsState(ContentsSample.Moved)
  Theme {
    Column(Modifier.background(Theme.colors.surface).padding(Theme.spacing.md).fillMaxWidth()) {
      state.rows.take(3).forEachIndexed { index, entry ->
        ContentsRow(
          entry = entry,
          index = index,
          videos = state.videos,
          picture = null,
          zone = TimeZone.UTC,
          dispatcher = {},
          lifted = index == 1,
        )
      }
    }
  }
}

private class SheetSampleProvider : PreviewParameterProvider<ContentsSample> {
  override val values =
    sequenceOf(ContentsSample.Several, ContentsSample.Preparing, ContentsSample.Uncopied, ContentsSample.Gone)
}

/** The list as the player shows it (`PlayerList`, `PlayerListGone`), on the night ground. */
@Preview(widthDp = 390)
@Composable
private fun ContentsSheetPreview(
  @PreviewParameter(SheetSampleProvider::class) sample: ContentsSample,
) {
  val state = contentsState(sample)
  Theme {
    Ground(Ground.Night) {
      ContentsSheetBody(
        entries = state.rows,
        pictures = emptyMap(),
        running = 14.minutes,
        playing = state.rows[2].id,
        zone = TimeZone.UTC,
        onChoose = {},
        onTrim = {},
      )
    }
  }
}
