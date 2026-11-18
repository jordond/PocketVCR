package com.pocketvcr.feature.intro.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.lerp
import com.pocketvcr.ui.theme.Motion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private const val FullTurn = 2f * PI.toFloat()
private val InOut = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)

/** Rises from 0 to 1 and falls back to 0 over one cycle. */
internal fun swing(phase: Float): Float = (1f - cos(phase * FullTurn)) / 2f

/** Goes from 0 to 1, back through 0 to -1 and home over one cycle. */
internal fun sway(phase: Float): Float = sin(phase * FullTurn)

/** The phase of something that runs [share] of a cycle behind [phase]. */
internal fun staggered(
  phase: Float,
  share: Float,
): Float = (phase - share).mod(1f)

private fun span(
  phase: Float,
  from: Float,
  to: Float,
): Float = ((phase - from) / (to - from)).coerceIn(0f, 1f)

/**
 * Where something in flight is. [reach] is how much of its far offset it has, [lift] how much of
 * its arc it has risen, and [turn] how much of its tilt it has.
 */
@Immutable
internal data class Flight(
  val reach: Float,
  val lift: Float,
  val turn: Float,
  val scale: Float,
  val alpha: Float,
)

private const val ThumbnailShown = 0.08f
private const val ThumbnailOverTape = 0.5f

/** Where in its [thumbnailFlight] a video reaches the tape. */
internal const val ThumbnailAtTape = 0.74f
private const val ThumbnailGone = 0.8f
private const val ThumbnailReachOverTape = 0.4f
private const val ThumbnailScaleOverTape = 0.85f
private const val ThumbnailScaleAtTape = 0.25f
private const val ThumbnailScaleGone = 0.1f

/**
 * A video on its way into the tape: it arcs in over the cassette, shrinks into it and is gone for
 * the rest of the cycle.
 */
internal fun thumbnailFlight(phase: Float): Flight =
  when {
    phase <= ThumbnailOverTape -> {
      val along = InOut.transform(span(phase, 0f, ThumbnailOverTape))
      Flight(
        reach = lerp(1f, ThumbnailReachOverTape, along),
        lift = along,
        turn = 1f - along,
        scale = lerp(1f, ThumbnailScaleOverTape, along),
        alpha = span(phase, 0f, ThumbnailShown),
      )
    }
    phase <= ThumbnailAtTape -> {
      val along = InOut.transform(span(phase, ThumbnailOverTape, ThumbnailAtTape))
      Flight(
        reach = lerp(ThumbnailReachOverTape, 0f, along),
        lift = 1f - along,
        turn = 0f,
        scale = lerp(ThumbnailScaleOverTape, ThumbnailScaleAtTape, along),
        alpha = 1f,
      )
    }
    else -> {
      val along = span(phase, ThumbnailAtTape, ThumbnailGone)
      Flight(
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

/** A copy on its way out of the television: it grows as it leaves and fades at the end of its travel. */
internal fun copyFlight(phase: Float): Flight {
  val along = Motion.EaseOut.transform(phase.coerceIn(0f, 1f))
  return Flight(
    reach = along,
    lift = 0f,
    turn = along,
    scale = lerp(CopyStartScale, 1f, along),
    alpha = minOf(span(phase, 0f, CopyShown), 1f - span(phase, CopyFading, 1f)),
  )
}

@Immutable
internal data class Squash(
  val x: Float,
  val y: Float,
) {
  companion object {
    val None = Squash(1f, 1f)
  }
}

private const val GulpStart = 0.7f
private const val GulpWide = 0.78f
private const val GulpTall = 0.86f
private val Wide = Squash(1.06f, 0.95f)
private val Tall = Squash(0.98f, 1.03f)

private fun between(
  from: Squash,
  to: Squash,
  along: Float,
): Squash = Squash(lerp(from.x, to.x, along), lerp(from.y, to.y, along))

/** The cassette swallowing a video: at rest for most of the cycle, then wide, then tall, then back. */
internal fun gulp(phase: Float): Squash =
  when {
    phase <= GulpStart -> Squash.None
    phase <= GulpWide -> between(Squash.None, Wide, span(phase, GulpStart, GulpWide))
    phase <= GulpTall -> between(Wide, Tall, span(phase, GulpWide, GulpTall))
    else -> between(Tall, Squash.None, span(phase, GulpTall, 1f))
  }

/**
 * The tape on the first card recording the videos that fly into it, on a loop of [Videos] beats,
 * one for each video. As each video reaches the tape the reels wind a share of the tape from the
 * left reel onto the right one, and the name is written while the first one winds on. After the
 * last one the tape rewinds and its label is wiped, ready for the first again.
 */
internal object TapeWind {
  const val Videos = 4

  /** How much of a still tape has passed onto the right reel. */
  const val RestPlayed = 0.5f

  private const val WindEnd = 0.55f
  private const val RewindStart = 0.6f
  private const val RewindEnd = 0.85f
  private const val NameStarted = 0.05f

  /** Puts the squash of [gulp] where a video reaches the tape. */
  private const val GulpLead = 0.69f

  /** Beats since the first video reached the tape at the loop's [phase], from 0 up to [Videos]. */
  fun sinceLanding(phase: Float): Float = (phase - ThumbnailAtTape).mod(1f) * Videos

  /** How much of the tape has passed onto the right reel at the loop's [phase]. */
  fun played(phase: Float): Float {
    val beats = sinceLanding(phase)
    val video = floor(beats)
    val wound = (video + InOut.transform(span(beats - video, 0f, WindEnd))) / Videos
    val rewound = if (video < Videos - 1) 0f else InOut.transform(span(beats - video, RewindStart, RewindEnd))
    return lerp(wound, 0f, rewound)
  }

  /** How much of the name is on the label: written as the first video winds on, and wiped once the tape has rewound. */
  fun nameWritten(phase: Float): Float {
    val beats = sinceLanding(phase)
    return if (beats >= Videos - 1 + RewindEnd) 0f else span(beats, NameStarted, WindEnd)
  }

  /** The phase of the tape's [gulp], which starts each time a video reaches it. */
  fun gulpPhase(phase: Float): Float = (sinceLanding(phase) + GulpLead).mod(1f)
}

/** The deck's loop on the second card, a second to a step: empty, loaded, and then playing. */
internal object DeckLoop {
  const val Steps = 8
  const val LoadedStep = 1
  const val PlayingStep = 2

  /** The middle of the first playing step, which is what a still deck shows. */
  const val RestPhase = (PlayingStep + 0.5f) / Steps

  private const val LidOpen = 0.2f
  private const val Lifted = 0.5f
  private const val Dropping = 0.65f
  private const val LidShut = 0.3f

  fun step(phase: Float): Int = (phase * Steps).toInt().coerceIn(0, Steps - 1)

  /** Whether the cassette lies in the well: while it is loaded, and as a cycle starts, until the lid has opened. */
  fun seated(phase: Float): Boolean {
    val beat = phase * Steps
    return beat >= LoadedStep || beat < LidOpen
  }

  /**
   * How far the cassette is in the well, from 0 above it to 1 seated: once the lid has opened it
   * comes out, hangs and drops back in.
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

  /** How far the lid is shut, from 0 to 1: it opens as a cycle starts and shuts over the loaded cassette. */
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
