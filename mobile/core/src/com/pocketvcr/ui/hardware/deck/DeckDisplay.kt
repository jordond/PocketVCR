package com.pocketvcr.ui.hardware.deck

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_clock_unset
import com.pocketvcr.ui.copy.toTimecode
import com.pocketvcr.ui.hardware.CounterStyle
import com.pocketvcr.ui.hardware.DeckSkin
import org.jetbrains.compose.resources.stringResource

// The display's two indicators, in shares of the height of its mode line.
private const val IndicatorAspect = 2.6f
private const val IndicatorGhost = 0.14f
private const val IndicatorLine = 0.09f
private const val LightCassetteWidth = 1.4f
private const val LightCassetteHeight = 0.72f
private const val LightCassetteCorner = 0.12f
private const val LightCassetteReel = 0.13f
private const val LightCassetteReelInset = 0.28f
private const val RunRadius = 0.34f
internal const val RunSegments = 8
internal const val RunLit = 3
private const val RunSegmentSweep = 28f
private const val RunPlayMillis = 1600
private const val RunWindMillis = 400
private const val FullTurn = 360f
private const val QuarterTurn = 90f

@Composable
private fun Modifier.unsetClockBlink(): Modifier {
  val blink = rememberPausedBlink()
  return graphicsLayer { alpha = blink() }
}

/**
 * An [unset] display shows the clock nobody set in the counter's place.
 */
@Immutable
internal data class DeckDisplayShow(
  val unset: Boolean,
  val tapeIn: Boolean,
  val run: TapeRun,
)

internal enum class TapeRun(
  val loopMillis: Int?,
  val direction: Int,
) {
  Still(null, 0),
  Play(RunPlayMillis, 1),
  Forward(RunWindMillis, 1),
  Reverse(RunWindMillis, -1),
  ;

  /**
   * Gives the segment the lit part of the ring starts at, [phase] of the way round, or null while the tape is still.
   */
  fun head(phase: Float?): Int? = phase?.let { (it * RunSegments).toInt().coerceAtMost(RunSegments - 1) * direction }
}

internal fun runSegmentLit(
  segment: Int,
  head: Int?,
  tapeIn: Boolean,
): Boolean =
  when {
    !tapeIn -> false
    head == null -> true
    else -> (segment - head).mod(RunSegments) < RunLit
  }

internal fun tapeRun(keys: DeckKeys?): TapeRun =
  when (keys?.active) {
    TransportButton.Rewind -> TapeRun.Reverse
    TransportButton.FastForward -> TapeRun.Forward
    TransportButton.PlayPause -> if (keys.playing) TapeRun.Play else TapeRun.Still
    null -> TapeRun.Still
  }

@Composable
private fun DisplayIndicators(
  show: DeckDisplayShow,
  skin: DeckSkin,
) {
  val height =
    with(LocalDensity.current) {
      Theme.typography.readout.lineHeight
        .toDp()
    }
  val phase = show.run.loopMillis?.let { rememberLoopPhase(it, label = "DeckTapeRun") }
  // The ring is drawn again when its lit part steps on, and not for each frame between.
  val head by remember(phase, show.run) { derivedStateOf { show.run.head(phase?.value) } }
  val glow = skin.displayGlow
  Spacer(
    Modifier
      .height(height)
      .aspectRatio(IndicatorAspect)
      .drawBehind {
        val unit = size.height
        val stroke = Stroke(unit * IndicatorLine)
        val cassette = Size(unit * LightCassetteWidth, unit * LightCassetteHeight)
        val cassetteAt = Offset(0f, (unit - cassette.height) / 2)
        val cassetteAlpha = if (show.tapeIn) 1f else IndicatorGhost
        drawRoundRect(
          color = glow,
          topLeft = cassetteAt,
          size = cassette,
          cornerRadius = CornerRadius(unit * LightCassetteCorner),
          alpha = cassetteAlpha,
          style = stroke,
        )
        listOf(LightCassetteReelInset, 1f - LightCassetteReelInset).forEach { across ->
          drawCircle(
            color = glow,
            radius = unit * LightCassetteReel,
            center = Offset(cassette.width * across, unit / 2),
            alpha = cassetteAlpha,
            style = stroke,
          )
        }

        val radius = unit * RunRadius
        val ring = Offset(size.width - radius - stroke.width, unit / 2)
        val from = head
        repeat(RunSegments) { segment ->
          val lit = runSegmentLit(segment, from, show.tapeIn)
          drawArc(
            color = glow,
            startAngle = segment * FullTurn / RunSegments - RunSegmentSweep / 2 - QuarterTurn,
            sweepAngle = RunSegmentSweep,
            useCenter = false,
            topLeft = ring - Offset(radius, radius),
            size = Size(radius * 2, radius * 2),
            alpha = if (lit) 1f else IndicatorGhost,
            style = stroke,
          )
        }
      },
  )
}

