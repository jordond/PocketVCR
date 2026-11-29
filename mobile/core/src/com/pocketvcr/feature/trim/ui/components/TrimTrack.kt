package com.pocketvcr.feature.trim.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.feature.trim.ui.CloseUpFrame
import com.pocketvcr.feature.trim.ui.TrimDraft
import com.pocketvcr.feature.trim.ui.TrimMeasures
import kotlin.time.Duration

private const val DimAlpha = 0.72f

/**
 * [scale] and [zoom] are read while drawing, so the stretch between the whole video and the close-up recomposes
 * nothing.
 */
@Composable
internal fun TrimTrack(
  draft: TrimDraft,
  scale: () -> TrimScale,
  zoom: () -> Float,
  windowStart: Duration,
  frames: List<CloseUpFrame>,
  modifier: Modifier = Modifier,
) {
  val lit = Theme.colors.content
  val unlit = Ground.Paper.colors.contentMuted
  val rule = Theme.colors.highlight
  val ruleHeight = Theme.borders.regular
  val stripeLit = Theme.sizes.trimStripeLit
  val stripeDark = Theme.sizes.trimStripeDark
  Box(
    modifier
      .border(Theme.borders.thin, Theme.colors.outline)
      .clipToBounds()
      .drawBehind { drawStripes(unlit, 0f, 1f, stripeLit, stripeDark) },
  ) {
    Box(
      Modifier
        .fillMaxSize()
        .graphicsLayer { alpha = 1f - zoom() }
        .drawBehind {
          val start = scale().along(draft.from)
          val end = scale().along(draft.to)
          drawStripes(lit, start, end, stripeLit, stripeDark)
          val left = size.width * start
          val width = size.width * (end - start)
          drawRect(rule, Offset(left, 0f), Size(width, ruleHeight.toPx()))
          drawRect(rule, Offset(left, size.height - ruleHeight.toPx()), Size(width, ruleHeight.toPx()))
        },
    )
    CloseUp(draft, scale, windowStart, frames, Modifier.fillMaxSize().graphicsLayer { alpha = zoom() })
  }
}

@Composable
private fun CloseUp(
  draft: TrimDraft,
  scale: () -> TrimScale,
  windowStart: Duration,
  frames: List<CloseUpFrame>,
  modifier: Modifier = Modifier,
) {
  val dim =
    Ground.Night.colors.ground
      .copy(alpha = DimAlpha)
  val box = Theme.colors.highlight
  val boxWidth = Theme.borders.regular
  val empty = Ground.Screen.colors.ground
  val cell = TrimMeasures.CloseUp / TrimMeasures.CloseUpFrames
  val byCell = frames.associateBy { ((it.at - windowStart) / cell).toInt().coerceIn(0, TrimMeasures.CloseUpFrames - 1) }
  Box(modifier) {
    Row(Modifier.fillMaxSize()) {
      repeat(TrimMeasures.CloseUpFrames) { index ->
        Box(Modifier.weight(1f).fillMaxHeight().background(empty)) {
          byCell[index]?.let { frame ->
            Image(
              bitmap = frame.image,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }
    }
    Box(
      Modifier.fillMaxSize().drawBehind {
        val start = scale().along(draft.from)
        val end = scale().along(draft.to)
        drawRect(dim, Offset.Zero, Size(size.width * start, size.height))
        drawRect(dim, Offset(size.width * end, 0f), Size(size.width * (1f - end), size.height))
        drawRect(
          box,
          Offset(size.width * start, 0f),
          Size(size.width * (end - start), size.height),
          style = Stroke(boxWidth.toPx()),
        )
      },
    )
  }
}

private fun DrawScope.drawStripes(
  color: Color,
  from: Float,
  to: Float,
  lit: Dp,
  dark: Dp,
) {
  val on = lit.toPx()
  val period = on + dark.toPx()
  val left = size.width * from
  val right = size.width * to
  var x = 0f
  while (x < right) {
    val first = maxOf(x, left)
    val last = minOf(x + on, right)
    if (last > first) drawRect(color, Offset(first, 0f), Size(last - first, size.height))
    x += period
  }
}
