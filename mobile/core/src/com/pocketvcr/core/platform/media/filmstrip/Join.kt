package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.TapeLimits
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.filters.tape.TapeSettle
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.motion.Easing
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Where a video begins over used tape: its first second carries a band of colour that rolls
 * down once from the top, with a tear in the band, under a tint, and its sound rises from silence
 * over [Dip]. The tint and the tear settle to nothing by the join's last frame, so the cut to the
 * rest of the video shows no step. It is the video's own first frames under another look, so it
 * adds no time.
 */
internal object Join {
  /** A second at the tape's 30 frames a second, or half the part if that is less. */
  const val HeadFrames = TapeLimits.FramesPerSecond

  /** The sound rises from silence over this long. The picture is not faded. */
  val Dip: Duration = 200.milliseconds

  /** The design's band is 16% of the picture's height, and its tear slides the rows by 8% of the width. */
  private const val BandHeight = 0.16f
  private const val TearShift = 0.08f

  /** At its middle the band is snow. */
  private const val BandSnow = 1f

  /** The join starts at the tape effect's full strength and settles to none. */
  private const val JoinIntensity = 1f

  /** The frames of a part of [partFrames] that are its join: whole frames, never more than half. */
  fun headFrames(partFrames: Long): Int = minOf(HeadFrames.toLong(), partFrames / 2).toInt()

  fun head(frames: Int): Duration = FrameGrid.frames(frames.toLong())

  /**
   * The effect over a join of [headFrames], laid on the join's own clip. The band is at the top on
   * the clip's first frame and takes the join's length to cross, so it rolls down once. The settle
   * eases in, so the band is plain for most of its roll and has faded by the last frame. With
   * [rolls] false there is no band and the tint stays, which is what reduced motion gets.
   */
  fun look(
    headFrames: Int,
    seed: Int,
    rolls: Boolean,
  ): List<EffectSpec> {
    val length = head(headFrames)
    val tracking =
      if (rolls) {
        Tracking.Rolling(period = length, height = BandHeight, shift = TearShift, snow = BandSnow, at = Duration.ZERO)
      } else {
        Tracking.Off
      }
    val settle = TapeSettle(from = JoinIntensity, over = length, easing = Easing.EaseIn)
    return listOf(Vhs(intensity = 0f, tape = TapeSpeed.EP, seed = seed, tracking = tracking, settle = settle))
  }
}
