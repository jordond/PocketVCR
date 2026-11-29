package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class PrepareFailuresTest {
  private val inner = FakeTapeRepository()
  private val removing = CompletableDeferred<Unit>()
  private val discarding = CompletableDeferred<Unit>()
  private val repository =
    object : TapeRepository by inner {
      override suspend fun removePart(
        tape: TapeId,
        part: PartId,
        held: (List<VideoRef>) -> Unit,
      ): RemovedPart? {
        removing.await()
        return inner.removePart(tape, part, held)
      }

      override suspend fun discard(tape: Tape) {
        discarding.await()
        inner.discard(tape)
      }
    }
  private val failures = PrepareFailures(repository, FakeVideoAccess(), FakeVideoDownloads(), FakeTapeLabels())

  @Test
  fun takeOff_cancelledWhileTheVideoComesOff_stillTakesItOff() =
    runTest {
      val tape = inner.addVideo(VideoRef.File("a.mp4"), 10.seconds)
      val before = inner.current.single().parts
      val added = inner.addParts(tape.id, listOf(NewPart(VideoRef.File("b.mp4"), 10.seconds, recordedAt = null)))
      val after = inner.current.single().parts
      val batch =
        RunningBatch(
          PrepareBatch(1),
          tape.id,
          BatchIntent.Add,
          createdTape = false,
          before = before,
          after = after,
          todo = added,
        )
      val failing = launch { failures.takeOff(batch, added.single().id) }
      runCurrent()

      failing.cancel()
      removing.complete(Unit)
      failing.join()

      assertEquals(
        before.map { it.id },
        inner.current
          .single()
          .parts
          .map { it.id },
      )
    }

  @Test
  fun takeOff_ofATapesLastVideo_isCancelledWhileWhatWasKeptForItIsDeleted() =
    runTest {
      val tape = inner.addVideo(VideoRef.File("a.mp4"), 10.seconds)
      val parts = inner.current.single().parts
      val batch =
        RunningBatch(
          PrepareBatch(1),
          tape.id,
          BatchIntent.Add,
          createdTape = true,
          before = emptyList(),
          after = parts,
          todo = parts,
        )
      removing.complete(Unit)
      val failing = launch { failures.takeOff(batch, parts.single().id) }
      runCurrent()

      failing.cancel()
      runCurrent()
      val stopped = failing.isCompleted
      // Let a held delete finish, so that a failure here ends the test rather than hanging it.
      discarding.complete(Unit)

      assertTrue(stopped, "the delete held the cancel")
      assertEquals(emptyList(), inner.current)
    }
}
