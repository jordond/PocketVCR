package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.CopyCover
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.FakePrepareVideo
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareVideo
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.HeldCopy
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

private fun file(name: String): VideoRef = VideoRef.File("$name.mp4")

/** `copyFor` against the real queue: the copy given, joined, shared and stopped. */
class DefaultPrepareCopyForTest {
  private val repository = FakeTapeRepository()
  private val prepare = FakePrepareVideo()
  private val copies = FakeTapeCopies()
  private val info = VideoInfo(Length, IntSize(1920, 1080), frameRate = 30f)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val background = FakeExportBackground()

  private suspend fun tapeOf(vararg names: String): Tape {
    val tape = repository.addVideo(file(names.first()), Length)
    repository.addParts(tape.id, names.drop(1).map { NewPart(file(it), Length, recordedAt = null) })
    current(tape.id).parts.forEach { repository.setReady(tape.id, it.id, true) }
    return current(tape.id)
  }

  private fun current(id: TapeId): Tape = repository.current.single { it.id == id }

  private fun TestScope.queue(with: PrepareVideo = prepare) =
    queueOf(with, repository, copies, prober, background, backgroundScope).also { runCurrent() }

  private suspend fun DefaultPrepareParts.addTo(
    tape: TapeId,
    vararg names: String,
  ): PrepareBatch? =
    add(tape) {
      repository.addParts(tape, names.map { NewPart(file(it), Length, recordedAt = null) })
      tape
    }

  /** A copy as the queue would have stored it. */
  private fun store(part: TapePart) {
    copies.store(part.video, info)
    prober.outcomes[copies.copyOf(part.video)] = ProbeOutcome.Playable(info.copy(displaySize = IntSize(1280, 720)))
  }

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
      val gated = Gated(repository, onDone = ::store)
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
        Gated(repository) { if (gatedRuns(it) >= 2) store(it) }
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

  private var gatedHolder: Gated? = null

  private fun gatedRuns(part: TapePart) = gatedHolder?.ran?.count { it == part.id } ?: 0

  @Test
  fun copyFor_twoAtOnceForOnePart_makeItOnceAndBothHearItsProgress() =
    runTest {
      val gated = Gated(repository, onDone = ::store)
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
      assertTrue(PrepareProgress.Copying(0.5f) in first)
      assertTrue(PrepareProgress.Copying(0.5f) in second)
      assertEquals(PrepareProgress.Waiting, second.first())
    }

  @Test
  fun copyFor_whenTheLastAskerLeaves_stopsTheCopyAndWhenOneOfTwoLeavesGoesOn() =
    runTest {
      val gated = Gated(repository, onDone = ::store)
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
      val gated = Gated(repository, onDone = ::store)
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
      val gated = Gated(repository, onDone = ::store)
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
    val batch = Batch(PrepareBatch(1), TapeId("tape"), Intent.Copy, false, emptyList(), emptyList(), emptyList())
    val asker: (PrepareProgress) -> Unit = {}
    val later: (PrepareProgress) -> Unit = {}

    assertTrue(batch.listen(asker, CopyCover.Queue))
    assertEquals(Left.Nobody, batch.unlisten(asker))

    assertEquals(false, batch.listen(later, CopyCover.Queue))
  }

  @Test
  fun batch_madeUnderAnAskersCover_comesUnderTheQueuesWhenTheLastAskerThatHoldsOneLeaves() {
    val batch =
      Batch(
        PrepareBatch(1),
        TapeId("tape"),
        Intent.Copy,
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

    assertEquals(Left.Others, batch.unlisten(export))
    assertEquals(CopyCover.Askers, batch.cover)
    assertEquals(Left.ToTheQueue, batch.unlisten(other))

    assertEquals(CopyCover.Queue, batch.cover)
    assertTrue(batch.cameUnderTheQueue.isCompleted)
    assertEquals(Left.Nobody, batch.unlisten(trim))
  }

  @Test
  fun batch_listenedToAfterItHeardAStep_tellsTheLateListenerTheLatestAtOnce() {
    val batch = Batch(PrepareBatch(1), TapeId("tape"), Intent.Copy, false, emptyList(), emptyList(), emptyList())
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
      val gated = Gated(repository)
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
      val gated = Gated(repository, onDone = ::store)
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
      val gated = Gated(repository, onDone = ::store, waitsFirst = true)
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
      val gated = Gated(repository)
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
