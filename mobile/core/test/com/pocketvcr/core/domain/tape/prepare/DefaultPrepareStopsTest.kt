package com.pocketvcr.core.domain.tape.prepare

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.prepare.BatchEnding
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.platform.video.PendingVideo
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val Length = 1.minutes

class DefaultPrepareStopsTest : PreparePartsTestBase() {
  @Test
  fun add_aCopyThatEndsInterrupted_endsTheBatchAsAStopAndTakesNothingOff() =
    runTest {
      val queue = queue()
      val seen = results(queue)
      val tape = tapeOf("a")
      prepare.script[PartId("part-1")] = listOf(PrepareProgress.Failed(MediaError.Interrupted))

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(3, current(tape.id).parts.size)
      assertEquals(BatchEnding.Stopped, seen.single().ending)
      assertTrue(seen.single().failed.isEmpty())
      assertTrue(queue.parts.value.isEmpty())
      assertTrue(repository.discardedParts.isEmpty())
      assertEquals(2, prepare.requests.size)
    }

  @Test
  fun add_theFirstVideoOfANewTapeEndsInterrupted_keepsTheTape() =
    runTest {
      val queue = queue()
      prepare.script[PartId("part-0")] = listOf(PrepareProgress.Failed(MediaError.Interrupted))

      val made =
        queue.add(null) {
          val tape = repository.addVideo(file("a"), Length)
          repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
          tape.id
        }
      runCurrent()

      assertNotNull(made)
      assertEquals(
        2,
        repository.current
          .single()
          .parts.size,
      )
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun add_aPartThatWasReadyAndNeedsACopyNow_staysReadyWhenItsCopyIsStopped() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += tape.parts.single().id

      queue.addTo(tape.id, "b")
      runCurrent()
      assertTrue(current(tape.id).parts.first().ready)
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()

      assertTrue(current(tape.id).parts.first().ready)
      assertEquals(2, current(tape.id).parts.size)
    }

  @Test
  fun arrive_afterASystemStop_takesUpThePartsThatWereStopped() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += tape.parts.single().id
      queue.addTo(tape.id, "b")
      runCurrent()
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      assertTrue(queue.parts.value.isEmpty())
      gated.gate.complete(Unit)

      foreground.arrive()
      runCurrent()

