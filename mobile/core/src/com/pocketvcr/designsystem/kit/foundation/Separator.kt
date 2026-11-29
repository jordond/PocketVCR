package com.pocketvcr.designsystem.kit.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun Separator(
  modifier: Modifier = Modifier,
  color: Color = Theme.colors.outline,
  thickness: Dp = Theme.borders.thin,
) {
  Box(modifier.fillMaxWidth().height(thickness).background(color))
}

private class PreviewSeparator(
  val bold: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class SeparatorProvider : PreviewParameterProvider<PreviewSeparator> {
  override val values =
    sequenceOf(
      PreviewSeparator(),
      PreviewSeparator(bold = true),
      PreviewSeparator(ground = Ground.Night),
      PreviewSeparator(bold = true, ground = Ground.Till),
    )
}

@Preview
@Composable
private fun SeparatorPreview(
  @PreviewParameter(SeparatorProvider::class) separator: PreviewSeparator,
) {
  PreviewTheme(separator.ground, fillWindow = false) {
    Separator(thickness = if (separator.bold) Theme.borders.regular else Theme.borders.thin)
  }
}
