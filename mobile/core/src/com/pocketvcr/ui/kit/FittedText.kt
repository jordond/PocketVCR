package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import com.pocketvcr.ui.theme.LocalTextStyle
import com.pocketvcr.ui.theme.Theme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

private const val SmallestScale = 0.6f
private const val ScaleStep = 0.94f

/**
 * Text that shrinks from [style]'s size until each word sits whole on a line and all of it fits
 * in [maxLines] and the space it is given, so a word is never broken in the middle. A hyphenated
 * word may break after its hyphen. With [round] it fits inside the circle that the space holds, as
 * on a sticker, where a full-width line at the top or bottom would run past the edge.
 */
@Composable
fun FittedText(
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

/** Whether every line is no wider than the circle is at the line's edge farthest from the middle. */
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

/** The pieces a line may not break inside: words, with a hyphenated word split after each hyphen. */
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

@Preview
@Composable
private fun FittedTextPreview() {
  Theme {
    Row(
      Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      listOf("Mid-night", "Do not tape over", "Staff pick").forEach { words ->
        FittedText(
          text = words,
          modifier = Modifier.size(Theme.sizes.stickerSmall).background(Theme.colors.highlight, Theme.shapes.circle),
          style = Theme.typography.stickerSmall,
          maxLines = 3,
          round = true,
        )
      }
    }
  }
}
