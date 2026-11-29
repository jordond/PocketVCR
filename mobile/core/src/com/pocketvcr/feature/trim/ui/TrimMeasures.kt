package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.model.deck.DeckTimings
import com.pocketvcr.core.model.tape.FrameGrid
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal object TrimMeasures {
  val CloseUp: Duration = 30.seconds

  const val CloseUpFrames = 8

  /**
   * Tall enough for the bar's track on a dense screen, so the pictures are not drawn larger than they show.
   */
  const val FramePx = 96

  /**
   * Interval between reads of the place while the picture plays.
   */
  val Tick: Duration = 100.milliseconds

  val Nudge: Duration = 1.seconds

  val Jump: Duration = 5.seconds

  /**
   * The deck's first rate, not a new number.
   */
  val SearchRate: Float = DeckTimings().searchRate

  const val LargeTextScale = 1.5f
}

internal fun windowAround(
  place: Duration,
  length: Duration,
): Duration =
  (place - TrimMeasures.CloseUp / 2).coerceIn(
    Duration.ZERO,
    (length - TrimMeasures.CloseUp).coerceAtLeast(Duration.ZERO),
  )

internal fun frameTimes(start: Duration): List<Duration> =
  List(TrimMeasures.CloseUpFrames) { index ->
    FrameGrid.snap(start + TrimMeasures.CloseUp * (2 * index + 1) / (2 * TrimMeasures.CloseUpFrames))
  }
