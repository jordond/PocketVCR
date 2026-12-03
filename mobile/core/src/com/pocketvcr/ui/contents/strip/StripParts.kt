package com.pocketvcr.ui.contents.strip

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.copy.clock
import kotlin.math.roundToInt
import kotlin.time.Duration

// How many widths of the strip each video that plays adds to the tape's length across it, and the most they add up to.
// A tape of three is one width long, so half of it shows beside the head at its start.
private const val SpanPerVideo = 0.3f
private const val MostSpans = 4f

// The strip says what it has in view only when that is less than this share of the tape.
private const val InViewShare = 0.5f

private const val NotchAlpha = 0.25f

/**
 * Holds where the tape is under the middle of the strip. The strip's scroll is that place: the tape slides and the
 * middle stays.
 */
@Stable
internal class TapeStripState(
  internal val scroll: ScrollState,
) {
  internal var places by mutableStateOf(emptyList<StripPlace>())
  internal var viewport by mutableFloatStateOf(0f)

  val playhead: Duration
    get() = places.timeAt(scroll.value.toFloat())

  /**
   * Gives the times at the strip's two edges, or null when the strip shows a good share of the tape at once.
   */
  val inView: ClosedRange<Duration>?
    get() {
      if (places.isEmpty() || viewport <= 0f || viewport >= places.extent * InViewShare) return null
      val at = scroll.value.toFloat()
      return places.timeAt(at - viewport / 2)..places.timeAt(at + viewport / 2)
    }

  /**
   * Slides the tape to [time], or jumps there when [animate] is false.
   */
  suspend fun seek(
    time: Duration,
    animate: Boolean = true,
  ) {
    val x = places.xAt(time).roundToInt()
    if (animate) scroll.animateScrollTo(x) else scroll.scrollTo(x)
  }
}

@Composable
internal fun rememberTapeStripState(): TapeStripState {
  val scroll = rememberScrollState()
  return remember(scroll) { TapeStripState(scroll) }
}

internal class StripLayout(
  val places: List<StripPlace>,
  val perSecond: Float,
)

/**
 * Lays [shown] out along a strip [width] wide: a block for each video, as wide as it is long.
 */
@Composable
internal fun rememberStripLayout(
  shown: List<ContentsEntry>,
  width: Dp,
): StripLayout {
  val density = LocalDensity.current
  val scale = stripTextScale()
  val gap = Theme.spacing.xxs
  val sizes = Theme.sizes
  return remember(shown, width, density, scale) {
    with(density) {
      val fixedWidth = { entry: ContentsEntry ->
        (if (entry.kind == RowKind.Preparing) sizes.stripBlockPreparing else sizes.stripBlockNarrow) * scale
      }
      val lengths = shown.filter { it.plays }.map { it.length }
      val fixed = shown.filter { !it.plays }.sumOf { fixedWidth(it).toPx().toDouble() }
      val spans = (lengths.size * SpanPerVideo).coerceIn(1f, MostSpans)
      val room = width.toPx() * spans - fixed.toFloat() - gap.toPx() * (shown.size - 1).coerceAtLeast(0)
      val least = (sizes.stripBlockMin * scale).toPx()
      val perSecond = stripScale(lengths, room, least)
      val played = stripWidths(lengths, least, perSecond).iterator()
      val widths = shown.map { if (it.plays) played.next() else fixedWidth(it).toPx() }
      StripLayout(
        places = stripPlaces(widths, shown.map { it.start }, shown.map { it.length }, gap.toPx()),
        perSecond = perSecond,
      )
    }
  }
}

/**
 * Draws the path the tape runs along under the blocks, with a row of notches along each edge that slide with the
 * tape. The path goes [reach] past both ends of the blocks, so the strip is filled from edge to edge with the tape's
 * start or its end at the middle.
 */
@Composable
internal fun Modifier.tapePath(reach: Dp): Modifier {
  val colors = Theme.colors
  val edge = Theme.sizes.stripPathEdge
  val notch = Theme.borders.thin
  val gap = Theme.sizes.stripNotchGap
  return drawBehind {
    val left = -reach.toPx()
    val right = size.width + reach.toPx()
    drawRect(colors.shadow, Offset(left, 0f), Size(right - left, size.height))
    val mark = Size(notch.toPx(), notch.toPx())
    val inset = (edge.toPx() - notch.toPx()) / 2
    val faint = colors.surface.copy(alpha = NotchAlpha)
    var x = left - left % gap.toPx()
    while (x < right) {
      drawRect(faint, Offset(x, inset), mark)
      drawRect(faint, Offset(x, size.height - inset - notch.toPx()), mark)
      x += gap.toPx()
    }
  }.padding(vertical = edge)
}

/**
 * Marks the tape's times above the blocks. A tap on it calls [onPlayhead] with the time tapped.
 */
@Composable
internal fun StripRuler(
  layout: StripLayout,
  total: Duration,
  onPlayhead: (Duration) -> Unit,
) {
  val gap = with(LocalDensity.current) { (Theme.sizes.stripRulerGap * stripTextScale()).toPx() }
  val marks =
    remember(layout, total, gap) {
      layout.places.rulerMarks(total, rulerStep(layout.perSecond, gap), gap)
    }
  val move by rememberUpdatedState(onPlayhead)
  val clear = with(LocalDensity.current) { Theme.spacing.xxs.roundToPx() }
  Box(
    Modifier
      // The head's tab stands above the ruler.
      .padding(top = Theme.sizes.headTab.height)
      .fillMaxWidth()
      .pointerInput(layout) { detectTapGestures { move(layout.places.timeAt(it.x)) } }
      .clearAndSetSemantics { },
  ) {
    // Holds the row's height when the tape has no video that plays, so the blocks do not jump up.
    Text(" ", style = Theme.typography.caption)
    if (total > Duration.ZERO) {
      marks.forEach { (time, x) ->
        Text(
          time.clock(),
          // Clear of the head's line when the mark is under it.
          modifier = Modifier.offset { IntOffset(x.roundToInt() + clear, 0) },
          style = Theme.typography.caption,
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * Draws the ring of the picked block inside the block's own edge, so it covers nothing above the strip.
 */
internal fun DrawScope.drawPickedRing(
  ring: Color,
  outline: Color,
  out: Float,
  line: Float,
) {
  val corner = CornerRadius(out)
  drawRoundRect(ring, Offset(out / 2, out / 2), Size(size.width - out, size.height - out), corner, style = Stroke(out))
  val within = out + line / 2
  drawRoundRect(
    outline,
    Offset(within, within),
    Size(size.width - within * 2, size.height - within * 2),
    corner,
    style = Stroke(line),
  )
}

/**
 * Widens what it is on by [side] each way, into the padding of the column it stands in.
 */
internal fun Modifier.bleed(side: Dp): Modifier =
  layout { measurable, constraints ->
    val extra = side.roundToPx() * 2
    val placed =
      measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra),
      )
    layout(placed.width - extra, placed.height) { placed.place(-side.roundToPx(), 0) }
  }
