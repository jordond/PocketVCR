package com.pocketvcr.designsystem.kit.text

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalTextStyle
import com.pocketvcr.designsystem.theme.Theme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

private const val SmallestScale = 0.6f
private const val ScaleStep = 0.94f

/**
 * Shrinks from [style]'s size until each word sits whole on a line and all of it fits in [maxLines]
 * and the space given. A hyphenated word may break after its hyphen. With [round] it fits inside the
 * circle the space holds, as on a sticker.
 */
@Composable
internal fun FittedText(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  style: TextStyle = LocalTextStyle.current,
  textAlign: TextAlign = TextAlign.Center,
  maxLines: Int = Int.MAX_VALUE,
  round: Boolean = false,
) {
  val measurer = rememberTextMeasurer()
  BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val space = constraints
    val fitted =
      remember(text, style, textAlign, maxLines, round, space, measurer) {
        measurer.fit(text, style.merge(textAlign = textAlign), maxLines, round, space)
      }
    Text(text = text, color = color, style = fitted, textAlign = textAlign, maxLines = maxLines)
  }
}

private fun TextMeasurer.fit(
  text: String,
  style: TextStyle,
  maxLines: Int,
  round: Boolean,
  space: Constraints,
): TextStyle {
  if (!style.fontSize.isSpecified || !space.hasBoundedWidth) return style
  val words = text.unbreakablePieces()
  var scale = 1f
  while (scale > SmallestScale) {
    val candidate = style.scaled(scale)
    if (fits(text, words, candidate, maxLines, round, space)) return candidate
    scale *= ScaleStep
  }
  return style.scaled(SmallestScale)
}

private fun TextMeasurer.fits(
  text: String,
  words: List<String>,
  style: TextStyle,
  maxLines: Int,
  round: Boolean,
  space: Constraints,
): Boolean {
  val wordsFit =
    words.all { word ->
      measure(word, style, softWrap = false, maxLines = 1).size.width <= space.maxWidth
    }
  if (!wordsFit) return false
  val layout = measure(text, style, maxLines = maxLines, constraints = Constraints(maxWidth = space.maxWidth))
  if (layout.hasVisualOverflow) return false
  if (space.hasBoundedHeight && layout.size.height > space.maxHeight) return false
  return !round || layout.fitsInCircle(space)
}

// Measures each line against the circle's width at the line's edge farthest from the middle.
private fun TextLayoutResult.fitsInCircle(space: Constraints): Boolean {
  val height = if (space.hasBoundedHeight) space.maxHeight else size.height
  val radius = minOf(space.maxWidth, height) / 2f
  val top = (height - size.height) / 2f
  val middle = height / 2f
  return (0 until lineCount).all { line ->
    val reach = max(abs(top + getLineTop(line) - middle), abs(top + getLineBottom(line) - middle))
    if (reach >= radius) return@all false
    val chord = 2f * sqrt(radius * radius - reach * reach)
    getLineRight(line) - getLineLeft(line) <= chord
  }
}

/**
 * Splits a hyphenated word after each hyphen.
 */
internal fun String.unbreakablePieces(): List<String> =
  split(' ', '\n').filter { it.isNotEmpty() }.flatMap { word ->
    val parts = word.split('-')
    parts.mapIndexed { index, part -> if (index < parts.lastIndex) "$part-" else part }.filter { it.isNotEmpty() }
  }

private fun TextStyle.scaled(scale: Float): TextStyle =
  copy(
    fontSize = fontSize * scale,
    lineHeight = lineHeight.scaledIfSpecified(scale),
    letterSpacing = letterSpacing.scaledIfSpecified(scale),
  )

private fun TextUnit.scaledIfSpecified(scale: Float): TextUnit = if (isSpecified) this * scale else this

private class PreviewFittedText(
  val text: String,
  val round: Boolean = true,
  val ground: Ground = Ground.Paper,
)

private class FittedTextProvider : PreviewParameterProvider<PreviewFittedText> {
  override val values =
    sequenceOf(
      PreviewFittedText("Staff pick"),
      PreviewFittedText("Mid-night"),
      PreviewFittedText("Do not tape over"),
      PreviewFittedText("Do not tape over", round = false),
      PreviewFittedText("Grandma's eightieth birthday"),
      PreviewFittedText("Staff pick", ground = Ground.Night),
    )
}

@Preview
@Composable
private fun FittedTextPreview(
  @PreviewParameter(FittedTextProvider::class) fitted: PreviewFittedText,
) {
  PreviewTheme(fitted.ground, fillWindow = false) {
    FittedText(
      text = fitted.text,
      modifier =
        Modifier
          .size(Theme.sizes.stickerSmall)
          .background(Theme.colors.highlight, if (fitted.round) Theme.shapes.circle else Theme.shapes.xs),
      color = Theme.colors.onHighlight,
      style = Theme.typography.stickerSmall,
      maxLines = 3,
      round = fitted.round,
    )
  }
}

@LargeTextPreview
@Composable
private fun FittedTextLargeTextPreview(
  @PreviewParameter(FittedTextProvider::class) fitted: PreviewFittedText,
) = FittedTextPreview(fitted)
