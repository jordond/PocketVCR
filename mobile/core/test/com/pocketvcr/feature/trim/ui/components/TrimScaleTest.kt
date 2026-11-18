package com.pocketvcr.feature.trim.ui.components

import com.pocketvcr.core.domain.tape.FrameGrid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class TrimScaleTest {
  private val length = 4.minutes

  @Test
  fun of_notZoomed_isTheWholeVideo() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = 0f)

    assertEquals(0.seconds, scale.start)
    assertEquals(4.minutes, scale.span)
  }

  @Test
  fun of_zoomed_isTheCloseUpWindow() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = 1f)

    assertEquals(105.seconds, scale.start)
    assertEquals(30.seconds, scale.span)
  }

  @Test
  fun of_halfwayThroughTheStretch_isBetweenTheTwo() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = 0.5f)

    assertTrue(scale.span < 4.minutes && scale.span > 30.seconds)
  }

  @Test
  fun fraction_aTimeInTheWindow_isItsShareOfTheBar() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = 1f)

    assertEquals(0f, scale.fraction(105.seconds))
    assertEquals(0.5f, scale.fraction(120.seconds))
    assertEquals(1f, scale.fraction(135.seconds))
  }

  @Test
  fun fraction_aTimeOutsideTheWindow_isOffTheBar() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = 1f)

    assertTrue(scale.fraction(100.seconds) < 0f)
    assertTrue(scale.fraction(140.seconds) > 1f)
  }

  @Test
  fun time_aShareOfTheBar_isTheTimeThere() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = 1f)

    assertEquals(120.seconds, scale.time(0.5f))
  }

  @Test
  fun time_wholeVideo_aTapAtTheMiddleIsTheMiddle() {
    assertEquals(2.minutes, TrimScale.of(length, 0.seconds, 0f).time(0.5f))
  }

  @Test
  fun fraction_aLengthThatIsNotKnownYet_isTheStartOfTheBar() {
    val scale = TrimScale.of(Duration.ZERO, windowStart = Duration.ZERO, zoom = 0f)

    assertEquals(Duration.ZERO, scale.span)
    assertEquals(0f, scale.fraction(Duration.ZERO))
    assertEquals(0f, scale.fraction(5.seconds))
    assertEquals(0f, scale.fraction(-FrameGrid.Frame))
    assertEquals(0f, scale.along(Duration.ZERO))
  }

  @Test
  fun fraction_aZeroSpan_isTheStartOfTheBar() {
    val scale = TrimScale(105.seconds, Duration.ZERO)

    assertEquals(0f, scale.fraction(105.seconds))
    assertEquals(0f, scale.fraction(120.seconds))
  }

  @Test
  fun fraction_aSpanThatIsNoStretchOfTime_isTheStartOfTheBar() {
    assertEquals(0f, TrimScale(Duration.ZERO, -(30.seconds)).fraction(10.seconds))
    assertEquals(0f, TrimScale(Duration.ZERO, Duration.INFINITE).fraction(10.seconds))
    assertEquals(0f, TrimScale(Duration.INFINITE, 30.seconds).fraction(Duration.INFINITE))
  }

  @Test
  fun fraction_aTimeThatNeverComes_isInfinitelyOffTheBarAndANumber() {
    val scale = TrimScale.of(length, windowStart = Duration.ZERO, zoom = 0f)

    assertEquals(Float.POSITIVE_INFINITY, scale.fraction(Duration.INFINITE))
    assertEquals(Float.NEGATIVE_INFINITY, scale.fraction(-Duration.INFINITE))
  }

  @Test
  fun along_aTimeThatNeverComes_isHeldToTheBarsEnd() {
    val scale = TrimScale.of(length, windowStart = Duration.ZERO, zoom = 0f)

    assertEquals(1f, scale.along(Duration.INFINITE))
    assertEquals(0f, scale.along(-Duration.INFINITE))
    assertEquals(0.5f, scale.along(2.minutes))
  }

  @Test
  fun of_aZoomThatIsNoNumber_isTheWholeVideo() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = Float.NaN)

    assertEquals(0.seconds, scale.start)
    assertEquals(4.minutes, scale.span)
  }

  @Test
  fun of_aZoomPastItsEnds_isHeldToThem() {
    assertEquals(30.seconds, TrimScale.of(length, 105.seconds, Float.POSITIVE_INFINITY).span)
    assertEquals(4.minutes, TrimScale.of(length, 105.seconds, Float.NEGATIVE_INFINITY).span)
  }

  @Test
  fun of_aLengthOrWindowThatIsNoStretchOfTime_isFinite() {
    listOf(Duration.INFINITE, -Duration.INFINITE, -(4.seconds)).forEach { odd ->
      listOf(0f, 0.5f, 1f).forEach { zoom ->
        val scale = TrimScale.of(odd, windowStart = odd, zoom = zoom)

        assertTrue(scale.start.isFinite() && scale.span.isFinite())
        assertTrue(scale.fraction(10.seconds).isFinite())
      }
    }
  }

  @Test
  fun of_aLengthThatIsNotKnownYetZoomed_isTheCloseUp() {
    val scale = TrimScale.of(Duration.ZERO, windowStart = Duration.ZERO, zoom = 1f)

    assertEquals(30.seconds, scale.span)
    assertEquals(0.5f, scale.fraction(15.seconds))
  }

  @Test
  fun time_aBarWithNoSpan_isItsStart() {
    val scale = TrimScale.of(Duration.ZERO, windowStart = Duration.ZERO, zoom = 0f)

    assertEquals(Duration.ZERO, scale.time(0.5f))
  }

  @Test
  fun time_aShareThatIsNoNumber_isTheBarsStart() {
    val scale = TrimScale.of(length, windowStart = 105.seconds, zoom = 1f)

    assertEquals(105.seconds, scale.time(Float.NaN))
    assertEquals(105.seconds, scale.time(Float.POSITIVE_INFINITY))
    assertEquals(105.seconds, scale.time(Float.NEGATIVE_INFINITY))
  }
}
