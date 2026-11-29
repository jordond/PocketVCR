package com.pocketvcr.designsystem.kit.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun LippedFootStrip(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Column(modifier.fillMaxWidth()) {
    Separator(thickness = Theme.borders.regular)
    Box(Modifier.fillMaxWidth().height(Theme.sizes.footStripLip).background(Theme.colors.surface))
    // The strip's own rule is the lip's lower one.
    FootStrip(content = content)
  }
}

private class PreviewLippedFootStrip(
  val action: String = "Buy this pack · USD 1.99",
  val ground: Ground = Ground.Till,
)

private class LippedFootStripProvider : PreviewParameterProvider<PreviewLippedFootStrip> {
  override val values =
    sequenceOf(
      PreviewLippedFootStrip(),
      PreviewLippedFootStrip(action = "Become a member for the year · USD 19.99"),
      PreviewLippedFootStrip(ground = Ground.Paper),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun LippedFootStripPreview(
  @PreviewParameter(LippedFootStripProvider::class) strip: PreviewLippedFootStrip,
) {
  PreviewTheme(strip.ground) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
      LippedFootStrip {
        Button(
          onClick = {},
          modifier = Modifier.padding(Theme.spacing.md).fillMaxWidth(),
          size = ButtonSize.Large,
        ) {
          Text(strip.action)
        }
      }
    }
  }
}

@LargeTextPreview
@Composable
private fun LippedFootStripLargeTextPreview(
  @PreviewParameter(LippedFootStripProvider::class) strip: PreviewLippedFootStrip,
) = LippedFootStripPreview(strip)
