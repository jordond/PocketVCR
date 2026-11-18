package com.pocketvcr.feature.trim.ui.components

import com.pocketvcr.feature.trim.ui.Trim
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/**
 * What a bar shows: [span] of the video from [start]. A video whose length is not known yet has no
 * span, and then everything is at the bar's start. No answer here is NaN, and [along], which the
 * bar is laid out from, is always within the bar: a place that is not a number cannot be laid out.
 * [fraction] and [time] can still be infinite, for a time or a fraction far enough off the bar.
 */
internal class TrimScale(
  val start: Duration,
  val span: Duration,
) {
  private val measures: Boolean
    get() = span > Duration.ZERO && span.isFinite() && start.isFinite()

  /**
   * Where [at] is along the bar, 0 at its start and 1 at its end. Outside that range it is off the
   * bar. The bar's span and start are finite here, so only an infinite [at] gives an infinite share.
   */
  fun fraction(at: Duration): Float = if (measures) ((at - start) / span).toFloat() else 0f

  /** Where [at] is drawn along the bar: its [fraction], held to the bar's two ends. */
  fun along(at: Duration): Float = fraction(at).coerceIn(0f, 1f)

  /**
   * The time at [fraction] of the bar, which is the bar's start when it shows no span or [fraction]
   * is no number or infinite.
   */
  fun time(fraction: Float): Duration {
    if (!measures || !fraction.isFinite()) return start
    return start + span * fraction.toDouble()
  }

  companion object {
    /**
     * [zoom] is 0 for the whole video of [length] and 1 for the close-up from [windowStart]. A
     * [length] that is not known yet, which is zero, gives a bar with no span until it is zoomed.
     */
    fun of(
      length: Duration,
      windowStart: Duration,
      zoom: Float,
    ): TrimScale {
      val whole = length.known().toDouble(DurationUnit.SECONDS)
      val close = Trim.CloseUp.toDouble(DurationUnit.SECONDS)
      val stretch = if (zoom.isNaN()) 0.0 else zoom.coerceIn(0f, 1f).toDouble()
      return TrimScale(
        start = (windowStart.known().toDouble(DurationUnit.SECONDS) * stretch).seconds,
        span = (whole + (close - whole) * stretch).seconds,
      )
    }

    private fun Duration.known(): Duration = if (isFinite() && isPositive()) this else Duration.ZERO
  }
}
