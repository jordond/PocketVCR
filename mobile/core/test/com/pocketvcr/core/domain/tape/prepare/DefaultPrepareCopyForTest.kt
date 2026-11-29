package com.pocketvcr.core.domain.tape.prepare

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

class DefaultPrepareCopyForTest : PreparePartsTestBase() {
  private fun store(part: TapePart) = store(part.video)

  private fun prepared(part: TapePart) = CopyOutcome.Prepared(copies.copyOf(part.video), IntSize(1280, 720), Length)

  @Test
  fun copyFor_aSmallWholeVideo_isCopiedAnywayAndGivesTheCheckedCopyWithNoEntryKept() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val part = tape.parts.single()
      prepare.onPrepared = ::store
      val steps = mutableListOf<PrepareProgress>()

      assertEquals(prepared(part), queue.copyFor(tape.id, part) { steps += it })

      assertEquals(PrepareProgress.Waiting, steps.first())
      assertEquals(listOf(CopyRule.Always), prepare.requests.map { it.rule })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun copyFor_whoseCopyFails_saysWhy() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val part = tape.parts.single()
      prepare.script[part.id] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      assertEquals(CopyOutcome.Failed(MediaError.NoSpace), queue.copyFor(tape.id, part))
      assertTrue(current(tape.id).parts.single().ready)
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun copyFor_whoseCopyIsReadyButNotThere_failsInsteadOfGivingNothing() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")

