package com.pocketvcr.core.model.tape

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

private fun part(length: Duration = 1.minutes) = wholeVideo(PartId("p"), VideoRef.File("a.mp4"), length)

private fun TrimOutcome.trimmed(): TapePart = assertIs<TrimOutcome.Trimmed>(this).part

class TapePartTest {
  @Test
  fun length_ofAWholeVideo_isTheSourceLength() {
    assertEquals(1.minutes, part().length)
    assertTrue(!part().trimmed)
  }

  @Test
  fun length_ofATrimmedPart_isFromInPointToOutPoint() {
    val trimmed = part().copy(from = 10.seconds, to = 25.seconds)

    assertEquals(15.seconds, trimmed.length)
    assertTrue(trimmed.trimmed)
  }

  @Test
  fun withTrim_inAndOutOffTheGrid_snapToTheNearestFrame() {
    val trimmed = part().withTrim(10.seconds + 14.milliseconds, 20.seconds + 20.milliseconds).trimmed()

    assertEquals(10.seconds, trimmed.from)
    assertEquals(20_033_333_333L.nanoseconds, trimmed.to)
  }

  @Test
  fun withTrim_aPartUnderTheMinimum_isTooShort() {
    assertEquals(TrimOutcome.PartTooShort, part().withTrim(10.seconds, 11.seconds))
  }

  @Test
  fun withTrim_aPartOfExactlyTheMinimum_isKept() {
    val trimmed = part().withTrim(10.seconds, 10.seconds + TapeLimits.ShortestPart).trimmed()

    assertEquals(TapeLimits.ShortestPart, trimmed.length)
  }

  @Test
  fun withTrim_anInPointAtTheStart_becomesNull() {
    val trimmed = part().withTrim(Duration.ZERO, 30.seconds).trimmed()

    assertNull(trimmed.from)
    assertEquals(30.seconds, trimmed.to)
  }

  @Test
  fun withTrim_anOutPointAtTheEnd_becomesNull() {
    val trimmed = part().withTrim(10.seconds, 1.minutes).trimmed()

    assertEquals(10.seconds, trimmed.from)
    assertNull(trimmed.to)
  }

  @Test
  fun withTrim_anOutPointPastTheEnd_becomesNull() {
    assertNull(part().withTrim(null, 2.minutes).trimmed().to)
  }

  @Test
  fun withTrim_anOutPointWithinAFrameOfTheEnd_becomesNull() {
    assertNull(part().withTrim(null, 1.minutes - 10.milliseconds).trimmed().to)
  }

  @Test
  fun withTrim_noTrim_clearsTheTrim() {
    val cleared = part().copy(from = 5.seconds, to = 30.seconds).withTrim(null, null).trimmed()

    assertTrue(!cleared.trimmed)
  }

  @Test
  fun withTrim_aVideoUnderTheMinimum_cannotBeTrimmed() {
    assertEquals(TrimOutcome.VideoTooShort, part(1.seconds).withTrim(null, 500.milliseconds))
    assertEquals(TrimOutcome.VideoTooShort, part(TapeLimits.ShortestPart - 1.milliseconds).withTrim(null, 1.seconds))
  }

  @Test
  fun withTrim_aVideoOfExactlyTheMinimum_canBeKeptWhole() {
    assertIs<TrimOutcome.Trimmed>(part(TapeLimits.ShortestPart).withTrim(null, null))
  }

  @Test
  fun withTrim_anInPointPastTheOutPoint_isTooShort() {
    assertEquals(TrimOutcome.PartTooShort, part().withTrim(30.seconds, 10.seconds))
  }

  @Test
  fun length_withAnInPointPastTheEndOfAVideoMeasuredShorter_isNothing() {
    val stored = part().copy(from = 40.seconds)

    assertEquals(Duration.ZERO, stored.copy(sourceLength = 30.seconds).length)
  }

  @Test
  fun fitted_aVideoThatIsStillAsLong_isUnchanged() {
    val stored = part().copy(from = 10.seconds, to = 30.seconds)

    assertEquals(stored, stored.fitted(1.minutes))
  }

  @Test
  fun fitted_aVideoNowShorterThanTheOutPoint_clampsTheOutPoint() {
    val fitted = part().copy(from = 10.seconds, to = 50.seconds).fitted(30.seconds)

    assertEquals(10.seconds, fitted.from)
    assertNull(fitted.to)
    assertEquals(30.seconds, fitted.sourceLength)
    assertEquals(20.seconds, fitted.length)
  }

  @Test
  fun fitted_aVideoNowShorterThanTheInPoint_playsWhole() {
    val fitted = part().copy(from = 40.seconds, to = 55.seconds).fitted(30.seconds)

    assertTrue(!fitted.trimmed)
    assertEquals(30.seconds, fitted.length)
  }

  @Test
  fun fitted_withUnderTheMinimumLeft_playsTheWholeVideo() {
    val fitted = part().copy(from = 29.seconds, to = 50.seconds).fitted(30.seconds)

    assertTrue(!fitted.trimmed)
    assertEquals(30.seconds, fitted.length)
  }

  @Test
  fun fitted_doesNotRewriteTheStoredPart() {
    val stored = part().copy(from = 40.seconds, to = 55.seconds)

    stored.fitted(30.seconds)

    assertEquals(40.seconds, stored.from)
    assertEquals(55.seconds, stored.to)
  }

  @Test
  fun withTrim_clearingATrimOnAVideoUnderTheMinimum_succeeds() {
    val cleared = part(1.seconds).copy(from = 100.milliseconds, to = 900.milliseconds).withTrim(null, null).trimmed()

    assertTrue(!cleared.trimmed)
  }

  @Test
  fun length_ofAnUntrimmedPart_isWholeFrames() {
    val off = part(10.seconds + 20.milliseconds)

    assertEquals(FrameGrid.snap(10.seconds), off.length)
    assertEquals(300L, FrameGrid.frameCount(off.length))
  }
}
