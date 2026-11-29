package com.pocketvcr.designsystem.kit.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.Theme

/**
 * Reaches under the bottom system bar and keeps [content] clear of it. The content brings its own padding.
 */
@Composable
internal fun FootStrip(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Column(modifier.fillMaxWidth().background(Theme.colors.footStrip)) {
    Separator(thickness = Theme.borders.regular)
    CompositionLocalProvider(LocalContentColor provides Theme.colors.onFootStrip) {
      Box(Modifier.fillMaxWidth().safePadding(WindowInsetsSides.Bottom), content = content)
    }
  }
}

private class PreviewFootStrip(
  val action: String = "Add a video",
  val ground: Ground = Ground.Aisle,
)

private class FootStripProvider : PreviewParameterProvider<PreviewFootStrip> {
  override val values =
    sequenceOf(
      PreviewFootStrip(),
      PreviewFootStrip(action = "Put these videos on a new tape"),
      PreviewFootStrip(ground = Ground.Paper),
      PreviewFootStrip(ground = Ground.Till),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun FootStripPreview(
  @PreviewParameter(FootStripProvider::class) strip: PreviewFootStrip,
) {
  PreviewTheme(strip.ground) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
      FootStrip {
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
private fun FootStripLargeTextPreview(
  @PreviewParameter(FootStripProvider::class) strip: PreviewFootStrip,
) = FootStripPreview(strip)
