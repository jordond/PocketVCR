package com.pocketvcr.designsystem.kit.text

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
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
internal fun Tag(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Theme.colors.highlight,
  contentColor: Color = Theme.colors.contentFor(color),
  tiltDegrees: Float = 0f,
  style: TextStyle = Theme.typography.tag,
  outline: Color = Theme.colors.outline,
  leading: (@Composable () -> Unit)? = null,
) {
  val shape = Theme.shapes.xs
  Row(
    modifier =
      modifier
        .rotate(tiltDegrees)
        .background(color, shape)
        .border(Theme.borders.thin, outline, shape)
        .padding(horizontal = Theme.spacing.xs, vertical = Theme.spacing.xxs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    leading?.invoke()
    Text(text, color = contentColor, style = style, maxLines = 1)
  }
}

@Composable
internal fun Tag(
  text: StringResource,
  modifier: Modifier = Modifier,
  color: Color = Theme.colors.highlight,
  contentColor: Color = Theme.colors.contentFor(color),
  tiltDegrees: Float = 0f,
  style: TextStyle = Theme.typography.tag,
  outline: Color = Theme.colors.outline,
) = Tag(
  text = stringResource(text),
  modifier = modifier,
  color = color,
  contentColor = contentColor,
  tiltDegrees = tiltDegrees,
  style = style,
  outline = outline,
)

private class PreviewTag(
  val text: String,
  val tiltDegrees: Float = 0f,
  val secondary: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class TagProvider : PreviewParameterProvider<PreviewTag> {
  override val values =
    sequenceOf(
      PreviewTag("Preview"),
      PreviewTag("SP", secondary = true),
      PreviewTag("Home video", tiltDegrees = -4f),
      PreviewTag("Members get every pack"),
      PreviewTag("Preview", ground = Ground.Night),
      PreviewTag("Preview", ground = Ground.Till),
    )
}

@Preview
@Composable
private fun TagPreview(
  @PreviewParameter(TagProvider::class) tag: PreviewTag,
) {
  PreviewTheme(tag.ground, fillWindow = false) {
    Tag(
      text = tag.text,
      color = if (tag.secondary) Theme.colors.secondary else Theme.colors.highlight,
      tiltDegrees = tag.tiltDegrees,
    )
  }
}

@LargeTextPreview
@Composable
private fun TagLargeTextPreview(
  @PreviewParameter(TagProvider::class) tag: PreviewTag,
) = TagPreview(tag)
