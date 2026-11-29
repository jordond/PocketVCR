package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.prepare.BatchEnding
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.unmadeOn
import com.pocketvcr.core.platform.background.FakeBackgroundCovers.Event.Begin
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

class DefaultPrepareCoverCancelTest : PreparePartsTestBase() {
  private val gated = GatedPrepareVideo(repository)

  // Ready and copied, so an add makes only what it brings.
  private suspend fun copiedTapeOf(vararg names: String): Tape {
    val tape = repository.addVideo(file(names.first()), Length)
    repository.addParts(tape.id, names.drop(1).map { NewPart(file(it), Length, recordedAt = null) })
    current(tape.id).parts.forEach {
      repository.setReady(tape.id, it.id, true)
      copies.store(it.video, info)
    }
    return current(tape.id)
  }

  // Holds the copies, as long videos' are held.
  private suspend fun TestScope.addHeld(
    queue: DefaultPrepareParts,
    tape: TapeId,
    vararg names: String,
  ): Pair<PrepareBatch, List<PartId>> {
    val had = current(tape).parts.map { it.id }.toSet()
    val batch =
      queue.add(tape) {
        repository.addParts(tape, names.map { NewPart(file(it), Length, recordedAt = null) })
        val added = current(tape).parts.map { it.id } - had
        gated.gated += added
        tape
      }!!
    runCurrent()
    return batch to current(tape).parts.map { it.id } - had
  }

  @Test
  fun coverCancel_onAnAddToATape_keepsTheAddedVideosStoppedAndTheOthersReady() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a", "b", "c")
      val (batch, added) = addHeld(queue, tape.id, "d", "e")

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(tape.parts.map { it.id } + added, current(tape.id).parts.map { it.id })
      assertEquals(added.map { it to PrepareProgress.Stopped }, queue.parts.value.map { it.part to it.progress })
      assertEquals(added.toSet(), queue.parts.value.unmadeOn(tape.id))
      val result = results(queue).single { it.batch == batch }
      assertEquals(BatchEnding.Stopped, result.ending)
      assertTrue(result.failed.isEmpty())
    }

  @Test
  fun cancel_ofABatchTheCoversCancelAlreadyEnded_undoesNothingAndIsNotCountedAgainstALaterBatch() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (batch, added) = addHeld(queue, tape.id, "b", "c")
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      queue.cancel(batch)
      runCurrent()

      assertEquals(tape.parts.map { it.id } + added, current(tape.id).parts.map { it.id })
      assertEquals(BatchEnding.Stopped, results(queue).single { it.batch == batch }.ending)
    }

  @Test
  fun cancel_ofTheBatch_saysInItsResultThatTheAddWasUndone() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (batch, _) = addHeld(queue, tape.id, "b", "c")

      queue.cancel(batch)
      runCurrent()

      val result = results(queue).single { it.batch == batch }
      assertEquals(BatchEnding.Undone, result.ending)
    }

  @Test
  fun copyFor_underTheQueuesCoverWaitingOnAnAddedVideoTheCoversCancelStops_leavesInterruptedAndStartsNoCopy() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (_, added) = addHeld(queue, tape.id, "b")
      val part = current(tape.id).parts.single { it.id == added.single() }
      val asked = async { queue.copyFor(tape.id, part) }
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(CopyOutcome.Failed(MediaError.Interrupted), asked.await())
      assertEquals(1, gated.ran.count { it == part.id })
      assertEquals(1, background.events.count { it is Begin })
      assertEquals(listOf(part.id to PrepareProgress.Stopped), queue.parts.value.map { it.part to it.progress })
    }

  @Test
  fun copyFor_underTheAskersCoverWaitingOnAnAddedVideoTheCoversCancelStops_makesItsOwnCopy() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (_, added) = addHeld(queue, tape.id, "b")
      val part = current(tape.id).parts.single { it.id == added.single() }
      val asked = async { queue.copyFor(tape.id, part, CopyCover.Askers) }
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(2, gated.ran.count { it == part.id })
      assertFalse(asked.isCompleted)
      asked.cancel()
    }

  @Test
  fun copyFor_aVideoThatIsStoppedAlreadyWhenItIsAskedFor_isGivenItsCopy() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (_, added) = addHeld(queue, tape.id, "b")
      val part = current(tape.id).parts.single { it.id == added.single() }
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      val asked = async { queue.copyFor(tape.id, part) }
      runCurrent()

      assertEquals(2, gated.ran.count { it == part.id })
      asked.cancel()
    }

  @Test
  fun coverCancel_onAnAddThatMadeTheTape_keepsTheTapeWithEveryVideoStopped() =
    runTest {
      val queue = queue(gated)
      gated.gated += listOf(PartId("part-0"), PartId("part-1"), PartId("part-2"))
      queue.add(null) {
        val made = repository.addVideo(file("a"), Length)
        repository.addParts(made.id, listOf("b", "c").map { NewPart(file(it), Length, recordedAt = null) })
        made.id
      }
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      val tape = repository.current.single()
      assertEquals(3, tape.parts.size)
      assertEquals(
        tape.parts.map { it.id to PrepareProgress.Stopped },
        queue.parts.value.map { it.part to it.progress },
      )
    }

  @Test
  fun retry_ofAnAddedVideoTheCoversCancelStopped_makesItReadyAndNeverTakesItOff() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (_, added) = addHeld(queue, tape.id, "b", "c")
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      gated.gated.clear()

      queue.retry(added.first())
      runCurrent()

      assertTrue(current(tape.id).parts.single { it.id == added.first() }.ready)
      assertEquals(listOf(added.last() to PrepareProgress.Stopped), queue.parts.value.map { it.part to it.progress })
      assertEquals(3, current(tape.id).parts.size)
    }

  @Test
  fun add_toATapeWhoseAddedVideosTheCoversCancelStopped_takesThemUpWithTheNewOnes() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      addHeld(queue, tape.id, "b", "c")
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      gated.gated.clear()

      queue.add(tape.id) {
        repository.addParts(tape.id, listOf(NewPart(file("d"), Length, recordedAt = null)))
        tape.id
      }
      runCurrent()

      assertEquals(4, current(tape.id).parts.size)
      assertTrue(current(tape.id).parts.all { it.ready })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun cancel_ofTheBatchBeforeTheCoversCancel_stillPutsTheTapeBack() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (batch, _) = addHeld(queue, tape.id, "b", "c")

      queue.cancel(batch)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(tape.parts.map { it.id }, current(tape.id).parts.map { it.id })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun cancel_ofTheBatchAfterTheCoversCancelFellFirst_stillPutsTheTapeBack() =
    runTest {
      val queue = queue(gated)
      val tape = copiedTapeOf("a")
      val (batch, _) = addHeld(queue, tape.id, "b", "c")

      background.cancel?.invoke(StoppedBy.User)
      queue.cancel(batch)
      runCurrent()

      assertEquals(tape.parts.map { it.id }, current(tape.id).parts.map { it.id })
      assertTrue(queue.parts.value.isEmpty())
    }
}
