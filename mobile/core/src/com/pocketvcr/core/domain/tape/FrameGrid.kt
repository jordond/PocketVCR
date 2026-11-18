package com.pocketvcr.core.domain.tape

import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

private const val NanosPerSecond = 1_000_000_000L
private const val NanosPerMillisecond = 1_000_000L

/** The grid a tape's cuts are on, which is the grid the player lays clips on. */
internal object FrameGrid {
  val Frame: Duration = 1.seconds / TapeLimits.FramesPerSecond

  fun snap(at: Duration): Duration = frames(frameCount(at))

  /**
   * The last frame that ends at or before [at], give or take a millisecond: a length is stored in
   * whole milliseconds, which puts a frame's end just under its boundary.
   */
  fun floor(at: Duration): Duration =
    frames((at.inWholeNanoseconds + NanosPerMillisecond) * TapeLimits.FramesPerSecond / NanosPerSecond)

  /** How many frames [at] is, to the nearest, which absorbs the nanosecond a frame's length is rounded by. */
  fun frameCount(at: Duration): Long =
    (at.inWholeNanoseconds * TapeLimits.FramesPerSecond + NanosPerSecond / 2) / NanosPerSecond

  fun frames(count: Long): Duration = (count * NanosPerSecond / TapeLimits.FramesPerSecond).nanoseconds
}
