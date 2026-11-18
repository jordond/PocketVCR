package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * [this] style with a hard copy of the text behind it in [echo], offset `borders.regular` down and
 * to the end, with no blur: the printed headline of the intro, and of every screen's title.
 */
@Composable
fun TextStyle.echoed(echo: Color = Theme.colors.titleEcho): TextStyle {
  val offset = with(LocalDensity.current) { Theme.borders.regular.toPx() }
  return copy(shadow = Shadow(echo, Offset(offset, offset), blurRadius = 0f))
}

/**
 * The title of a screen in display type with an offset copy behind it (see [echoed]). The copy is
 * in the ground's `titleEcho` unless another [echo] is given.
 */
@Composable
fun ScreenTitle(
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
fun ScreenTitle(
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

@Preview
@Composable
private fun ScreenTitlePreview() {
  Column {
    listOf(Ground.Aisle, Ground.Counter, Ground.Till, Ground.Night, Ground.Takeover).forEach { ground ->
      Theme(ground) {
        Column(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
          ScreenTitle(ground.name)
        }
      }
    }
  }
}
