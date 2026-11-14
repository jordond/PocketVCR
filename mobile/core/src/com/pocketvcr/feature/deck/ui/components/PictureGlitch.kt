package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import com.pocketvcr.ui.components.HardwareColors
import com.pocketvcr.ui.components.PictureLines
import com.pocketvcr.ui.components.drawNoiseBar
import com.pocketvcr.ui.components.noiseHash
import com.pocketvcr.ui.components.noiseUnit
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.ktx.rememberPhaseProgress
import com.pocketvcr.ui.theme.Theme
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

private const val FieldsPerSecond = 30
private const val MillisPerSecond = 1000
private const val WobbleLoop = 160
private const val RadiansPerTurn = 2f * PI.toFloat()

private const val BounceDepth = 0.022f
private const val BounceSwings = 2f
private const val WobbleDepth = 0.012f

private const val HeadSwitchShare = 0.025f
private const val HeadSwitchSalt = 31
private const val JitterStreaks = 3
private const val JitterSalt = 53
private const val JitterAlpha = 0.22f
private const val JitterLength = 0.3f

private const val SnowFlakes = 420
private const val SnowSalt = 71
private const val SnowLength = 0.05f
private const val SnowAlpha = 0.85f
private const val TopBandShare = 0.1f
private const val TopBandSalt = 97
private const val TintAlpha = 0.28f
private const val TintSalt = 113

private val Settled: () -> Float = { 1f }

/**
 * How far the deck's current settle has got, from 0 as it begins to 1 at its length, counted from
 * the mark and length the deck gave it. It is 1 when nothing is [active], and the clock is only
 * asked for frames while one is.
 */
@Composable
internal fun rememberSettleProgress(
  startedAt: ComparableTimeMark?,
  length: Duration,
  active: Boolean,
): () -> Float {
  if (!active) return Settled
  val elapsed = remember(startedAt) { startedAt?.elapsedNow() ?: Duration.ZERO }
  return rememberPhaseProgress(startedAt, length, elapsed)
}

/**
 * Moves the whole picture the way a deck's does: a vertical bounce as picture search is entered or
 * left (docs/vcr-spec.md, rule 5), and a sideways wobble while play locks in. Both are read in the
 * layer block from the deck's [settleProgress], and the wobble's loop only runs while play locks in.
 */
@Composable
internal fun Modifier.pictureShake(
  bouncing: Boolean,
  lockingIn: Boolean,
  settleProgress: () -> Float,
): Modifier {
  val wobble = if (lockingIn) rememberLoopPhase(WobbleLoop, label = "picture wobble") else null
  return graphicsLayer {
    if (bouncing) {
      val settled = settleProgress()
      translationY = size.height * BounceDepth * (1f - settled) * sin(settled * BounceSwings * RadiansPerTurn)
    }
    if (wobble != null) {
      translationX = size.width * WobbleDepth * (1f - settleProgress()) * sin(wobble.value * RadiansPerTurn)
    }
  }
}

/**
 * The faults a VHS picture always has, drawn over it: the ragged noise of head switching along the
 * bottom edge and a few lines that jitter while it plays, and the snow, torn top and unstable
 * colour of play locking in. Everything that changes is read in the draw phase, and the clock is
 * only read while one of them is drawn.
 */
@Composable
internal fun PictureGlitch(
  headSwitching: Boolean,
  lockingIn: Boolean,
  settleProgress: () -> Float,
  modifier: Modifier = Modifier,
) {
  val field = if (headSwitching || lockingIn) rememberLoopPhase(MillisPerSecond, label = "glitch field") else null
  val colors = Theme.colors
  val tints = remember(colors) { listOf(colors.primary, colors.secondary) }

  Spacer(
    modifier.drawBehind {
      if (field == null) return@drawBehind
      val fieldIndex = (field.value * FieldsPerSecond).toInt()
      clipRect {
        if (headSwitching) {
          drawHeadSwitching(fieldIndex)
          drawLineJitter(fieldIndex)
        }
        if (lockingIn) drawLockIn(1f - settleProgress(), fieldIndex, tints)
      }
    },
  )
}

private fun DrawScope.drawHeadSwitching(field: Int) {
  val height = HeadSwitchShare * size.height
  drawNoiseBar(size.height - height, height, noiseHash(field, HeadSwitchSalt, 0))
}

private fun DrawScope.drawLineJitter(field: Int) {
  val line = size.height / PictureLines
  repeat(JitterStreaks) { index ->
    val length = JitterLength * noiseUnit(index, field, JitterSalt) * size.width
    drawRect(
      color = HardwareColors.noiseStreak,
      topLeft =
        Offset(
          noiseUnit(field, index, JitterSalt) * (size.width - length),
          noiseUnit(index, field, -JitterSalt) * size.height,
        ),
      size = Size(length, line),
      alpha = JitterAlpha,
    )
  }
}

private fun DrawScope.drawLockIn(
  unlocked: Float,
  field: Int,
  tints: List<Color>,
) {
  val tint = tints[noiseHash(field, TintSalt, 0).mod(tints.size)]
  drawRect(tint, alpha = TintAlpha * unlocked * noiseUnit(field, TintSalt, 1))

  drawNoiseBar(0f, TopBandShare * size.height * unlocked, noiseHash(field, TopBandSalt, 0))

  val line = size.height / PictureLines
  repeat((SnowFlakes * unlocked).toInt()) { flake ->
    val length = SnowLength * noiseUnit(flake, field, SnowSalt) * size.width
    drawRect(
      color = HardwareColors.noiseStreak,
      topLeft = Offset(noiseUnit(flake, field, 1) * size.width, noiseUnit(flake, field, 2) * size.height),
      size = Size(length, line),
      alpha = SnowAlpha * noiseUnit(flake, field, 3),
    )
  }
}
