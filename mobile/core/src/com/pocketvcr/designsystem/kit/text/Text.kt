package com.pocketvcr.designsystem.kit.text

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.LocalTextStyle
import com.pocketvcr.designsystem.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun Text(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  style: TextStyle = LocalTextStyle.current,
  textAlign: TextAlign = TextAlign.Unspecified,
  overflow: TextOverflow = TextOverflow.Clip,
  softWrap: Boolean = true,
  maxLines: Int = Int.MAX_VALUE,
  minLines: Int = 1,
) {
  val resolvedColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
  BasicText(
    text = text,
    modifier = modifier,
    style = style.merge(color = resolvedColor, textAlign = textAlign),
    overflow = overflow,
    softWrap = softWrap,
    maxLines = maxLines,
    minLines = minLines,
  )
}

@Composable
internal fun Text(
  text: StringResource,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  style: TextStyle = LocalTextStyle.current,
  textAlign: TextAlign = TextAlign.Unspecified,
  overflow: TextOverflow = TextOverflow.Clip,
  softWrap: Boolean = true,
  maxLines: Int = Int.MAX_VALUE,
  minLines: Int = 1,
) = Text(
  text = stringResource(text),
  modifier = modifier,
  color = color,
  style = style,
  textAlign = textAlign,
  overflow = overflow,
  softWrap = softWrap,
  maxLines = maxLines,
  minLines = minLines,
)

private class TextGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Paper, Ground.Night, Ground.Till)
}

@Preview
@Composable
private fun TextPreview(
  @PreviewParameter(TextGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      Text("Be kind, rewind", style = Theme.typography.display)
      Text("Screen title", style = Theme.typography.screenTitle)
      Text("Title", style = Theme.typography.title)
      Text("Body large", style = Theme.typography.bodyLarge)
      Text("Body")
      Text("Label", style = Theme.typography.label)
      Text("Caption", color = Theme.colors.contentMuted, style = Theme.typography.caption)
      Text("Written by hand", style = Theme.typography.hand)
      Text("0:12:34", style = Theme.typography.readout)
      Text(
        text = "A long line that does not fit in the width it is given",
        modifier = Modifier.width(Theme.sizes.illustrationMin),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
      )
    }
  }
}

@LargeTextPreview
@Composable
private fun TextLargeTextPreview(
  @PreviewParameter(TextGroundProvider::class) ground: Ground,
) = TextPreview(ground)
