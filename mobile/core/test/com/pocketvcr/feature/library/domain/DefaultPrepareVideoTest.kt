package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.FakeExportActivity
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.background.StoppedBy
import com.pocketvcr.core.platform.files.DownloadProgress
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.PendingVideo
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.held
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Length = 3.minutes
private val Small = VideoInfo(Length, IntSize(1920, 1080), frameRate = 30f)
private val Large = VideoInfo(Length, IntSize(3840, 2160), frameRate = 30f)

class DefaultPrepareVideoTest {
  private val video: VideoRef = VideoRef.File("a.mp4")
  private val repository = FakeTapeRepository()
  private val downloads = FakeVideoDownloads()
  private val prober = FakeVideoProber(ProbeOutcome.Playable(Small))
  private val copies = FakeTapeCopies()
  private val exports = FakeExportActivity()
  private val background = FakeExportBackground()
  private val prepare = DefaultPrepareVideo(repository, downloads, prober, copies, exports, background)

  /** A tape of one video that is not ready yet. */
  private suspend fun tape(): Tape {
    val tape = repository.addVideo(video, Length)
    repository.setReady(tape.id, tape.parts.single().id, false)
    return repository.current.single()
  }

  private val Tape.ready get() =
    repository.current
      .single { it.id == id }
      .parts
      .single()
      .ready

  private suspend fun run(
    tape: Tape,
    rule: CopyRule = CopyRule.Always,
  ): List<PrepareProgress> {
    val seen = mutableListOf<PrepareProgress>()
    prepare.prepare(tape.id, tape.parts.single(), rule).collect { seen += it }
    return seen
  }

  private fun TestScope.collecting(
    tape: Tape,
    seen: MutableList<PrepareProgress>,
    rule: CopyRule = CopyRule.Always,
  ) = launch { prepare.prepare(tape.id, tape.parts.single(), rule).collect { seen += it } }

  @Test
  fun prepare_aVideoOnATapeOfSeveral_copiesItAndMarksItReady() =
    runTest {
      val tape = tape()
      copies.script = listOf(ExportProgress.Running(0.5f, null), ExportProgress.Finished(copies.copyOf(video)))

      val seen = run(tape)

      assertEquals(
        listOf<PrepareProgress>(PrepareProgress.Copying(0f), PrepareProgress.Copying(0.5f), PrepareProgress.Ready),
        seen,
      )
      assertEquals(listOf(video), copies.made)
      assertTrue(tape.ready)
      assertEquals(listOf("begin ", "progress 0.5", "end"), background.events)
    }

  @Test
  fun prepare_aVideoThatMeasuresAnotherLengthThanWasStored_storesItSoItsCopyIsHeldWhenTheVideoIsAway() =
    runTest {
      val tape = tape()
      val measured = Length - 2.seconds
      prober.outcomes[video] = ProbeOutcome.Playable(Small.copy(duration = measured))
      prober.outcomes[copies.copyOf(video)] = ProbeOutcome.Playable(Small.copy(duration = measured))

      run(tape)
      val stored =
        repository.current
          .single()
          .parts
          .single()
      downloads.pending[video] = PendingVideo(Length)

      assertEquals(measured, stored.sourceLength)
      assertEquals(measured, copies.held(stored, prober, downloads)?.length)
      assertNull(copies.held(tape.parts.single(), prober, downloads))
    }

  @Test
  fun prepare_aWholeVideoUnder1080pAloneOnItsTape_isReadyWithNoCopy() =
    runTest {
      val tape = tape()

      val seen = run(tape, CopyRule.WhenTooLarge)

      assertEquals(listOf<PrepareProgress>(PrepareProgress.Ready), seen)
      assertTrue(copies.made.isEmpty())
      assertTrue(tape.ready)
    }

  @Test
  fun prepare_aWholeVideoOver1080pAloneOnItsTape_isCopied() =
    runTest {
      val tape = tape()
      prober.outcomes[video] = ProbeOutcome.Playable(Large)

      val seen = run(tape, CopyRule.WhenTooLarge)

      assertEquals(PrepareProgress.Ready, seen.last())
      assertEquals(listOf(video), copies.made)
    }

  @Test
  fun prepare_aVideoInTheCloud_downloadsFirst() =
    runTest {
      val tape = tape()
      downloads.pending[video] = PendingVideo(Length)
      downloads.script = listOf(DownloadProgress.Running(0.3f), DownloadProgress.Finished)

      val seen = run(tape)

      assertEquals(
        listOf(
          PrepareProgress.Downloading(0f),
          PrepareProgress.Downloading(0.3f),
          PrepareProgress.Copying(0f),
          PrepareProgress.Ready,
        ),
        seen,
      )
      assertEquals(listOf(video), downloads.downloaded)
    }