      assertEquals(CopyOutcome.Failed(MediaError.Unreadable), queue.copyFor(tape.id, tape.parts.single()))
    }

  @Test
  fun copyFor_aPartAnAddIsPreparing_waitsForThatCopyAndTakesItWithoutASecondOne() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = ::store)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += listOf(PartId("part-1"))
      queue.addTo(tape.id, "b")
      runCurrent()
      val part = current(tape.id).parts.first { it.id == PartId("part-1") }
      var outcome: CopyOutcome? = null
      val steps = mutableListOf<PrepareProgress>()
      backgroundScope.launch { outcome = queue.copyFor(tape.id, part) { steps += it } }
      runCurrent()
      assertEquals(null, outcome)

      gated.gate.complete(Unit)
      runCurrent()

      assertEquals(prepared(part), outcome)
      assertEquals(1, gated.ran.count { it == part.id })
      assertTrue(steps.isNotEmpty())
    }

  @Test
  fun copyFor_aQueuedPartThatEndedReadyWithNoCopy_makesItAnyway() =
    runTest {
      val gated =
        GatedPrepareVideo(repository) { if (gatedRuns(it) >= 2) store(it) }
      gatedHolder = gated
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += listOf(part.id)
      queue.addTo(tape.id, "b")
      runCurrent()
      var outcome: CopyOutcome? = null
      val steps = mutableListOf<PrepareProgress>()
      backgroundScope.launch { outcome = queue.copyFor(tape.id, part) { steps += it } }
      runCurrent()

      gated.gate.complete(Unit)
      runCurrent()

      assertEquals(prepared(part), outcome)
      assertEquals(2, gated.ran.count { it == part.id })
      assertEquals(1, steps.count { it == PrepareProgress.Waiting })
    }

  private var gatedHolder: GatedPrepareVideo? = null

  private fun gatedRuns(part: TapePart) = gatedHolder?.ran?.count { it == part.id } ?: 0

  @Test
  fun copyFor_twoAtOnceForOnePart_makeItOnceAndBothHearItsProgress() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = ::store)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += listOf(part.id)
      val outcomes = mutableListOf<CopyOutcome>()
      val first = mutableListOf<PrepareProgress>()
      val second = mutableListOf<PrepareProgress>()
      backgroundScope.launch { outcomes += queue.copyFor(tape.id, part) { first += it } }
      runCurrent()
      backgroundScope.launch { outcomes += queue.copyFor(tape.id, part) { second += it } }
      runCurrent()

      gated.gate.complete(Unit)
      runCurrent()

      assertEquals(listOf<CopyOutcome>(prepared(part), prepared(part)), outcomes)
      assertEquals(1, gated.ran.size)
      assertContains(first, PrepareProgress.Copying(0.5f))
      assertContains(second, PrepareProgress.Copying(0.5f))
      assertEquals(PrepareProgress.Waiting, second.first())
    }

  @Test
  fun copyFor_whenTheLastAskerLeaves_stopsTheCopyAndWhenOneOfTwoLeavesGoesOn() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = ::store)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += listOf(part.id)
      val one = launch { queue.copyFor(tape.id, part) }
      val two = launch { queue.copyFor(tape.id, part) }
      runCurrent()

      one.cancel()
      runCurrent()
      assertTrue(gated.stopped.isEmpty(), "one asker is still waiting")
      two.cancel()
      runCurrent()

      assertEquals(listOf(part.id), gated.stopped)
      assertEquals(1, gated.mostAtOnce)
    }

  @Test
  fun copyFor_askedAgainAfterTheFirstAskerGaveUp_makesItAndIsNotRefused() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = ::store)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += listOf(part.id)
      val first = launch { queue.copyFor(tape.id, part) }
      runCurrent()
      first.cancel()
      runCurrent()
      var outcome: CopyOutcome? = null
      backgroundScope.launch { outcome = queue.copyFor(tape.id, part) }
      runCurrent()

      gated.gate.complete(Unit)
      runCurrent()

      assertEquals(prepared(part), outcome)
      assertEquals(1, gated.mostAtOnce)
    }

  @Test
  fun copyFor_aSecondAskerInTheSameTickAsTheLastLeaving_makesItsOwnCopyAndIsNotInterrupted() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = ::store)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += listOf(part.id)
      val first = launch { queue.copyFor(tape.id, part) }
      runCurrent()
      var outcome: CopyOutcome? = null

      first.cancel()
      backgroundScope.launch { outcome = queue.copyFor(tape.id, part) }
      runCurrent()
      gated.gate.complete(Unit)
      runCurrent()

      assertEquals(prepared(part), outcome)
      assertEquals(1, gated.mostAtOnce)
    }

  @Test
  fun batch_listenedToAfterItsLastAskerLeft_cannotBeJoined() {
    val batch =
      RunningBatch(PrepareBatch(1), TapeId("tape"), BatchIntent.Copy, false, emptyList(), emptyList(), emptyList())
    val asker: (PrepareProgress) -> Unit = {}
    val later: (PrepareProgress) -> Unit = {}

    assertTrue(batch.listen(asker, CopyCover.Queue))
    assertEquals(UnlistenOutcome.Nobody, batch.unlisten(asker))

    assertEquals(false, batch.listen(later, CopyCover.Queue))
  }

  @Test
  fun batch_madeUnderAnAskersCover_comesUnderTheQueuesWhenTheLastAskerThatHoldsOneLeaves() {
    val batch =
      RunningBatch(
        PrepareBatch(1),
        TapeId("tape"),
        BatchIntent.Copy,
        false,
        emptyList(),
        emptyList(),
        emptyList(),
        cover = CopyCover.Askers,
      )
    val export: (PrepareProgress) -> Unit = {}
    val other: (PrepareProgress) -> Unit = {}
    val trim: (PrepareProgress) -> Unit = {}
    batch.listen(export, CopyCover.Askers)
    batch.listen(other, CopyCover.Askers)
    batch.listen(trim, CopyCover.Queue)

    assertEquals(UnlistenOutcome.Others, batch.unlisten(export))
    assertEquals(CopyCover.Askers, batch.cover)
    assertEquals(UnlistenOutcome.ToTheQueue, batch.unlisten(other))

    assertEquals(CopyCover.Queue, batch.cover)
    assertTrue(batch.cameUnderTheQueue.isCompleted)
    assertEquals(UnlistenOutcome.Nobody, batch.unlisten(trim))
  }

  @Test
  fun batch_listenedToAfterItHeardAStep_tellsTheLateListenerTheLatestAtOnce() {
    val batch =
      RunningBatch(PrepareBatch(1), TapeId("tape"), BatchIntent.Copy, false, emptyList(), emptyList(), emptyList())
    val late = mutableListOf<PrepareProgress>()

    batch.heard(PrepareProgress.Copying(0.2f))
    batch.heard(PrepareProgress.Copying(0.6f))
    batch.listen({ late += it }, CopyCover.Queue)
    batch.heard(PrepareProgress.Ready)

    assertEquals(listOf(PrepareProgress.Copying(0.6f), PrepareProgress.Ready), late)
  }

  @Test
  fun copyFor_aCopyAlreadyHeld_isGivenAtOnceBehindNothing() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      store(part)
      gated.gated += listOf(part.id)
      val steps = mutableListOf<PrepareProgress>()

      assertEquals(prepared(part), queue.copyFor(tape.id, part) { steps += it })

      assertTrue(gated.ran.isEmpty())
      assertEquals(emptyList(), steps)
    }

  @Test
  fun copyFor_whileTheHeldCopyIsBeingProbed_hasToldTheAskerNothingAndGivesTheCopy() =
    runTest {
      val probing = CompletableDeferred<Unit>()
      val held = HeldCopy(VideoRef.File("copy.mp4"), IntSize(1280, 720), Length)
      val copies =
        PrepareCopies(
          queue = MutableStateFlow(emptyList()),
          held = {
            probing.await()
            held
          },
          start = { _, _, _, _ -> null },
          stop = {},
          toTheQueue = {},
        )
      val part = tapeOf("a").parts.single()
      val steps = mutableListOf<PrepareProgress>()
      var outcome: CopyOutcome? = null
      backgroundScope.launch { outcome = copies.copyFor(TapeId("tape"), part, CopyCover.Queue) { steps += it } }
      runCurrent()

      assertEquals(null, outcome)
      assertEquals(emptyList(), steps)
      probing.complete(Unit)
      runCurrent()

      assertEquals(CopyOutcome.Prepared(held.file, held.size, held.length), outcome)
      assertEquals(emptyList(), steps)
    }

  @Test
  fun copyFor_aMissedCopy_isToldWaitingBeforeTheMakingSuspends() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = ::store)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += listOf(part.id)
      val steps = mutableListOf<PrepareProgress>()
      backgroundScope.launch { queue.copyFor(tape.id, part) { steps += it } }
      runCurrent()

      assertEquals(listOf(PrepareProgress.Waiting, PrepareProgress.Copying(0.5f)), steps)
      gated.gate.complete(Unit)
      runCurrent()
    }

  @Test
  fun copyFor_aBatchThatSaysWaitingFirst_isForwardedAfterTheAskersOwn() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = ::store, waitsFirst = true)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      val steps = mutableListOf<PrepareProgress>()

      queue.copyFor(tape.id, part) { steps += it }

      assertEquals(
        listOf(
          PrepareProgress.Waiting,
          PrepareProgress.Waiting,
          PrepareProgress.Copying(0.5f),
          PrepareProgress.Ready,
        ),
        steps,
      )
    }

  @Test
  fun copyFor_aQueuedCopyThatVanishesAfterProgress_neverHearsWaitingAfterIt() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += listOf(part.id)
      queue.addTo(tape.id, "b")
      runCurrent()
      val steps = mutableListOf<PrepareProgress>()
      backgroundScope.launch { queue.copyFor(tape.id, part) { steps += it } }
      runCurrent()

      queue.dismiss(part.id)
      runCurrent()

      val heardCopying = steps.indexOf(PrepareProgress.Copying(0.5f))
      assertTrue(heardCopying >= 0, "the queue's step is forwarded: $steps")
      assertTrue(PrepareProgress.Waiting !in steps.drop(heardCopying), "Waiting after real progress: $steps")
    }
}
