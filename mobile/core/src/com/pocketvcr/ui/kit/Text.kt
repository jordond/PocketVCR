package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.LocalTextStyle
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun Text(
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
fun Text(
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

@Preview
@Composable
private fun TextPreview() {
  Theme {
    Column(
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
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