  @Test
  fun prepare_aCopyAnotherTapeHolds_isProbedAndUsedWithoutCopyingAgain() =
    runTest {
      val tape = tape()
      copies.store(video, Small)

      val seen = run(tape)

      assertEquals(listOf<PrepareProgress>(PrepareProgress.Ready), seen)
      assertTrue(copies.made.isEmpty())
      assertTrue(copies.copyOf(video) in prober.probed)
      assertTrue(tape.ready)
    }

  @Test
  fun prepare_aCopyOfAVideoThatChanged_isMadeAgain() =
    runTest {
      val tape = tape()
      copies.store(video, VideoInfo(1.minutes, IntSize(1920, 1080), frameRate = 30f))

      val seen = run(tape)

      assertEquals(PrepareProgress.Ready, seen.last())
      assertEquals(listOf(video), copies.made)
    }

  @Test
  fun prepare_aStoredCopyThatDoesNotPlay_isReplaced() =
    runTest {
      val tape = tape()
      copies.store(video, Small)
      prober.outcomes[copies.copyOf(video)] = ProbeOutcome.Unplayable(MediaError.Unreadable)
      copies.script = listOf(ExportProgress.Finished(VideoRef.File("fresh.mp4")))

      val seen = run(tape)

      assertEquals(PrepareProgress.Ready, seen.last())
      assertEquals(listOf(video), copies.deleted)
      assertEquals(listOf(video), copies.made)
      assertEquals(VideoRef.File("fresh.mp4"), copies.stored[copies.keyOf(video)]?.second)
    }

  @Test
  fun prepare_aVideoThatDoesNotProbe_fails() =
    runTest {
      val tape = tape()
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unsupported)

