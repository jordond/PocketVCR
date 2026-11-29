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
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.trim_tab_start_description
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.hardware
import org.jetbrains.compose.resources.stringResource

private class PreviewTrimScreen(
  val sample: TrimSample,
  val deck: DeckStyle = DeckStyle.Rental,
)

private class TrimScreenProvider : PreviewParameterProvider<PreviewTrimScreen> {
  override val values =
    TrimSample.entries.asSequence().map { PreviewTrimScreen(it) } +
      DeckStyle.entries
        .asSequence()
        .filter { it != DeckStyle.Rental }
        .map { PreviewTrimScreen(TrimSample.Both, it) }
}

@Composable
private fun SampleScreen(screen: PreviewTrimScreen) {
  CompositionLocalProvider(
    LocalHardwareSet provides screen.deck.hardware,
    LocalReducedMotion provides (screen.sample == TrimSample.Reduced),
  ) {
    Box {
      TrimScreen(trimState(screen.sample), picture = { SamplePicture(it) }, dispatcher = {})
      if (screen.sample == TrimSample.Reader) ReaderLine(Modifier.align(Alignment.BottomCenter))
    }
  }
}

// Previews what a screen reader says with the start tab in focus (`TrimReader`).
@Composable
private fun ReaderLine(modifier: Modifier = Modifier) {
  Box(modifier.fillMaxWidth().padding(Theme.spacing.md)) {
    Text(
      stringResource(Res.string.trim_tab_start_description, "1:54"),
      style = Theme.typography.label,
    )
  }
}

@WindowPreviews
@Composable
private fun TrimScreenPreview(
  @PreviewParameter(TrimScreenProvider::class) screen: PreviewTrimScreen,
) {
  PreviewTheme { SampleScreen(screen) }
}

@LargeTextPreview
@Composable
private fun TrimScreenLargeTextPreview() {
  PreviewTheme { SampleScreen(PreviewTrimScreen(TrimSample.LargeText)) }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun TrimScreenLandscapePreview(
  @PreviewParameter(TrimScreenProvider::class) screen: PreviewTrimScreen,
) {
  PreviewTheme { SampleScreen(screen) }
}
