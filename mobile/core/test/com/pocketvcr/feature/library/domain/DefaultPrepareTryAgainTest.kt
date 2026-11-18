package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.FakePrepareVideo
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareVideo
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.domain.tape.inFlight
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.background.StoppedBy
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

private fun file(name: String): VideoRef = VideoRef.File("$name.mp4")

/**
 * Ends with [reason] each time one of [failing] is prepared, until a test takes it out.
 * Interrupted is what a stop that repeats ends with.
 */
private class Failing(
  private val inner: PrepareVideo,
  val failing: MutableSet<PartId>,
  private val reason: MediaError = MediaError.Interrupted,
) : PrepareVideo {
  val tries = mutableListOf<PartId>()

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    if (part.id in failing) {
      flow {
        tries += part.id
        emit(PrepareProgress.Failed(reason))
      }
    } else {
      inner.prepare(tape, part, rule, cover)
    }
}

/**
 * A video that was stopped and is held says so with an entry, whoever stopped it, and "Try again"
 * takes it up: none waits with nothing queued and no way forward.
 */
class DefaultPrepareTryAgainTest {
  private val repository = FakeTapeRepository()
  private val prepare = FakePrepareVideo()
  private val copies = FakeTapeCopies()
  private val info = VideoInfo(Length, IntSize(1920, 1080), frameRate = 30f)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val background = FakeExportBackground()
  private val foreground = FakeAppForeground()

  private suspend fun tapeOf(
    vararg names: String,
    ready: Boolean = true,
  ): Tape {
    val tape = repository.addVideo(file(names.first()), Length)
    repository.addParts(tape.id, names.drop(1).map { NewPart(file(it), Length, recordedAt = null) })
    current(tape.id).parts.forEach { repository.setReady(tape.id, it.id, ready) }
    return current(tape.id)
  }

  private fun current(id: TapeId): Tape = repository.current.single { it.id == id }

  private fun TestScope.queue(with: PrepareVideo = prepare) =
    queueOf(with, repository, copies, prober, background, backgroundScope, foreground = foreground)
      .also { runCurrent() }

  private fun store(video: VideoRef) {
    copies.store(video, info)
    prober.outcomes[copies.copyOf(video)] = ProbeOutcome.Playable(info.copy(displaySize = IntSize(1280, 720)))
  }

  private fun DefaultPrepareParts.progressOf(part: PartId): PrepareProgress? =
    parts.value.firstOrNull { it.part == part }?.progress

  private fun DefaultPrepareParts.inFlight(): List<PartId> = parts.value.filter { it.progress.inFlight }.map { it.part }

  @Test
  fun retry_aVideoTheCancelStopped_takesItUpAndLeavesTheOthersStopped() =
    runTest {
      val gated = Gated(repository)
      val tape = tapeOf("a", "b", ready = false)
      val (asked, other) = tape.parts.map { it.id }
      gated.gated += tape.parts.map { it.id }
      foreground.arrive()
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      queue.retry(asked)
      runCurrent()

      assertEquals(true, queue.progressOf(asked)?.inFlight)
      assertEquals(PrepareProgress.Stopped, queue.progressOf(other))
      assertEquals(2, gated.ran.count { it == asked })
    }

  @Test
  fun retry_whileBehind_takesTheVideoUpAllTheSame() =
    runTest {
      val gated = Gated(repository)
      val tape = tapeOf("a", "b", ready = false)
      val (asked, other) = tape.parts.map { it.id }
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertEquals(PrepareProgress.Stopped, queue.progressOf(asked))

      queue.retry(asked)
      runCurrent()

      assertEquals(listOf(asked), queue.inFlight())
      assertEquals(PrepareProgress.Stopped, queue.progressOf(other))
    }

  @Test
  fun copyFor_aVideoOnTheTapeWhoseCopyFailed_makesItAndNoLongerSaysItFailed() =
    runTest {
      val failing = Failing(Gated(repository, onDone = { store(it.video) }), mutableSetOf(), MediaError.NoSpace)
      val tape = tapeOf("a", "b", ready = false)
      val failed = tape.parts.first()
      failing.failing += failed.id
      val queue = queue(failing)
      assertEquals(PrepareProgress.Failed(MediaError.NoSpace), queue.progressOf(failed.id))
      failing.failing.clear()

      val outcome = queue.copyFor(tape.id, failed)
      runCurrent()

      assertIs<CopyOutcome.Prepared>(outcome)
      assertTrue(queue.parts.value.isEmpty(), "left: ${queue.parts.value}")
    }

  @Test
  fun reconcile_aReadyVideoWhoseCopyFailedAndWhoseTapeIsCutDownToItAlone_noLongerSaysItFailed() =
    runTest {
      val tape = tapeOf("a", "b")
      val (kept, taken) = tape.parts.map { it.id }
      foreground.arrive()
      val queue = queue(Failing(Gated(repository), mutableSetOf(kept), MediaError.NoSpace))
      assertEquals(PrepareProgress.Failed(MediaError.NoSpace), queue.progressOf(kept))
      repository.markPlayed(tape.id)
      runCurrent()
      assertEquals(PrepareProgress.Failed(MediaError.NoSpace), queue.progressOf(kept))

      repository.removePart(tape.id, taken)
      runCurrent()

      assertTrue(queue.parts.value.isEmpty(), "left: ${queue.parts.value}")
    }

