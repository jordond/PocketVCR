package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.inFlight
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.FakeBackgroundCovers.Event.Begin
import com.pocketvcr.core.platform.background.FakeBackgroundCovers.Event.End
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.PendingVideo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

// Ends interrupted the first time each of [interrupted] is prepared, as a system stop told late does.
private class InterruptedOnce(
  private val inner: PrepareVideo,
  private val interrupted: MutableSet<PartId>,
) : PrepareVideo {
  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    if (interrupted.remove(part.id)) {
      flow { emit(PrepareProgress.Failed(MediaError.Interrupted)) }
    } else {
      inner.prepare(tape, part, rule, cover)
    }
}

class DefaultPrepareRetriesTest : PreparePartsTestBase() {
  @Test
  fun stop_byTheSystemWhileTheAppIsInFront_takesThePartsUpAgainAtOnce() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      foreground.arrive()
      runCurrent()

      background.cancel?.invoke(StoppedBy.System)
      runCurrent()

      assertEquals(tape.parts.map { it.id }, queue.parts.value.map { it.part })
      gated.gate.complete(Unit)
      runCurrent()
      assertTrue(current(tape.id).parts.all { it.ready })
    }

  @Test
  fun cancel_throughTheCoverOnAdoptedWorkWhileTheAppIsInFront_holdsUntilTheAppNextComesToTheFront() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      foreground.arrive()
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      repository.markPlayed(tape.id)
      runCurrent()
      assertTrue(queue.parts.value.all { it.progress == PrepareProgress.Stopped })
      assertEquals(1, gated.ran.count { it == tape.parts.first().id })
      foreground.leave()
      runCurrent()
      foreground.arrive()
      runCurrent()

      assertEquals(tape.parts.map { it.id }, queue.parts.value.map { it.part })
      assertEquals(2, gated.ran.count { it == tape.parts.first().id })
    }

  @Test
  fun cancel_throughTheCoverOnAdoptedWork_isTakenUpWhenVideosAreAddedToItsTape() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      val other = tapeOf("y", "z", ready = false)
      gated.gated += (tape.parts + other.parts).map { it.id }
      val queue = queue(gated)
      foreground.arrive()
      runCurrent()
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertTrue(queue.parts.value.all { it.progress == PrepareProgress.Stopped })

      queue.addTo(tape.id, "c")
      runCurrent()

      val queued =
        queue.parts.value
          .filter { it.progress.inFlight }
          .map { it.part }
      assertTrue(tape.parts.all { it.id in queued })
      assertTrue(other.parts.none { it.id in queued })
    }

  @Test
  fun cancel_throughTheCoverOnAdoptedWork_leavesTheCopyToBeMadeWhenItIsAskedForByName() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = { store(it.video) })
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      foreground.arrive()
      runCurrent()
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      gated.gate.complete(Unit)

      val outcome = queue.copyFor(tape.id, tape.parts.first())

      assertIs<CopyOutcome.Prepared>(outcome)
      assertTrue(current(tape.id).parts.first().ready)
    }

  @Test
  fun cancel_throughTheCoverOnAnAddWhileTheAppIsInFront_keepsTheVideosAndHoldsThemUntilTheAppNextComesToTheFront() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += listOf(PartId("part-0"), PartId("part-1"))
      foreground.arrive()
      queue.addTo(tape.id, "b")
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      val kept = current(tape.id).parts.map { it.id }
      assertEquals(2, kept.size)
      assertEquals(kept.map { it to PrepareProgress.Stopped }, queue.parts.value.map { it.part to it.progress })
      assertEquals(1, gated.ran.count { it == kept.first() })

      foreground.arrive()
      runCurrent()

      assertEquals(2, gated.ran.count { it == kept.first() })
      assertTrue(queue.parts.value.none { it.progress == PrepareProgress.Stopped })
    }

  @Test
  fun interrupted_toldAfterTheAppCameBack_isTakenUpAgainAtOnce() =
    runTest {
      val tape = tapeOf("a", "b", ready = false)
      val first = tape.parts.first().id
      foreground.arrive()

      val queue = queue(InterruptedOnce(prepare, mutableSetOf(first)))
      runCurrent()

      assertEquals(listOf(first, tape.parts[1].id), prepare.requests.map { it.part.id })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun arrive_whileAnAddIsMakingItsTape_takesUpWhatWasStoppedWhenTheAddIsDone() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      background.cancel?.invoke(StoppedBy.System)
      runCurrent()
      assertTrue(queue.parts.value.isEmpty())
      val committing = CompletableDeferred<Unit>()
      backgroundScope.launch {
        queue.add(null) {
          committing.await()
          repository.addVideo(file("z"), Length).id
        }
      }
      runCurrent()

      foreground.arrive()
      runCurrent()
      assertTrue(queue.parts.value.isEmpty())
      committing.complete(Unit)
      runCurrent()

      assertTrue(tape.parts.all { part -> queue.parts.value.any { it.part == part.id } })
    }

  @Test
  fun leave_thenAStop_holdsThePartsUntilTheAppIsInFrontAgain() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += tape.parts.map { it.id }
      val queue = queue(gated)
      foreground.arrive()
      runCurrent()
      foreground.leave()

      background.cancel?.invoke(StoppedBy.System)
      repository.markPlayed(tape.id)
      runCurrent()
      assertTrue(queue.parts.value.isEmpty())
      foreground.arrive()
      runCurrent()

      assertEquals(tape.parts.map { it.id }, queue.parts.value.map { it.part })
    }

  @Test
  fun cancel_anAdoptedBatchWithAFailure_keepsTheFailedEntryToBeSeen() =
    runTest {
      val tape = tapeOf("a", "b", ready = false)
      val (failing, held) = tape.parts.map { it.id }
      val gated = GatedPrepareVideo(repository, gated = mutableSetOf(held))
      val failingFirst =
        object : PrepareVideo {
          override fun prepare(
            tape: TapeId,
            part: TapePart,
            rule: CopyRule,
            cover: BackgroundCover?,
          ): Flow<PrepareProgress> =
            if (part.id ==
              failing
            ) {
              flow { emit(PrepareProgress.Failed(MediaError.NoSpace)) }
            } else {
              gated.prepare(tape, part, rule, cover)
            }
        }
      val queue = queue(failingFirst)

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(
        listOf(failing to PrepareProgress.Failed(MediaError.NoSpace), held to PrepareProgress.Stopped),
        queue.parts.value.map { it.part to it.progress },
      )
      repository.markPlayed(tape.id)
      runCurrent()
      assertEquals(1, gated.ran.size)
    }

  @Test
  fun cancel_anAddWithAVideoThatWasTakenOff_keepsItsNoteToBeSeen() =
    runTest {
      val tape = tapeOf("a")
      store(file("a"))
      val gated = GatedPrepareVideo(repository, gated = mutableSetOf(PartId("part-2")))
      val failingFirst =
        object : PrepareVideo {
          override fun prepare(
            tape: TapeId,
            part: TapePart,
            rule: CopyRule,
            cover: BackgroundCover?,
          ): Flow<PrepareProgress> =
            if (part.id == PartId("part-1")) {
              flow { emit(PrepareProgress.Failed(MediaError.Unreadable)) }
            } else {
              gated.prepare(tape, part, rule, cover)
            }
        }
      val queue = queue(failingFirst)
      val batch = queue.addTo(tape.id, "b", "c")
      runCurrent()

      queue.cancel(batch!!)
      runCurrent()

      assertEquals(tape.parts.map { it.id }, current(tape.id).parts.map { it.id })
      assertEquals(listOf(PartId("part-1")), queue.parts.value.map { it.part })
      assertIs<PrepareProgress.Failed>(
        queue.parts.value
          .single()
          .progress,
      )
    }

  @Test
  fun dismiss_aFailureOfAVideoThatWasTakenOff_queuesNothing() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      prepare.script[PartId("part-1")] = listOf(PrepareProgress.Failed(MediaError.Unreadable))
      queue.addTo(tape.id, "b")
      runCurrent()
      val asked = prepare.requests.size

      queue.dismiss(PartId("part-1"))
      runCurrent()

      assertTrue(queue.parts.value.isEmpty())
      assertEquals(asked, prepare.requests.size)
    }

  @Test
  fun dismiss_aReadyVideoWhoseCopyFailed_triesItAgain() =
    runTest {
      val tape = tapeOf("a", "b")
      val failing = tape.parts.first().id
      prepare.script[failing] = listOf(PrepareProgress.Failed(MediaError.NoSpace))
      foreground.arrive()
      val queue = queue()
      assertEquals(
        listOf(failing),
        queue.parts.value
          .filter { it.progress is PrepareProgress.Failed }
          .map { it.part },
      )
      prepare.script.remove(failing)

      queue.dismiss(failing)
      runCurrent()

      assertEquals(2, prepare.requests.count { it.part.id == failing })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun arrive_afterAReadyVideoCouldNotBeReached_takesItUpAgain() =
    runTest {
      val downloads = FakeVideoDownloads()
      val queue =
        queueOf(prepare, repository, copies, prober, background, backgroundScope, downloads, foreground = foreground)
      runCurrent()
      val tape = tapeOf("a")
      val held = tape.parts.single().id
      downloads.pending[file("a")] = PendingVideo(Length)
      prepare.script[held] = listOf(PrepareProgress.Downloading(0f), PrepareProgress.Failed(MediaError.Unreadable))
      queue.addTo(tape.id, "b")
      runCurrent()
      assertTrue(queue.parts.value.isEmpty())
      assertEquals(1, prepare.requests.count { it.part.id == held })
      prepare.script.remove(held)

      foreground.arrive()
      runCurrent()

      assertEquals(2, prepare.requests.count { it.part.id == held })
    }

  @Test
  fun copyFor_underAnAskersCoverThatOthersJoined_comesUnderTheQueuesCoverWhenThatAskerLeaves() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = { store(it.video) })
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += part.id
      val exporting = backgroundScope.async { queue.copyFor(tape.id, part, CopyCover.Askers) }
      runCurrent()
      val trimming = backgroundScope.async { queue.copyFor(tape.id, part, CopyCover.Queue) }
      runCurrent()
      assertTrue(background.events.isEmpty())

      exporting.cancel()
      runCurrent()

      assertEquals(BackgroundJob.Prepare, background.job)
      assertEquals(1, background.events.count { it is Begin })
      assertFalse(trimming.isCompleted)
      background.cancel?.invoke(StoppedBy.User)
      runCurrent()
      assertEquals(CopyOutcome.Failed(MediaError.Interrupted), trimming.await())
      assertEquals(End, background.events.last())
    }

  @Test
  fun copyFor_underAnAskersCoverThatOthersJoined_isMadeForThemWhenThatAskerLeaves() =
    runTest {
      val gated = GatedPrepareVideo(repository, onDone = { store(it.video) })
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = tape.parts.single()
      gated.gated += part.id
      val exporting = backgroundScope.async { queue.copyFor(tape.id, part, CopyCover.Askers) }
      runCurrent()
      val trimming = backgroundScope.async { queue.copyFor(tape.id, part, CopyCover.Queue) }
      runCurrent()

      exporting.cancel()
      gated.gate.complete(Unit)
      runCurrent()

      assertIs<CopyOutcome.Prepared>(trimming.await())
      assertEquals(1, gated.ran.size)
    }
}
