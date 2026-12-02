package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.ui.contents.ContentsEntry
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Shows the whole tape as one stripe, a piece for each video that plays in its colour and as long as its share of
 * the tape, with the head's place on it. [inView] is the part of the tape the strip shows, drawn as a window, or
 * null for none. A tap or a drag across the stripe goes to that place on the tape.
 *
 * Says nothing to a screen reader: the blocks of the strip do.
 */
@Composable
internal fun TapeOverview(
  rows: List<ContentsEntry>,
  playhead: Duration,
  inView: ClosedRange<Duration>?,
  onSeek: (time: Duration, animate: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val playing = rows.filter { it.plays && it.length > Duration.ZERO }
  val total = playing.fold(Duration.ZERO) { sum, entry -> sum + entry.length }
  if (total <= Duration.ZERO) return
  val colors = Theme.colors
  val tall = Theme.sizes.overviewStripe
  val line = Theme.borders.thin
  val over = Theme.spacing.xxs
  val marker = Theme.borders.bold
  val corner = Theme.spacing.xxs
  val length by rememberUpdatedState(total)
  val seek by rememberUpdatedState(onSeek)
  Box(
    modifier
      .fillMaxWidth()
      .height(Theme.sizes.touchTarget)
      .clearAndSetSemantics { }
      .pointerInput(Unit) {
        detectTapGestures { at -> seek(length * (at.x / size.width).coerceIn(0f, 1f).toDouble(), true) }
      }.pointerInput(Unit) {
        detectHorizontalDragGestures { change, _ ->
          change.consume()
          seek(length * (change.position.x / size.width).coerceIn(0f, 1f).toDouble(), false)
        }
      }.padding(vertical = (Theme.sizes.touchTarget - tall) / 2)
      .drawBehind {
        val round = CornerRadius(corner.toPx())
        val stripe = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), round)) }
        clipPath(stripe) {
          var x = 0f
          playing.forEachIndexed { index, entry ->
            val wide = size.width * (entry.length / total).toFloat()
            drawRect(entry.color?.fill ?: colors.surface, Offset(x, 0f), Size(wide, size.height))
            if (index > 0) drawRect(colors.outline, Offset(x - line.toPx() / 2, 0f), Size(line.toPx(), size.height))
            x += wide
          }
        }
        drawRoundRect(
          colors.outline,
          Offset(line.toPx() / 2, line.toPx() / 2),
          Size(size.width - line.toPx(), size.height - line.toPx()),
          round,
          style = Stroke(line.toPx()),
        )
        val out = over.toPx()
        if (inView != null) {
          val from = size.width * (inView.start / total).toFloat()
          val to = size.width * (inView.endInclusive / total).toFloat()
          drawRoundRect(
            colors.outline,
            Offset(from, -out),
            Size((to - from).coerceAtLeast(marker.toPx()), size.height + out * 2),
            round,
            style = Stroke(line.toPx()),
          )
        }
        val at = size.width * (playhead.coerceIn(Duration.ZERO, total) / total).toFloat()
        val left = at - marker.toPx() / 2
        drawRect(
          colors.outline,
          Offset(left - line.toPx() / 2, -out),
          Size(marker.toPx() + line.toPx(), size.height + out * 2),
        )
        drawRect(colors.primary, Offset(left, -out), Size(marker.toPx(), size.height + out * 2))
      },
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeOverviewPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    TapeOverview(
      rows = contentsState(ContentsSample.Several).rows,
      playhead = 10.seconds,
      inView = null,
      onSeek = { _, _ -> },
      modifier = Modifier.padding(Theme.spacing.lg),
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeOverviewWindowPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    TapeOverview(
      rows = contentsState(ContentsSample.Full).rows,
      playhead = 40.seconds,
      inView = 30.seconds..55.seconds,
      onSeek = { _, _ -> },
      modifier = Modifier.padding(Theme.spacing.lg),
    )
  }
}