  @Test
  fun retry_aReadyVideoWhoseCopyAgainTheCancelStopped_makesItsCopy() =
    runTest {
      val gated = Gated(repository)
      val tape = tapeOf("a", "b")
      val (asked, other) = tape.parts.map { it.id }
      gated.gated += tape.parts.map { it.id }
      foreground.arrive()
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertEquals(PrepareProgress.Stopped, queue.progressOf(asked))

      queue.retry(asked)
      runCurrent()

      assertEquals(listOf(asked), queue.inFlight())
      assertEquals(PrepareProgress.Stopped, queue.progressOf(other))
    }

  @Test
  fun interrupted_twiceWithNothingMadeReady_isHeldByAnEntryThatSaysSoAndIsTakenUpWhenTriedAgain() =
    runTest {
      val tape = tapeOf("a", "b", ready = false)
      val (first, second) = tape.parts.map { it.id }
      val making = Gated(repository)
      val interrupting = Failing(making, mutableSetOf(first))
      foreground.arrive()
      val queue = queue(interrupting)
      assertEquals(listOf(first, first), interrupting.tries)
      assertEquals(
        listOf(first to PrepareProgress.Stopped, second to PrepareProgress.Stopped),
        queue.parts.value.map { it.part to it.progress },
      )
      interrupting.failing.clear()

      queue.retry(first)
      runCurrent()

      assertEquals(listOf(first), making.ran)
      assertEquals(listOf(second to PrepareProgress.Stopped), queue.parts.value.map { it.part to it.progress })
      queue.retry(second)
      runCurrent()
      assertEquals(listOf(first, second), making.ran)
      assertTrue(current(tape.id).parts.all { it.ready })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun stop_aSecondTimeWhileTheAppStillCountsAsInFront_holdsEachVideoWithAnEntryAndTryAgainTakesItUp() =
    runTest {
      val gated = Gated(repository)
      val tape = tapeOf("a", "b", ready = false)
      val ids = tape.parts.map { it.id }
      gated.gated += ids
      foreground.arrive()
      val queue = queue(gated)
      // The screen was hidden for less than the grace both times, so no arrival follows either stop.
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      assertEquals(ids, queue.inFlight())

      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      assertEquals(ids.map { it to PrepareProgress.Stopped }, queue.parts.value.map { it.part to it.progress })
      repository.markPlayed(tape.id)
      runCurrent()
      assertEquals(2, gated.ran.count { it == ids.first() })

      queue.retry(ids.first())
      runCurrent()

      assertEquals(listOf(ids.first()), queue.inFlight())
      assertEquals(3, gated.ran.count { it == ids.first() })
    }

  @Test
  fun stop_aSecondTimeWithNothingMadeReady_isTakenUpWhenVideosAreAddedToItsTape() =
    runTest {
      val gated = Gated(repository)
      val tape = tapeOf("a", "b", ready = false)
      val ids = tape.parts.map { it.id }
      gated.gated += ids
      foreground.arrive()
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      assertTrue(queue.parts.value.all { it.progress == PrepareProgress.Stopped })

      queue.add(tape.id) {
        repository.addParts(tape.id, listOf(NewPart(file("c"), Length, recordedAt = null)))
        tape.id
      }
      runCurrent()

      assertTrue(ids.all { it in queue.inFlight() })
    }

  @Test
  fun stop_aSecondTimeAfterAnotherTapesVideoWasMadeReady_takesUpTheTapeThatOnlyWaitedBehind() =
    runTest {
      val gated = Gated(repository)
      val ahead = tapeOf("a", "b", ready = false)
      val behind = tapeOf("y", "z", ready = false)
      val waiting = behind.parts.map { it.id }
      gated.gated += (ahead.parts + behind.parts).map { it.id }
      foreground.arrive()
      val queue = queue(gated)
      gated.gated -= ahead.parts.first().id

      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      assertTrue(current(ahead.id).parts.first().ready)
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()

      assertTrue(waiting.all { it in queue.inFlight() }, "held: ${queue.parts.value}")
      assertTrue(queue.parts.value.none { it.progress == PrepareProgress.Stopped })
    }

  @Test
  fun reconcile_aReadyVideoTheCancelStoppedWhoseTapeIsCutDownToItAlone_dropsTheEntryItNoLongerNeeds() =
    runTest {
      val gated = Gated(repository)
      val tape = tapeOf("a", "b")
      val (kept, taken) = tape.parts.map { it.id }
      gated.gated += tape.parts.map { it.id }
      foreground.arrive()
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertEquals(PrepareProgress.Stopped, queue.progressOf(kept))

      repository.removePart(tape.id, taken)
      runCurrent()

      assertTrue(queue.parts.value.isEmpty(), "left: ${queue.parts.value}")
      assertEquals(1, gated.ran.count { it == kept })
    }

  @Test
  fun reconcile_aVideoTheCancelStoppedThatIsNotReady_keepsItsEntryWhenItsTapeIsCutDownToItAlone() =
    runTest {
      val gated = Gated(repository)
      val tape = tapeOf("a", "b", ready = false)
      val (kept, taken) = tape.parts.map { it.id }
      gated.gated += tape.parts.map { it.id }
      foreground.arrive()
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      repository.removePart(tape.id, taken)
      runCurrent()

      assertEquals(listOf(kept to PrepareProgress.Stopped), queue.parts.value.map { it.part to it.progress })
    }
}
