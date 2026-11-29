package com.pocketvcr.designsystem.kit.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
private fun TextStyle.echoed(echo: Color = Theme.colors.titleEcho): TextStyle {
  val offset = with(LocalDensity.current) { Theme.borders.regular.toPx() }
  return copy(shadow = Shadow(echo, Offset(offset, offset), blurRadius = 0f))
}

@Composable
internal fun ScreenTitle(
  text: String,
  modifier: Modifier = Modifier,
  style: TextStyle = Theme.typography.screenTitle,
  color: Color = Color.Unspecified,
  echo: Color = Theme.colors.titleEcho,
  textAlign: TextAlign = TextAlign.Unspecified,
  overflow: TextOverflow = TextOverflow.Clip,
  maxLines: Int = Int.MAX_VALUE,
) {
  Text(
    text = text,
    modifier = modifier,
    color = color,
    style = style.echoed(echo),
    textAlign = textAlign,
    overflow = overflow,
    maxLines = maxLines,
  )
}

@Composable
internal fun ScreenTitle(
  text: StringResource,
  modifier: Modifier = Modifier,
  style: TextStyle = Theme.typography.screenTitle,
  color: Color = Color.Unspecified,
  echo: Color = Theme.colors.titleEcho,
  textAlign: TextAlign = TextAlign.Unspecified,
  overflow: TextOverflow = TextOverflow.Clip,
  maxLines: Int = Int.MAX_VALUE,
) = ScreenTitle(
  text = stringResource(text),
  modifier = modifier,
  style = style,
  color = color,
  echo = echo,
  textAlign = textAlign,
  overflow = overflow,
  maxLines = maxLines,
)

private class PreviewScreenTitle(
  val ground: Ground,
  val text: String = ground.name,
)

private class ScreenTitleProvider : PreviewParameterProvider<PreviewScreenTitle> {
  override val values =
    sequenceOf(Ground.Paper, Ground.Aisle, Ground.Counter, Ground.Till, Ground.Night, Ground.Takeover)
      .map { PreviewScreenTitle(it) } +
      PreviewScreenTitle(Ground.Aisle, text = "Grandma's eightieth birthday party")
}

@Preview
@Composable
private fun ScreenTitlePreview(
  @PreviewParameter(ScreenTitleProvider::class) title: PreviewScreenTitle,
) {
  PreviewTheme(title.ground, fillWindow = false) {
    ScreenTitle(title.text)
  }
}

@LargeTextPreview
@Composable
private fun ScreenTitleLargeTextPreview(
  @PreviewParameter(ScreenTitleProvider::class) title: PreviewScreenTitle,
) = ScreenTitlePreview(title)