private const val WidestReadout = "0:00:00"
private const val WidestTimecode = "00:00:00:00"
private const val DrumCount = 4

@Composable
private fun rememberReadoutMinimumWidth(
  widest: String = WidestReadout,
  style: TextStyle = Theme.typography.readout,
): Dp {
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  return remember(measurer, widest, style, density) {
    with(density) {
      measurer
        .measure(widest, style)
        .size.width
        .toDp()
    }
  }
}

@Composable
internal fun DeckDisplay(
  readout: () -> String,
  skin: DeckSkin,
  frame: () -> Int,
  show: DeckDisplayShow,
) {
  // One readout line tall, as deckFixedHeight counts it, even when a glyph comes from a taller fallback font.
  val line =
    with(LocalDensity.current) {
      Theme.typography.readout.lineHeight
        .toDp()
    }
  Box(
    modifier =
      Modifier
        .background(skin.displayGround, Theme.shapes.xs)
        .height(line + Theme.spacing.xxs * 2)
        .padding(horizontal = Theme.spacing.xs),
    contentAlignment = Alignment.CenterStart,
  ) {
    Readout(readout, skin, frame, show.unset)
  }
}

/**
 * A [large] display sits beside the well. Only the wide deck's has room for a [largeCounter] under the mode.
 */
@Composable
internal fun DeckDisplay(
  readout: () -> String,
  status: String,
  skin: DeckSkin,
  frame: () -> Int,
  show: DeckDisplayShow,
  modifier: Modifier = Modifier,
  list: DeckList? = null,
  large: Boolean = false,
  largeCounter: Boolean = large,
) {
  Column(
    modifier =
      modifier
        .background(skin.displayGround, Theme.shapes.xs)
        .opensList(list)
        .padding(horizontal = if (large) Theme.spacing.sm else Theme.spacing.xxs)
        // The tab is as wide as the readout, and the display no wider than it, unless it is the wide deck's.
        .then(if (list != null && !large) Modifier.width(IntrinsicSize.Max) else Modifier),
    verticalArrangement = Arrangement.spacedBy(if (large) Theme.spacing.xxs else 0.dp, Alignment.CenterVertically),
    horizontalAlignment = if (large) Alignment.Start else Alignment.CenterHorizontally,
  ) {
    // With the tab, the three lines are as tall as the keys, so the deck is the same height with or without it.
    val mode: @Composable (Modifier) -> Unit = { modeModifier ->
      Text(
        text = status,
        modifier = modeModifier,
        color = skin.displayGlow,
        style =
          when {
            large -> Theme.typography.readout
            list != null -> Theme.typography.deck.statusTabbed
            else -> Theme.typography.readoutSmall
          },
        maxLines = 1,
      )
    }
    // Only the wide deck's display has room for them, and a counter on drums has no lights.
    if (largeCounter && skin.counter != CounterStyle.Drums) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        mode(Modifier.weight(1f))
        DisplayIndicators(show, skin)
      }
    } else {
      mode(Modifier)
    }
    // A counter on drums keeps its drums, at the size they are made.
    if (largeCounter && skin.counter == CounterStyle.Digits) {
      LargeCounter(readout, skin, show.unset)
    } else {
      Readout(
        readout = readout,
        skin = skin,
        frame = frame,
        unset = show.unset,
        style = if (list != null && !large) Theme.typography.deck.readoutTabbed else Theme.typography.readout,
      )
    }
    if (list != null) DeckListTab(list.label, skin)
  }
}

