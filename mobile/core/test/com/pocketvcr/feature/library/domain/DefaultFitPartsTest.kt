package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.ProbesAtOnce
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.contents
import com.pocketvcr.core.domain.tape.tape
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.PendingVideo
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultFitPartsTest {
  private val prober = FakeVideoProber()
  private val downloads = FakeVideoDownloads()
  private val fit = DefaultFitParts(prober, downloads)
  private val first = VideoRef.File("a.mp4")
  private val second = VideoRef.File("b.mp4")
  private val third = VideoRef.File("c.mp4")

  private fun playable(length: Duration) = ProbeOutcome.Playable(VideoInfo(length, IntSize(1920, 1080), 30f))

  private fun tapeOfThree(): Tape = tape(first, second, third, length = 1.minutes)

  private fun Tape.id(index: Int): PartId = parts[index].id

  @Test
  fun invoke_everyPartIsProbedAndItsLengthReturned() =
    runTest {
      val tape = tapeOfThree()
      prober.outcomes[first] = playable(30.seconds)
      prober.outcomes[second] = playable(1.minutes)
      prober.outcomes[third] = playable(10.seconds)

      val found = fit(tape)

      assertEquals(setOf<VideoRef>(first, second, third), prober.probed.toSet())
      assertEquals(mapOf(tape.id(0) to 30.seconds, tape.id(1) to 1.minutes, tape.id(2) to 10.seconds), found)
    }

  @Test
  fun invoke_aTrimPastTheNewEnd_isClampedWithoutTouchingTheStoredTrim() =
    runTest {
      val base = tapeOfThree()
      val tape = base.copy(parts = base.parts.map { it.copy(from = 10.seconds, to = 50.seconds) })
      prober.outcome = playable(30.seconds)

      val entries = tape.contents(probed = fit(tape))

      assertEquals(List(3) { 20.seconds }, entries.map { it.length })
      assertEquals(List(3) { true }, entries.map { it.unfit })
      assertEquals(List(3) { 50.seconds }, tape.parts.map { it.to })
    }

  @Test
  fun invoke_lessThanTwoSecondsLeft_playsWhole() =
    runTest {
      val base = tapeOfThree()
      val tape = base.copy(parts = base.parts.map { it.copy(from = 10.seconds, to = 50.seconds) })
      prober.outcome = playable(11.seconds)

      val entry = tape.contents(probed = fit(tape)).first()

      assertEquals(11.seconds, entry.length)
      assertEquals(false, entry.part.trimmed)
    }

  @Test
  fun invoke_aGonePart_isNotProbed() =
    runTest {
      val tape = tapeOfThree()
      prober.outcome = playable(1.minutes)

      val found = fit(tape, missing = setOf(tape.id(1)))

      assertEquals(setOf(tape.id(0), tape.id(2)), found.keys)
      assertEquals(setOf<VideoRef>(first, third), prober.probed.toSet())
    }

  @Test
  fun invoke_aPartNotReady_isNotProbed() =
    runTest {
      val base = tapeOfThree()
      val tape = base.copy(parts = base.parts.mapIndexed { i, p -> if (i == 0) p.copy(ready = false) else p })
      prober.outcome = playable(1.minutes)

      val found = fit(tape)

      assertEquals(setOf(tape.id(1), tape.id(2)), found.keys)
      assertEquals(setOf<VideoRef>(second, third), prober.probed.toSet())
    }

  @Test
  fun invoke_aVideoStillInICloud_isNotProbed() =
    runTest {
      val tape = tapeOfThree()
      downloads.pending[second] = PendingVideo(1.minutes)
      prober.outcome = playable(1.minutes)

      val found = fit(tape)

      assertEquals(setOf(tape.id(0), tape.id(2)), found.keys)
      assertEquals(setOf<VideoRef>(first, third), prober.probed.toSet())
    }

  @Test
  fun invoke_probeFailsForOnePart_othersAreStillFound() =
    runTest {
      val tape = tapeOfThree()
      prober.outcomes[first] = ProbeOutcome.Unplayable(MediaError.Unreadable)
      prober.outcomes[second] = playable(30.seconds)
      prober.outcomes[third] = playable(40.seconds)

      val found = fit(tape)

      assertEquals(mapOf(tape.id(1) to 30.seconds, tape.id(2) to 40.seconds), found)
    }

  @Test
  fun invoke_probeThrowsForOnePart_othersAreStillFound() =
    runTest {
      val tape = tapeOfThree()
      val throwing =
        object : VideoProber {
          override suspend fun probe(video: VideoRef): ProbeOutcome =
            if (video == first) error("boom") else playable(30.seconds)
        }

      val found = DefaultFitParts(throwing, downloads)(tape)

      assertEquals(mapOf(tape.id(1) to 30.seconds, tape.id(2) to 30.seconds), found)
    }

  /** A prober that holds every probe until [release] and counts those running together. */
  private inner class GatedProber : VideoProber {
    val release = CompletableDeferred<Unit>()
    var running = 0
    var most = 0
    var cancelled = 0

    override suspend fun probe(video: VideoRef): ProbeOutcome {
      running++
      most = maxOf(most, running)
      try {
        release.await()
      } catch (e: kotlinx.coroutines.CancellationException) {
        cancelled++
        throw e
      } finally {
        running--
      }
      return playable(30.seconds)
    }
  }

  private fun tapeOfMany(count: Int): Tape = tape(*Array(count) { VideoRef.File("v$it.mp4") }, length = 1.minutes)

  @Test
  fun invoke_manyParts_probesNoMoreThanTheBoundTogether() =
    runTest {
      val gated = GatedProber()
      val tape = tapeOfMany(ProbesAtOnce * 2 + 1)
      val found = backgroundScope.async { DefaultFitParts(gated, downloads)(tape) }

      runCurrent()
      assertEquals(ProbesAtOnce, gated.running)
      gated.release.complete(Unit)
      advanceUntilIdle()

      assertEquals(ProbesAtOnce, gated.most)
      assertEquals(tape.parts.size, found.await().size)
    }

  @Test
  fun invoke_cancelledMidProbe_cancelsTheProbes() =
    runTest {
      val gated = GatedProber()
      val job = backgroundScope.launch { DefaultFitParts(gated, downloads)(tapeOfMany(ProbesAtOnce + 2)) }
      runCurrent()
      assertEquals(ProbesAtOnce, gated.running)

      job.cancel()
      runCurrent()

      assertEquals(ProbesAtOnce, gated.cancelled)
      assertTrue(gated.running == 0)
    }
}
