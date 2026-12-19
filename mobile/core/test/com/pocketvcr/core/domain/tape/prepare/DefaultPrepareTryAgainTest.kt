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
import com.pocketvcr.core.platform.background.BackgroundCover
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

// Ends with [reason] each time one of [failing] is prepared. Interrupted is what a stop that repeats ends with.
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
 * A held video says so with an entry, whoever stopped it, and "Try again" takes it up.
 */
class DefaultPrepareTryAgainTest : PreparePartsTestBase() {
  private fun DefaultPrepareParts.progressOf(part: PartId): PrepareProgress? =
    parts.value.firstOrNull { it.part == part }?.progress

  private fun DefaultPrepareParts.inFlight(): List<PartId> = parts.value.filter { it.progress.inFlight }.map { it.part }

  @Test
  fun retry_aVideoTheCancelStopped_takesItUpAndLeavesTheOthersStopped() =
    runTest {
      val gated = GatedPrepareVideo(repository)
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
  fun abandon_aVideoBeingMadeReady_stopsItAndLeavesItUnready() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      val (wrong, other) = tape.parts.map { it.id }
      gated.gated += wrong
      foreground.arrive()
      val queue = queue(gated)
      assertEquals(listOf(wrong), gated.ran)

      queue.abandon(wrong)

      assertEquals(listOf(wrong), gated.stopped)
      assertEquals(null, queue.progressOf(wrong))
      runCurrent()
      assertTrue(other in gated.ran)
    }

  @Test
  fun retry_whileBehind_takesTheVideoUpAllTheSame() =
    runTest {
      val gated = GatedPrepareVideo(repository)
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
      val failing =
        Failing(GatedPrepareVideo(repository, onDone = { store(it.video) }), mutableSetOf(), MediaError.NoSpace)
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
      val queue = queue(Failing(GatedPrepareVideo(repository), mutableSetOf(kept), MediaError.NoSpace))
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
      val gated = GatedPrepareVideo(repository)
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
      val making = GatedPrepareVideo(repository)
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
      val gated = GatedPrepareVideo(repository)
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
      val gated = GatedPrepareVideo(repository)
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
      val gated = GatedPrepareVideo(repository)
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
      val gated = GatedPrepareVideo(repository)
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
      val gated = GatedPrepareVideo(repository)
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