@Composable
private fun LargeCounter(
  readout: () -> String,
  skin: DeckSkin,
  unset: Boolean,
) {
  Text(
    text = if (unset) stringResource(Res.string.deck_clock_unset) else readout(),
    modifier = if (unset) Modifier.unsetClockBlink() else Modifier,
    color = skin.displayGlow,
    style = Theme.typography.deck.readoutLarge,
    maxLines = 1,
  )
}

@Composable
private fun Readout(
  readout: () -> String,
  skin: DeckSkin,
  frame: () -> Int,
  unset: Boolean,
  style: TextStyle = Theme.typography.readout,
) {
  val width = Modifier.widthIn(min = rememberReadoutMinimumWidth())
  when (skin.counter) {
    CounterStyle.Timecode -> {
      Timecode(readout, skin, frame)
    }
    CounterStyle.Digits -> {
      Text(
        text = if (unset) stringResource(Res.string.deck_clock_unset) else readout(),
        modifier = if (unset) width.unsetClockBlink() else width,
        color = skin.displayGlow,
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
    CounterStyle.Drums -> {
      Drums(readout(), skin, style, width)
    }
  }
}

// Smaller figures, so the four fields fit the display. Only this text is written again as the frames count.
@Composable
private fun Timecode(
  readout: () -> String,
  skin: DeckSkin,
  frame: () -> Int,
) {
  val style = Theme.typography.deck.timecode
  val figure by remember(frame) { derivedStateOf(frame) }
  Text(
    text = readout().toTimecode(figure),
    modifier = Modifier.widthIn(min = rememberReadoutMinimumWidth(WidestTimecode, style)),
    color = skin.displayGlow,
    style = style,
    textAlign = TextAlign.Center,
    maxLines = 1,
  )
}

// Rolls the last four figures of [readout] on drums. A screen reader still hears the readout.
@Composable
private fun Drums(
  readout: String,
  skin: DeckSkin,
  style: TextStyle,
  modifier: Modifier = Modifier,
) {
  val figures = remember(readout) { readout.filter(Char::isDigit).takeLast(DrumCount).padStart(DrumCount, '0') }
  Row(
    modifier = modifier.semantics { contentDescription = readout },
    horizontalArrangement = Arrangement.spacedBy(Theme.borders.thin, Alignment.CenterHorizontally),
  ) {
    figures.forEach { figure -> Drum(figure, skin, style) }
  }
}

@Composable
private fun Drum(
  figure: Char,
  skin: DeckSkin,
  style: TextStyle,
) {
  val still = skipMotion()
  val turn = remember { Animatable(1f) }
  var shown by remember { mutableStateOf(figure) }
  var leaving by remember { mutableStateOf(figure) }
  LaunchedEffect(figure) {
    if (figure == shown) return@LaunchedEffect
    leaving = shown
    shown = figure
    if (still) {
      turn.snapTo(1f)
    } else {
      turn.snapTo(0f)
      turn.animateTo(1f, tween(Motion.Fast, easing = Motion.EaseOut))
    }
  }
  Box(
    Modifier
      .background(skin.displayGlow, Theme.shapes.xs)
      .padding(horizontal = Theme.borders.thin)
      .clipToBounds()
      .clearAndSetSemantics {},
  ) {
    Text(
      text = leaving.toString(),
      modifier = Modifier.graphicsLayer { translationY = -size.height * turn.value },
      color = skin.displayGround,
      style = style,
      maxLines = 1,
    )
    Text(
      text = shown.toString(),
      modifier = Modifier.graphicsLayer { translationY = size.height * (1f - turn.value) },
      color = skin.displayGround,
      style = style,
      maxLines = 1,
    )
  }
}
