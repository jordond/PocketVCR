package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.offsetShadow

/**
 * Fills the size it is given, which is the sleeve's and not the cell's ([SleeveLayout.sleeve]). [onWindowBounds] gets
 * the picture window in pixels from the sleeve's top left, whatever the sleeve is scaled by.
 */
@Composable
internal fun PrintedSleeve(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  modifier: Modifier = Modifier,
  style: SleeveStyle = SleeveStyle.Plain,
  stickers: List<LabelSticker> = emptyList(),
  blocks: List<SleeveBlock>? = null,
  secondLineDanger: Boolean = false,
  durationDanger: Boolean = false,
  onWindowBounds: ((Rect) -> Unit)? = null,
  thumbnail: (@Composable () -> Unit)? = null,
) {
  SleeveFace(
    name = name,
    secondLine = secondLine,
    duration = duration,
    sleeveColor = sleeveColor,
    available = true,
    focused = false,
    sticker = null,
    more = SleeveMore.Glyph,
    style = style,
    stickers = stickers,
    blocks = blocks,
    secondLineDanger = secondLineDanger,
    durationDanger = durationDanger,
    thumbnail = thumbnail,
    onWindowBounds = onWindowBounds,
    modifier = modifier.offsetShadow(Theme.elevation.md, rememberSleeveShape(), Theme.colors.shadow),
  )
}

private class PrintedSleeveProvider : PreviewParameterProvider<SleeveStyle> {
  override val values = SleeveStyle.entries.asSequence()
}

@Composable
private fun PrintedSleeveSample(style: SleeveStyle) {
  val width = Theme.sizes.sleeveSample
  PrintedSleeve(
    name = "Lake weekend",
    secondLine = "Jul 6, 2024",
    duration = "31 sec",
    sleeveColor = SleeveColor.Magenta,
    modifier = Modifier.padding(Theme.spacing.lg).size(width, width * SleeveHeightForWidth),
    style = style,
    stickers = LabelSticker.of(style).take(2),
  )
}

@Preview
@Composable
private fun PrintedSleevePreview(
  @PreviewParameter(PrintedSleeveProvider::class) style: SleeveStyle,
) {
  PreviewTheme(ground = Ground.Takeover, fillWindow = false) { PrintedSleeveSample(style) }
}

@LargeTextPreview
@Composable
private fun PrintedSleeveLargeTextPreview() {
  PreviewTheme(ground = Ground.Takeover, fillWindow = false) {
    PrintedSleeveSample(SleeveStyle.Plain)
  }
}
