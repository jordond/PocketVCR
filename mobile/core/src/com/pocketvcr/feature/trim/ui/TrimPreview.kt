package com.pocketvcr.feature.trim.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.trim_tab_start_description
import com.pocketvcr.ui.components.LocalHardwareSet
import com.pocketvcr.ui.components.hardware
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

private class TrimSampleProvider : PreviewParameterProvider<TrimSample> {
  override val values = TrimSample.entries.asSequence()
}

@Composable
private fun SampleScreen(
  sample: TrimSample,
  deck: DeckStyle = DeckStyle.Rental,
  modifier: Modifier = Modifier,
) {
  CompositionLocalProvider(
    LocalHardwareSet provides deck.hardware,
    LocalReducedMotion provides (sample == TrimSample.Reduced),
  ) {
    Theme {
      Box(modifier) {
        TrimScreen(trimState(sample), picture = { SamplePicture(it) }, dispatcher = {})
        if (sample == TrimSample.Reader) ReaderLine(Modifier.align(Alignment.BottomCenter))
      }
    }
  }
}

/** What a screen reader says with the start tab in focus (`TrimReader`). */
@Composable
private fun ReaderLine(modifier: Modifier = Modifier) {
  Box(modifier.fillMaxWidth().padding(Theme.spacing.md)) {
    Text(
      stringResource(Res.string.trim_tab_start_description, "1:54"),
      style = Theme.typography.label,
    )
  }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrimScreenPreview(
  @PreviewParameter(TrimSampleProvider::class) sample: TrimSample,
) {
  SampleScreen(sample)
}

@Preview(widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
private fun TrimScreenLargeTextPreview() {
  SampleScreen(TrimSample.LargeText)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun TrimScreenTabletPreview() {
  SampleScreen(TrimSample.Both)
}

@Preview(widthDp = 844, heightDp = 390)
@Composable
private fun TrimScreenLandscapePreview() {
  SampleScreen(TrimSample.Both)
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrimScreenRecRoomPreview() {
  SampleScreen(TrimSample.Both, DeckStyle.RecRoom)
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrimScreenComboPreview() {
  SampleScreen(TrimSample.Both, DeckStyle.Combo)
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrimScreenCamcorderPreview() {
  SampleScreen(TrimSample.Both, DeckStyle.Camcorder)
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TrimScreenEditBayPreview() {
  SampleScreen(TrimSample.Both, DeckStyle.EditBay)
}
