package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.CopyCover
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareResult
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.domain.tape.unmadeOn
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.background.StoppedBy
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

private fun file(name: String): VideoRef = VideoRef.File("$name.mp4")

/**
 * The cover's Cancel takes nothing off a tape: the videos of a live add and a tape it made
 * stay, stopped, until they are taken up. Only the batch's own cancel undoes the add.
 */
class DefaultPrepareCoverCancelTest {
  private val repository = FakeTapeRepository()
  private val copies = FakeTapeCopies()
  private val info = VideoInfo(Length, IntSize(1920, 1080), frameRate = 30f)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val background = FakeExportBackground()
  private val foreground = FakeAppForeground()
  private val gated = Gated(repository)

  /** A tape whose videos are ready and have their copies, so an add makes only what it brings. */
  private suspend fun tapeOf(vararg names: String): Tape {
    val tape = repository.addVideo(file(names.first()), Length)
    repository.addParts(tape.id, names.drop(1).map { NewPart(file(it), Length, recordedAt = null) })
    current(tape.id).parts.forEach {
      repository.setReady(tape.id, it.id, true)
      copies.store(it.video, info)
    }
    return current(tape.id)
  }

  private fun current(id: TapeId): Tape = repository.current.single { it.id == id }

  private fun TestScope.queue() =
    queueOf(gated, repository, copies, prober, background, backgroundScope, foreground = foreground).also {
      runCurrent()
    }

  /** Adds [names] to [tape] and holds their copies, as long videos' are held. */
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

  private fun TestScope.results(queue: DefaultPrepareParts): List<PrepareResult> {
    val seen = mutableListOf<PrepareResult>()
    backgroundScope.launch { queue.results.collect { seen += it } }
    runCurrent()
    return seen
  }

  @Test
  fun coverCancel_onAnAddToATape_keepsTheAddedVideosStoppedAndTheOthersReady() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a", "b", "c")
      val (batch, added) = addHeld(queue, tape.id, "d", "e")

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(tape.parts.map { it.id } + added, current(tape.id).parts.map { it.id })
      assertEquals(added.map { it to PrepareProgress.Stopped }, queue.parts.value.map { it.part to it.progress })
      assertEquals(added.toSet(), queue.parts.value.unmadeOn(tape.id))
      val result = results(queue).single { it.batch == batch }
      assertTrue(result.cancelled)
      assertFalse(result.undone)
      assertTrue(result.failed.isEmpty())
    }

  @Test
  fun cancel_ofABatchTheCoversCancelAlreadyEnded_undoesNothingAndIsNotCountedAgainstALaterBatch() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val (batch, added) = addHeld(queue, tape.id, "b", "c")
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      queue.cancel(batch)
      runCurrent()

      assertEquals(tape.parts.map { it.id } + added, current(tape.id).parts.map { it.id })
      assertFalse(results(queue).single { it.batch == batch }.undone)
    }

  @Test
  fun cancel_ofTheBatch_saysInItsResultThatTheAddWasUndone() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val (batch, _) = addHeld(queue, tape.id, "b", "c")

      queue.cancel(batch)
      runCurrent()

      val result = results(queue).single { it.batch == batch }
      assertTrue(result.cancelled)
      assertTrue(result.undone)
    }

  @Test
  fun copyFor_underTheQueuesCoverWaitingOnAnAddedVideoTheCoversCancelStops_leavesInterruptedAndStartsNoCopy() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val (_, added) = addHeld(queue, tape.id, "b")
      val part = current(tape.id).parts.single { it.id == added.single() }
      val asked = async { queue.copyFor(tape.id, part) }
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(CopyOutcome.Failed(MediaError.Interrupted), asked.await())
      assertEquals(1, gated.ran.count { it == part.id })
      assertEquals(1, background.events.count { it.startsWith("begin") })
      assertEquals(listOf(part.id to PrepareProgress.Stopped), queue.parts.value.map { it.part to it.progress })
    }

  @Test
  fun copyFor_underTheAskersCoverWaitingOnAnAddedVideoTheCoversCancelStops_makesItsOwnCopy() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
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
      val queue = queue()
      val tape = tapeOf("a")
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
      val queue = queue()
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
      val queue = queue()
      val tape = tapeOf("a")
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
      val queue = queue()
      val tape = tapeOf("a")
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
      val queue = queue()
      val tape = tapeOf("a")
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
      val queue = queue()
      val tape = tapeOf("a")
      val (batch, _) = addHeld(queue, tape.id, "b", "c")

      background.cancel?.invoke(StoppedBy.User)
      queue.cancel(batch)
      runCurrent()

      assertEquals(tape.parts.map { it.id }, current(tape.id).parts.map { it.id })
      assertTrue(queue.parts.value.isEmpty())
    }
}
