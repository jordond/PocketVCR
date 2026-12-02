package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val MillisInSecond = 1000f

/**
 * Gives each video a width that matches its length at [pxPerSecond], and never less than [minWidth], which fits the
 * number tag.
 */
internal fun stripWidths(
  lengths: List<Duration>,
  minWidth: Float,
  pxPerSecond: Float,
): List<Float> = lengths.map { maxOf(minWidth, it.inWholeMilliseconds / MillisInSecond * pxPerSecond) }

/**
 * Finds the scale at which the blocks of [lengths] fill [available], once the short ones have taken [minWidth].
 * Gives 0 when the minimum widths alone do not fit, so every block is [minWidth] wide and the strip scrolls.
 */
internal fun stripScale(
  lengths: List<Duration>,
  available: Float,
  minWidth: Float,
): Float {
  var wide = lengths.filter { it > Duration.ZERO }
  var room = available - (lengths.size - wide.size) * minWidth
  while (wide.isNotEmpty()) {
    val seconds = wide.sumOf { it.inWholeMilliseconds } / MillisInSecond
    val scale = room / seconds
    if (scale <= 0f) return 0f
    val still = wide.filter { it.inWholeMilliseconds / MillisInSecond * scale >= minWidth }
    if (still.size == wide.size) return scale
    room -= (wide.size - still.size) * minWidth
    wide = still
  }
  return 0f
}

/**
 * Places one block on the strip. [start] is where its video starts on the tape, or null when it does not play.
 */
@Immutable
internal data class StripPlace(
  val x: Float,
  val width: Float,
  val start: Duration?,
  val length: Duration,
)

/**
 * Lays [widths] out left to right, [gap] apart. [starts] and [lengths] follow the same order.
 */
internal fun stripPlaces(
  widths: List<Float>,
  starts: List<Duration?>,
  lengths: List<Duration>,
  gap: Float,
): List<StripPlace> {
  var x = 0f
  return widths.mapIndexed { index, width ->
    StripPlace(x, width, starts[index], lengths[index]).also { x += width + gap }
  }
}

internal val List<StripPlace>.extent: Float
  get() = lastOrNull()?.let { it.x + it.width } ?: 0f

/**
 * Gives the place of the video that plays at [time], or the last one that plays when [time] is past the end.
 */
internal fun List<StripPlace>.indexAt(time: Duration): Int? {
  val playing = indices.filter { this[it].start != null }
  return playing.lastOrNull { this[it].start!! <= time } ?: playing.firstOrNull()
}

/**
 * Gives where [time] on the tape falls across the strip. A block that does not play takes no time, so it is passed.
 */
internal fun List<StripPlace>.xAt(time: Duration): Float {
  val place = indexAt(time)?.let { this[it] } ?: return 0f
  val start = place.start ?: return place.x
  if (place.length <= Duration.ZERO) return place.x
  val share = ((time - start) / place.length).coerceIn(0.0, 1.0)
  return place.x + place.width * share.toFloat()
}

/**
 * Gives the time on the tape at [x] across the strip. A gap, or a block that does not play, gives the end of the video
 * before it.
 */
internal fun List<StripPlace>.timeAt(x: Float): Duration {
  val before = filter { it.start != null && it.x <= x }.lastOrNull() ?: return Duration.ZERO
  val start = before.start ?: return Duration.ZERO
  if (before.width <= 0f) return start
  val share = ((x - before.x) / before.width).coerceIn(0f, 1f)
  return start + before.length * share.toDouble()
}

private val RulerSteps =
  listOf(1.seconds, 2.seconds, 5.seconds, 10.seconds, 15.seconds, 30.seconds, 1.minutes, 2.minutes, 5.minutes) +
    listOf(10.minutes, 15.minutes, 30.minutes)

/**
 * Picks the shortest step of the ruler whose marks stand at least [minGap] apart at [pxPerSecond].
 */
internal fun rulerStep(
  pxPerSecond: Float,
  minGap: Float,
): Duration = RulerSteps.firstOrNull { it.inWholeSeconds * pxPerSecond >= minGap } ?: RulerSteps.last()

/**
 * Lists the ruler's marks over [total], each with its place across the strip. A mark closer than [minGap] to the one
 * before it is left out, which happens where short videos take their minimum width.
 */
internal fun List<StripPlace>.rulerMarks(
  total: Duration,
  step: Duration,
  minGap: Float,
): List<Pair<Duration, Float>> {
  if (step <= Duration.ZERO) return emptyList()
  val marks = mutableListOf<Pair<Duration, Float>>()
  var at = Duration.ZERO
  while (at < total || marks.isEmpty()) {
    val x = xAt(at)
    if (marks.isEmpty() || x - marks.last().second >= minGap) marks += at to x
    at += step
  }
  return marks
}
