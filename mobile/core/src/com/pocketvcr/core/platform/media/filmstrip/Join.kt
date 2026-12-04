package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.TapeLimits
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.filters.tape.TapeSettle
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.motion.Easing
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Lays a video's first second over used tape: a torn band rolls down once under a tint while the sound
 * rises over [Dip]. Both settle by the last frame, and the join adds no time.
 */
internal object Join {
  const val HeadFrames = TapeLimits.FramesPerSecond

  // The picture is not faded.
  val Dip: Duration = 200.milliseconds

  private const val BandHeight = 0.16f
  private const val TearShift = 0.08f

  private const val BandSnow = 1f

  private const val JoinIntensity = 1f

  /**
   * Whole frames, never more than half the part.
   */
  fun headFrames(partFrames: Long): Int = minOf(HeadFrames.toLong(), partFrames / 2).toInt()

  fun head(frames: Int): Duration = FrameGrid.frames(frames.toLong())

  /**
   * With [rolls] false, for reduced motion, there is no band and the tint stays.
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

  /**
   * Snows the whole of the leader's last [TapeLeader.SnowLength] and clears it by its end, as the join's band settles,
   * so the first video rolls in from a deck that has just found the picture.
   */
  fun snow(seed: Int): Vhs =
    Vhs(
      intensity = 0f,
      tape = TapeSpeed.EP,
      seed = seed,
      tracking = Tracking.Off,
      settle = TapeSettle(from = JoinIntensity, over = TapeLeader.SnowLength, easing = Easing.EaseIn),
      snow = 1f,
    )
}
