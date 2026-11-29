package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.inFlight
import com.pocketvcr.core.model.tape.prepare.unmadeOn
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.video.PendingVideo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

// Stands in for a stop that repeats.
private class AlwaysInterrupted(
  private val inner: PrepareVideo,
  private val interrupted: Set<PartId>,
) : PrepareVideo {
  val tries = mutableListOf<PartId>()

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    if (part.id in interrupted) {
      flow {
        tries += part.id
        emit(PrepareProgress.Failed(MediaError.Interrupted))
      }
    } else {
      inner.prepare(tape, part, rule, cover)
    }
}

class DefaultPrepareHeldTest : PreparePartsTestBase() {
  private fun DefaultPrepareParts.progressOf(part: PartId): PrepareProgress? =
    parts.value
      .firstOrNull {
        it.part == part
      }?.progress

  @Test
  fun interrupted_twiceWithNothingMadeReady_waitsForTheAppToComeToTheFrontAgain() =
    runTest {
      val tape = tapeOf("a", "b", ready = false)
      val first = tape.parts.first().id
      val interrupting = AlwaysInterrupted(prepare, setOf(first))
      foreground.arrive()

      val queue = queue(interrupting)

      assertEquals(listOf(first, first), interrupting.tries)
      assertTrue(queue.parts.value.all { it.progress == PrepareProgress.Stopped })
      repository.markPlayed(tape.id)
      runCurrent()
      assertEquals(2, interrupting.tries.size)

      foreground.leave()
      foreground.arrive()
      runCurrent()

      assertEquals(4, interrupting.tries.size)
    }

  @Test
  fun arrive_rightAfterLeavingBeforeTheQueueLooked_takesUpWhatTheCancelStopped() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      foreground.arrive()
      runCurrent()
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertTrue(queue.parts.value.all { it.progress == PrepareProgress.Stopped })

      foreground.leave()
      foreground.arrive()
      runCurrent()

      assertEquals(
        tape.parts.map { it.id },
        queue.parts.value
          .filter { it.progress.inFlight }
          .map { it.part },
      )
    }

  @Test
  fun stop_whileThePassOverTheShelfIsUnderWay_stillTakesUpAReadyVideoThatWaitsForItsCopy() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val one = tapeOf("a", "b")
      val other = tapeOf("y", "z")
      val all = (one.parts + other.parts).map { it.id }
      gated.gated += all
      foreground.arrive()
      val queue = queue(gated)
      assertEquals(
        all.toSet(),
        queue.parts.value
          .map { it.part }
          .toSet(),
      )
      val ahead = repository.tapes.first().first()
      access.hold = CompletableDeferred()
      repository.addParts(ahead.id, listOf(NewPart(file("n"), Length, recordedAt = null)))
      runCurrent()

      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      access.hold?.complete(Unit)
      runCurrent()

      val queued =
        queue.parts.value
          .filter { it.progress.inFlight }
          .map { it.part }
      assertTrue(all.all { it in queued }, "queued again: $queued")
    }

  @Test
  fun add_withAVideoOfTheTapeThatIsNotReadyAndCannotBeFetched_keepsItsFailureToBeSeen() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      var fails = false
      val gatedThenFailing =
        object : PrepareVideo {
          override fun prepare(
            tape: TapeId,
            part: TapePart,
            rule: CopyRule,
            cover: BackgroundCover?,
          ): Flow<PrepareProgress> = (if (fails) prepare else gated).prepare(tape, part, rule, cover)
        }
      val tape = tapeOf("a", ready = false)
      val held = tape.parts.single().id
      gated.gated += held
      val queue = queue(gatedThenFailing)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertEquals(PrepareProgress.Stopped, queue.progressOf(held))
      fails = true
      downloads.pending[file("a")] = PendingVideo(Length)
      prepare.script[held] = listOf(PrepareProgress.Downloading(0f), PrepareProgress.Failed(MediaError.Unreadable))

      queue.add(tape.id) {
        repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
        tape.id
      }
      runCurrent()

      assertEquals(2, current(tape.id).parts.size)
      assertEquals(PrepareProgress.Failed(MediaError.Unreadable), queue.progressOf(held))
      assertEquals(1, prepare.requests.count { it.part.id == held })
    }

  @Test
  fun cancel_throughTheCoverOnAdoptedWork_saysEachVideoWasStoppedAndCountsNoneReady() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b")
      gated.gated += tape.parts.map { it.id }
      foreground.arrive()
      val queue = queue(gated)

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(
        tape.parts.map { it.id to PrepareProgress.Stopped },
        queue.parts.value.map { it.part to it.progress },
      )
      assertTrue(queue.parts.value.all { it.tape == tape.id })
      assertEquals(tape.parts.map { it.id }.toSet(), queue.parts.value.unmadeOn(tape.id))
      assertEquals(1, gated.ran.count { it == tape.parts.first().id })
    }

  @Test
  fun copyFor_aVideoTheCancelStopped_makesItsCopyAndLeavesTheOthersStopped() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = { store(it.video) })
      val tape = tapeOf("a", "b", ready = false)
      val (asked, other) = tape.parts.map { it.id }
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      gated.gate.complete(Unit)

      val outcome = queue.copyFor(tape.id, tape.parts.first())
      runCurrent()

      assertIs<CopyOutcome.Prepared>(outcome)
      assertEquals(null, queue.progressOf(asked))
      assertEquals(PrepareProgress.Stopped, queue.progressOf(other))
    }

  @Test
  fun dismiss_aVideoTheCancelStopped_takesItUpAndLeavesTheOthersStopped() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      val (asked, other) = tape.parts.map { it.id }
      gated.gated += tape.parts.map { it.id }
      foreground.arrive()
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      queue.dismiss(asked)
      runCurrent()

      assertEquals(true, queue.progressOf(asked)?.inFlight)
      assertEquals(PrepareProgress.Stopped, queue.progressOf(other))
    }

  @Test
  fun remove_aTapeWhoseVideosTheCancelStopped_dropsThemFromTheQueue() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      repository.remove(tape.id)
      runCurrent()

      assertTrue(queue.parts.value.isEmpty())
    }
}
