package com.pocketvcr.feature.intro.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.lerp
import com.pocketvcr.designsystem.theme.Motion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private const val FullTurn = 2f * PI.toFloat()
private val InOut = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)

internal fun loopSwing(phase: Float): Float = (1f - cos(phase * FullTurn)) / 2f

internal fun loopSway(phase: Float): Float = sin(phase * FullTurn)

internal fun staggeredPhase(
  phase: Float,
  share: Float,
): Float = (phase - share).mod(1f)

private fun span(
  phase: Float,
  from: Float,
  to: Float,
): Float = ((phase - from) / (to - from)).coerceIn(0f, 1f)

/**
 * Places something in flight: [reach] is the share of its far offset it has, [lift] the share of its arc
 * it has risen, and [turn] the share of its tilt it has.
 */
@Immutable
internal data class IntroFlight(
  val reach: Float,
  val lift: Float,
  val turn: Float,
  val scale: Float,
  val alpha: Float,
)

private const val ThumbnailShown = 0.08f
private const val ThumbnailOverTape = 0.5f

internal const val ThumbnailAtTape = 0.74f
private const val ThumbnailGone = 0.8f
private const val ThumbnailReachOverTape = 0.4f
private const val ThumbnailScaleOverTape = 0.85f
private const val ThumbnailScaleAtTape = 0.25f
private const val ThumbnailScaleGone = 0.1f

internal fun thumbnailFlight(phase: Float): IntroFlight =
  when {
    phase <= ThumbnailOverTape -> {
      val along = InOut.transform(span(phase, 0f, ThumbnailOverTape))
      IntroFlight(
        reach = lerp(1f, ThumbnailReachOverTape, along),
        lift = along,
        turn = 1f - along,
        scale = lerp(1f, ThumbnailScaleOverTape, along),
        alpha = span(phase, 0f, ThumbnailShown),
      )
    }
    phase <= ThumbnailAtTape -> {
      val along = InOut.transform(span(phase, ThumbnailOverTape, ThumbnailAtTape))
      IntroFlight(
        reach = lerp(ThumbnailReachOverTape, 0f, along),
        lift = 1f - along,
        turn = 0f,
        scale = lerp(ThumbnailScaleOverTape, ThumbnailScaleAtTape, along),
        alpha = 1f,
      )
    }
    else -> {
      val along = span(phase, ThumbnailAtTape, ThumbnailGone)
      IntroFlight(
        reach = 0f,
        lift = 0f,
        turn = 0f,
        scale = lerp(ThumbnailScaleAtTape, ThumbnailScaleGone, along),
        alpha = 1f - along,
      )
    }
  }

private const val CopyShown = 0.12f
private const val CopyFading = 0.85f
private const val CopyStartScale = 0.2f

internal fun copyFlight(phase: Float): IntroFlight {
  val along = Motion.EaseOut.transform(phase.coerceIn(0f, 1f))
  return IntroFlight(
    reach = along,
    lift = 0f,
    turn = along,
    scale = lerp(CopyStartScale, 1f, along),
    alpha = minOf(span(phase, 0f, CopyShown), 1f - span(phase, CopyFading, 1f)),
  )
}

@Immutable
internal data class CassetteSquash(
  val x: Float,
  val y: Float,
) {
  companion object {
    val None = CassetteSquash(1f, 1f)
  }
}

private const val GulpStart = 0.7f
private const val GulpWide = 0.78f
private const val GulpTall = 0.86f
private val Wide = CassetteSquash(1.06f, 0.95f)
private val Tall = CassetteSquash(0.98f, 1.03f)

private fun between(
  from: CassetteSquash,
  to: CassetteSquash,
  along: Float,
): CassetteSquash = CassetteSquash(lerp(from.x, to.x, along), lerp(from.y, to.y, along))

internal fun cassetteGulp(phase: Float): CassetteSquash =
  when {
    phase <= GulpStart -> CassetteSquash.None
    phase <= GulpWide -> between(CassetteSquash.None, Wide, span(phase, GulpStart, GulpWide))
    phase <= GulpTall -> between(Wide, Tall, span(phase, GulpWide, GulpTall))
    else -> between(Tall, CassetteSquash.None, span(phase, GulpTall, 1f))
  }

/**
 * One beat per video: each winds a share of the tape on as it lands, and after the last the tape rewinds.
 */
internal object TapeWind {
  const val Videos = 4

  const val RestPlayed = 0.5f

  private const val WindEnd = 0.55f
  private const val RewindStart = 0.6f
  private const val RewindEnd = 0.85f
  private const val NameStarted = 0.05f

  // Puts the squash of [cassetteGulp] where a video reaches the tape.
  private const val GulpLead = 0.69f

  fun sinceLanding(phase: Float): Float = (phase - ThumbnailAtTape).mod(1f) * Videos

  fun played(phase: Float): Float {
    val beats = sinceLanding(phase)
    val video = floor(beats)
    val wound = (video + InOut.transform(span(beats - video, 0f, WindEnd))) / Videos
    val rewound = if (video < Videos - 1) 0f else InOut.transform(span(beats - video, RewindStart, RewindEnd))
    return lerp(wound, 0f, rewound)
  }

  /**
   * Written as the first video winds on, and wiped once the tape has rewound.
   */
  fun nameWritten(phase: Float): Float {
    val beats = sinceLanding(phase)
    return if (beats >= Videos - 1 + RewindEnd) 0f else span(beats, NameStarted, WindEnd)
  }

  fun gulpPhase(phase: Float): Float = (sinceLanding(phase) + GulpLead).mod(1f)
}

internal object DeckCardLoop {
  const val Steps = 8
  const val LoadedStep = 1
  const val PlayingStep = 2

  const val RestPhase = (PlayingStep + 0.5f) / Steps

  private const val LidOpen = 0.2f
  private const val Lifted = 0.5f
  private const val Dropping = 0.65f
  private const val LidShut = 0.3f

  fun step(phase: Float): Int = (phase * Steps).toInt().coerceIn(0, Steps - 1)

  /**
   * While it is loaded, and as a cycle starts until the lid has opened.
   */
  fun seated(phase: Float): Boolean {
    val beat = phase * Steps
    return beat >= LoadedStep || beat < LidOpen
  }

  /**
   * From 0 above the well to 1 seated: once the lid has opened it comes out, hangs and drops back in.
   */
  fun insertion(phase: Float): Float {
    val beat = phase * Steps
    return when {
      beat >= LoadedStep || beat <= LidOpen -> 1f
      beat <= Lifted -> 1f - Motion.EaseOut.transform(span(beat, LidOpen, Lifted))
      beat <= Dropping -> 0f
      else -> Motion.EaseIn.transform(span(beat, Dropping, LoadedStep.toFloat()))
    }
  }

  /**
   * From 0 to 1: it opens as a cycle starts and shuts over the loaded cassette.
   */
  fun lid(phase: Float): Float {
    val beat = phase * Steps
    return if (beat <
      LoadedStep
    ) {
      1f - span(beat, 0f, LidOpen)
    } else {
      span(beat, LoadedStep.toFloat(), LoadedStep + LidShut)
    }
  }
}
