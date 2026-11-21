package com.pocketvcr.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.theme.Theme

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

/** A clock nobody has set flashes, as a deck's does after the power has been off. */
@Composable
internal fun Modifier.unsetClockBlink(): Modifier {
  val blink = rememberPausedBlink()
  return graphicsLayer { alpha = blink() }
}

/** What a display shows beside its counter. An [unset] display has a clock in the counter's place. */
@Immutable
internal data class DisplayShow(
  val unset: Boolean,
  val tapeIn: Boolean,
  val run: TapeRun,
)

/** Which way the tape runs and how fast, as the display's ring of lights shows it. */
internal enum class TapeRun(
  val loopMillis: Int?,
  val direction: Int,
) {
  Still(null, 0),
  Play(RunPlayMillis, 1),
  Forward(RunWindMillis, 1),
  Reverse(RunWindMillis, -1),
  ;

  /** The segment the lit part of the ring starts at, [phase] of the way round, or null when the tape is still. */
  fun head(phase: Float?): Int? = phase?.let { (it * RunSegments).toInt().coerceAtMost(RunSegments - 1) * direction }
}

/** Whether [segment] of the ring is lit: none without a tape, all with a tape that is still, and a few from [head] round. */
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

/**
 * The lights of a deck's display: a cassette that is lit while one is in, and a ring whose lit
 * part chases round the way the tape runs, faster in a wind. Unlit, each is a ghost of itself, as
 * the segments of such a display are. They are as tall as the mode line they sit beside.
 */
@Composable
internal fun DisplayIndicators(
  show: DisplayShow,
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