      assertEquals(listOf<PrepareProgress>(PrepareProgress.Failed(MediaError.Unsupported)), run(tape))
      assertFalse(tape.ready)
    }

  @Test
  fun prepare_downloadThatFails_failsMakesNoCopyAndIsNotReady() =
    runTest {
      val tape = tape()
      downloads.pending[video] = PendingVideo(Length)
      downloads.script = listOf(DownloadProgress.Failed)

      val seen = run(tape)

      assertEquals(
        listOf<PrepareProgress>(PrepareProgress.Downloading(0f), PrepareProgress.Failed(MediaError.Unreadable)),
        seen,
      )
      assertTrue(copies.made.isEmpty())
      assertFalse(tape.ready)
      assertEquals("end", background.events.last())
    }

  @Test
  fun prepare_copyThatFails_failsAndIsNotReady() =
    runTest {
      val tape = tape()
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))

      val seen = run(tape)

      assertEquals(
        listOf<PrepareProgress>(PrepareProgress.Copying(0f), PrepareProgress.Failed(MediaError.NoSpace)),
        seen,
      )
      assertFalse(tape.ready)
      assertFalse(copies.has(video))
    }

  @Test
  fun prepare_copyThatEndsWithNothing_fails() =
    runTest {
      val tape = tape()
      copies.script = emptyList()

      assertTrue(run(tape).last() is PrepareProgress.Failed)
      assertFalse(tape.ready)
    }

  @Test
  fun prepare_finishedCopyThatDoesNotPlay_isDeletedAndFails() =
    runTest {
      val tape = tape()
      prober.outcomes[copies.copyOf(video)] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      val seen = run(tape)

      assertEquals(PrepareProgress.Failed(MediaError.Unreadable), seen.last())
      assertFalse(copies.has(video))
      assertFalse(tape.ready)
    }

  @Test
  fun prepare_cancelledWhileCopying_leavesNoCopyAndIsNotReady() =
    runTest {
      val tape = tape()
      val steps = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }
      val seen = mutableListOf<PrepareProgress>()
      val job = collecting(tape, seen)
      runCurrent()
      steps.send(ExportProgress.Running(0.4f, null))
      runCurrent()
      assertEquals(1, copies.making)

      job.cancel()
      runCurrent()

      assertEquals(0, copies.making)
      assertFalse(copies.has(video))
      assertFalse(tape.ready)
      assertFalse(seen.any { it == PrepareProgress.Ready || it is PrepareProgress.Failed })
      assertEquals("end", background.events.last())
    }

  @Test
  fun prepare_cancelledFromTheBackgroundCover_stopsTheWork() =
    runTest {
      val tape = tape()
      copies.live = Channel(Channel.UNLIMITED)
      val job = collecting(tape, mutableListOf())
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertTrue(job.isCancelled)
      assertFalse(tape.ready)
    }

  @Test
  fun prepare_whileAnExportRuns_waitsForItThenGoesOn() =
    runTest {
      val tape = tape()
      exports.setWriting(true)
      val seen = mutableListOf<PrepareProgress>()
      collecting(tape, seen)
      runCurrent()

      assertEquals(listOf<PrepareProgress>(PrepareProgress.Waiting), seen)
      assertTrue(background.events.isEmpty())

      exports.setWriting(false)
      runCurrent()

      assertEquals(PrepareProgress.Ready, seen.last())
      assertTrue(tape.ready)
    }

  @Test
  fun prepare_twoAtOnce_runOneAtATime() =
    runTest {
      val first = tape()
      val second = repository.addVideo(VideoRef.File("b.mp4"), Length)
      repository.setReady(second.id, second.parts.single().id, false)
      val steps = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }
      val seenFirst = mutableListOf<PrepareProgress>()
      val seenSecond = mutableListOf<PrepareProgress>()
      collecting(first, seenFirst)
      runCurrent()
      collecting(repository.current.single { it.id == second.id }, seenSecond)
      runCurrent()

      assertEquals(listOf<PrepareProgress>(PrepareProgress.Waiting), seenSecond)
      assertEquals(listOf(video), copies.made)

      steps.send(ExportProgress.Finished(copies.copyOf(video)))
      steps.close()
      runCurrent()

      assertEquals(PrepareProgress.Ready, seenFirst.last())
      assertTrue(seenSecond.last() is PrepareProgress.Failed)
    }

  @Test
  fun prepare_finishedCopyCutShort_isDeletedAndFails() =
    runTest {
      val tape = tape()
      val short = VideoRef.File("short.mp4")
      prober.outcomes[short] =
        ProbeOutcome.Playable(VideoInfo(Length - 1.seconds, IntSize(1920, 1080), frameRate = 30f))
      copies.script = listOf(ExportProgress.Finished(short))

      val seen = run(tape)

      assertEquals(PrepareProgress.Failed(MediaError.Unreadable), seen.last())
      assertFalse(copies.has(video))
      assertFalse(tape.ready)
    }

  @Test
  fun prepare_copyAFewFramesShort_isTrusted() =
    runTest {
      val tape = tape()
      val near = VideoRef.File("near.mp4")
      prober.outcomes[near] =
        ProbeOutcome.Playable(VideoInfo(Length - 50.milliseconds, IntSize(1920, 1080), frameRate = 30f))
      copies.script = listOf(ExportProgress.Finished(near))

      assertEquals(PrepareProgress.Ready, run(tape).last())
    }

  @Test
  fun prepare_storedCopyCutShort_isReplaced() =
    runTest {
      val tape = tape()
      copies.store(video, Small)
      prober.outcomes[copies.copyOf(video)] =
        ProbeOutcome.Playable(VideoInfo(Length / 2, IntSize(1920, 1080), frameRate = 30f))
      copies.script = listOf(ExportProgress.Finished(VideoRef.File("fresh.mp4")))

      assertEquals(PrepareProgress.Ready, run(tape).last())
      assertEquals(listOf(video), copies.made)
    }

  @Test
  fun prepare_copyQueuedBehindAnExport_saysWaitingUntilItBegins() =
    runTest {
      val tape = tape()
      val steps = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }
      val seen = mutableListOf<PrepareProgress>()
      collecting(tape, seen)
      runCurrent()
      assertEquals(PrepareProgress.Copying(0f), seen.last())

      steps.send(ExportProgress.Waiting)
      runCurrent()
      assertEquals(PrepareProgress.Waiting, seen.last())

      steps.send(ExportProgress.Started)
      runCurrent()
      assertEquals(PrepareProgress.Copying(0f), seen.last())
      steps.send(ExportProgress.Finished(copies.copyOf(video)))
      steps.close()
      runCurrent()
      assertEquals(PrepareProgress.Ready, seen.last())
    }

  @Test
  fun prepare_underACoverTheCallerHolds_beginsNoneOfItsOwn() =
    runTest {
      val tape = tape()
      val held = background.begin("", cancel = {})
      background.events.clear()

      prepare.prepare(tape.id, tape.parts.single(), CopyRule.Always, held).collect {}

      assertTrue(background.events.isEmpty())
    }

  @Test
  fun prepare_aPartWhoseSizeWasNotKnown_storesTheSizeItReads() =
    runTest {
      val tape = tape()

      run(tape, CopyRule.WhenTooLarge)

      val read = (prober.outcome as ProbeOutcome.Playable).info.displaySize
      assertEquals(
        read,
        repository.current
          .single()
          .parts
          .single()
          .displaySize,
      )
    }
}