      assertTrue(current(tape.id).parts.all { it.ready })
      assertEquals(2, gated.ran.count { it == tape.parts.single().id })
      assertEquals(1, gated.ran.count { it == current(tape.id).parts[1].id })
    }

  @Test
  fun arrive_afterAnInterruptedCopy_takesItUpAgain() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a", "b")
      store(file("a"))
      store(file("b"))
      prepare.script[PartId("part-2")] = listOf(PrepareProgress.Failed(MediaError.Interrupted))
      queue.addTo(tape.id, "c")
      runCurrent()
      assertFalse(current(tape.id).parts[2].ready)
      assertEquals(3, current(tape.id).parts.size)
      prepare.script.clear()

      foreground.arrive()
      runCurrent()

      assertEquals(List(2) { PartId("part-2") }, prepare.requests.map { it.part.id })
    }

  @Test
  fun shelfChange_afterASystemStop_doesNotTakeThePartsUpBeforeTheAppIsInFront() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += tape.parts.single().id
      queue.addTo(tape.id, "b")
      runCurrent()
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      val ranBefore = gated.ran.size

      repository.markPlayed(tape.id)
      runCurrent()

      assertEquals(ranBefore, gated.ran.size)
    }

  @Test
  fun add_toATapeWhoseOnlyVideoIsGone_leavesItOutAndAddsTheOthers() =
    runTest {
      val queue = queue()
      val seen = results(queue)
      val tape = tapeOf("a")
      access.gone = setOf(file("a"))

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(3, current(tape.id).parts.size)
      assertEquals(listOf(PartId("part-1"), PartId("part-2")), prepare.requests.map { it.part.id })
      assertTrue(seen.single().failed.isEmpty())
      assertEquals(BatchEnding.Finished, seen.single().ending)
    }

  @Test
  fun add_toATapeWhoseOnlyVideoCannotBeFetched_leavesItOnTheTapeAndAddsTheOthers() =
    runTest {
      val queue = queue()
      val seen = results(queue)
      val tape = tapeOf("a")
      val held = tape.parts.single().id
      downloads.pending[file("a")] = PendingVideo(Length)
      prepare.script[held] = listOf(PrepareProgress.Downloading(0f), PrepareProgress.Failed(MediaError.Unreadable))

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(3, current(tape.id).parts.size)
      assertTrue(seen.single().failed.isEmpty())
      assertEquals(listOf(PartId("part-1"), PartId("part-2")), seen.single().ready)
      assertTrue(queue.parts.value.isEmpty())
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun add_aHeldVideoThatIsOnTheDeviceAndFails_stillRevertsTheAdd() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      prepare.script[tape.parts.single().id] = listOf(PrepareProgress.Failed(MediaError.Unreadable))

      queue.addTo(tape.id, "b")
      runCurrent()

      assertEquals(listOf(tape.parts.single().id), current(tape.id).parts.map { it.id })
    }

  @Test
  fun adopt_aVideoThatIsGone_isNotQueued() =
    runTest {
      val tape = tapeOf("a", "b")
      repository.setReady(tape.id, tape.parts[1].id, false)
      access.gone = setOf(file("b"))

      val queue = queue()

      assertTrue(queue.parts.value.none { it.part == tape.parts[1].id })
      assertTrue(prepare.requests.none { it.part.id == tape.parts[1].id })
    }

  @Test
  fun fail_theFirstVideoOfANewTape_takesItsDateAndFrameFromTheFirstThatStays() =
    runTest {
      val queue = queue()
      val firstDay = Instant.fromEpochMilliseconds(1_000_000)
      val secondDay = Instant.fromEpochMilliseconds(2_000_000)
      prepare.script[PartId("part-0")] = listOf(PrepareProgress.Failed(MediaError.Unreadable))

      queue.add(null) {
        val tape =
          repository.addVideo(file("a"), Length, firstDay, PictureRatio(1920, 1080), displaySize = IntSize(1920, 1080))
        repository.addParts(tape.id, listOf(NewPart(file("b"), Length, secondDay, IntSize(1080, 1920))))
        tape.id
      }
      runCurrent()

      val tape = repository.current.single()
      assertEquals(listOf(file("b")), tape.parts.map { it.video })
      assertEquals(secondDay, tape.recordedAt)
      assertEquals(PictureRatio(1080, 1920), tape.frame)
      assertFalse(tape.frameProvisional)
      assertEquals(listOf(tape.id), labels.updated)
    }

  @Test
  fun fail_aLaterVideoOfANewTape_leavesItsDateAndFrame() =
    runTest {
      val queue = queue()
      val firstDay = Instant.fromEpochMilliseconds(1_000_000)
      prepare.script[PartId("part-1")] = listOf(PrepareProgress.Failed(MediaError.Unreadable))

      queue.add(null) {
        val tape =
          repository.addVideo(file("a"), Length, firstDay, PictureRatio(1920, 1080), displaySize = IntSize(1920, 1080))
        repository.addParts(tape.id, listOf(NewPart(file("b"), Length, null, IntSize(1080, 1920))))
        tape.id
      }
      runCurrent()

      val tape = repository.current.single()
      assertEquals(firstDay, tape.recordedAt)
      assertEquals(PictureRatio(1920, 1080), tape.frame)
      assertTrue(labels.updated.isEmpty())
    }

  @Test
  fun copyFor_underTheAskersCover_opensNoCoverOfTheQueues() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = { store(it.video) })
      val queue = queue(gated)
      val tape = tapeOf("a")

      val outcome = queue.copyFor(tape.id, tape.parts.single(), CopyCover.Askers)

      assertIs<CopyOutcome.Prepared>(outcome)
      assertTrue(background.events.isEmpty())
    }

  @Test
  fun copyFor_underTheAskersCover_isNotStoppedByTheQueuesCancel() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = { store(it.video) })
      val queue = queue(gated)
      val one = tapeOf("a")
      val other = tapeOf("z")
      gated.gated += listOf(one.parts.single().id, other.parts.single().id)
      val exporting = backgroundScope.async { queue.copyFor(one.id, one.parts.single(), CopyCover.Askers) }
      runCurrent()
      queue.addTo(other.id, "y")
      runCurrent()

      assertEquals(BackgroundJob.Prepare, background.job)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertFalse(exporting.isCompleted)
      gated.gate.complete(Unit)
      runCurrent()

      assertIs<CopyOutcome.Prepared>(exporting.await())
    }
}
