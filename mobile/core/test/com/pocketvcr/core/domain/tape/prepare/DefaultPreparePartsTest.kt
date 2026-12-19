package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.BatchEnding
import com.pocketvcr.core.model.tape.prepare.BatchSummary
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.FakeBackgroundCovers.Event.Begin
import com.pocketvcr.core.platform.background.FakeBackgroundCovers.Event.End
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

class DefaultPreparePartsTest : PreparePartsTestBase() {
  private fun DefaultPrepareParts.progressOf(part: PartId) = parts.value.single { it.part == part }.progress

  private fun ids(tape: TapeId) = current(tape).parts.map { it.id }

  @Test
  fun add_prepareTheTapesFirstPartAndEachNewOneInOrderUnderTheRuleOfTheTapeAfter() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(ids(tape.id), prepare.requests.map { it.part.id })
      assertEquals(List(3) { CopyRule.Always }, prepare.requests.map { it.rule })
    }

  @Test
  fun add_aNewTape_isPreparedUnderTheRuleForAWholeVideo() =
    runTest {
      val queue = queue()

      queue.add(null) { repository.addVideo(file("a"), Length).id }
      runCurrent()

      assertEquals(listOf(CopyRule.WhenTooLarge), prepare.requests.map { it.rule })
    }

  @Test
  fun add_aFirstPartThatAlreadyHasItsCopy_isNeitherMadeNotReadyNorPreparedAgain() =
    runTest {
      val queue = queue(GatedPrepareVideo(repository))
      val tape = tapeOf("a")
      copies.store(file("a"), info)

      queue.addTo(tape.id, "b")
      runCurrent()

      assertTrue(current(tape.id).parts.all { it.ready })
      assertEquals(
        1,
        queue.results.replayCache
          .single()
          .parts.size,
      )
    }

  @Test
  fun add_aPartThatWasReadyAndNeedsACopyNow_staysReadyWhileItsCopyIsMade() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += tape.parts.single().id

      queue.addTo(tape.id, "b")
      runCurrent()

      assertTrue(current(tape.id).parts.first().ready)
      assertEquals(listOf(tape.parts.single().id), gated.ran)
      gated.gate.complete(Unit)
      runCurrent()
      assertTrue(current(tape.id).parts.all { it.ready })
    }

  @Test
  fun add_whenTheShelfEmitsBetweenTheCommitAndTheCall_stillReturnsTheBatchThatHoldsThem() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")

      val batch =
        queue.add(tape.id) {
          repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
          runCurrent()
          tape.id
        }
      runCurrent()

      assertNotNull(batch)
      assertEquals(1, gated.ran.count { it == current(tape.id).parts[1].id })
      assertEquals(
        batch,
        queue.results.replayCache
          .single()
          .batch,
      )
    }

  @Test
  fun add_aBatchWhereAllAreReady_leavesTheListAndReportsItsResult() =
    runTest {
      val queue = queue(GatedPrepareVideo(repository))
      val seen = results(queue)
      val tape = tapeOf("a")

      val batch = queue.addTo(tape.id, "b")
      runCurrent()

      assertTrue(queue.parts.value.isEmpty())
      assertEquals(
        listOf(BatchSummary(batch!!, tape.id, ids(tape.id), ids(tape.id), emptyMap(), BatchEnding.Finished)),
        seen,
      )
      assertEquals(1, results(queue).size)
    }

  @Test
  fun fail_oneOfThreeAdded_takesThatPartOffAndKeepsTheOthersAndItsEntry() =
    runTest {
      val queue = queue()
      val seen = results(queue)
      val tape = tapeOf("a")
      val (a, b, c) = listOf(tape.parts.single().id, PartId("part-1"), PartId("part-2"))
      prepare.script[c] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(listOf(a, b), ids(tape.id))
      assertEquals(PrepareProgress.Failed(MediaError.NoSpace), queue.progressOf(c))
      assertEquals(mapOf(c to MediaError.NoSpace), seen.single().failed)
      assertContains(seen.single().ready, b)
      assertFalse(c in seen.single().ready, "${seen.single().ready}")

      queue.dismiss(c)

      assertTrue(queue.parts.value.none { it.part == c })
    }

  @Test
  fun fail_theOnlyVideoAddedToATapeOfOne_leavesTheTapeAsItWasAndItsPartReady() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      prepare.script[PartId("part-1")] = listOf(PrepareProgress.Failed(MediaError.Unreadable))

      queue.addTo(tape.id, "b")
      runCurrent()

      assertEquals(listOf(tape.parts.single().id), ids(tape.id))
      assertTrue(current(tape.id).parts.single().ready)
    }

  @Test
  fun fail_theFirstVideoOfANewTape_dropsThatTapeAndOnlyThat() =
    runTest {
      val queue = queue()
      val existing = tapeOf("z")
      prepare.script[PartId("part-1")] = listOf(PrepareProgress.Failed(MediaError.Unreadable))

      queue.add(null) { repository.addVideo(file("a"), Length).id }
      runCurrent()

      assertEquals(listOf(existing.id), repository.current.map { it.id })
    }

  @Test
  fun fail_oneOfTwoVideosOfANewTape_leavesTheOtherOnIt() =
    runTest {
      val queue = queue()
      prepare.script[PartId("part-0")] = listOf(PrepareProgress.Failed(MediaError.Unreadable))

      val made =
        queue.add(null) {
          val tape = repository.addVideo(file("a"), Length)
          repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
          tape.id
        }
      runCurrent()

      assertNotNull(made)
      assertEquals(
        1,
        repository.current
          .single()
          .parts.size,
      )
    }

  @Test
  fun fail_everyVideoOfANewTape_namesEachInTheResultThoughTheTapeTookItsEntries() =
    runTest {
      val queue = queue()
      val seen = results(queue)
      val (a, b) = listOf(PartId("part-0"), PartId("part-1"))
      prepare.script[a] = listOf(PrepareProgress.Failed(MediaError.Unreadable))
      prepare.script[b] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      queue.add(null) {
        val tape = repository.addVideo(file("a"), Length)
        repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
        tape.id
      }
      runCurrent()

      assertTrue(repository.current.isEmpty())
      assertTrue(queue.parts.value.isEmpty())
      assertEquals(mapOf(a to MediaError.Unreadable, b to MediaError.NoSpace), seen.single().failed)
      assertEquals(BatchEnding.Finished, seen.single().ending)
    }

  @Test
  fun fail_aPartThatThrows_failsAndTheRestGoOn() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val a = tape.parts.single().id
      prepare.throws[PartId("part-1")] = IllegalStateException("disk")

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(PrepareProgress.Failed(MediaError.Unknown("disk")), queue.progressOf(PartId("part-1")))
      assertEquals(listOf(a, PartId("part-2")), ids(tape.id))
    }

  @Test
  fun cancel_anAdd_putsTheTapeBackAsItWasAndReportsItCancelled() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val seen = results(queue)
      val tape = tapeOf("a")
      gated.gated += tape.parts.single().id
      val batch = queue.addTo(tape.id, "b", "c")!!
      runCurrent()

      queue.cancel(batch)
      gated.gate.complete(Unit)
      runCurrent()

      assertEquals(listOf(tape.parts.single().id), ids(tape.id))
      assertTrue(current(tape.id).parts.single().ready)
      assertTrue(queue.parts.value.isEmpty())
      assertEquals(BatchEnding.Undone, seen.single().ending)
      assertEquals(End, background.events.last())
    }

  @Test
  fun cancel_anAddThatMadeTheTape_removesTheTape() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      gated.gated += PartId("part-0")
      val batch = queue.add(null) { repository.addVideo(file("a"), Length).id }!!
      runCurrent()

      queue.cancel(batch)
      runCurrent()

      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun cancel_throughTheBackgroundCover_endsTheBatchCleanlyAndKeepsTheAddedVideosStopped() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += listOf(PartId("part-0"), PartId("part-1"), PartId("part-2"))
      val batch = queue.addTo(tape.id, "b", "c")!!
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(3, ids(tape.id).size)
      assertTrue(current(tape.id).parts.first().ready)
      assertEquals(
        ids(tape.id).map { it to PrepareProgress.Stopped },
        queue.parts.value.map { it.part to it.progress },
      )
      assertEquals(End, background.events.last())
      val late = results(queue)
      assertEquals(listOf(batch), late.map { it.batch })
      assertEquals(BatchEnding.Stopped, late.single().ending)
      assertNotNull(queue.addTo(tape.id, "d"))
    }

  @Test
  fun cover_isBegunOnlyWhenTheFirstPartStartsWorkAndHeldForTheWholeQueue() =
    runTest {
      val gate = CompletableDeferred<Unit>()
      val steps =
        object : PrepareVideo {
          override fun prepare(
            tape: TapeId,
            part: TapePart,
            rule: CopyRule,
            cover: BackgroundCover?,
          ): Flow<PrepareProgress> =
            flow {
              emit(PrepareProgress.Waiting)
              gate.await()
              emit(PrepareProgress.Copying(0.5f))
              repository.setReady(tape, part.id, true)
              emit(PrepareProgress.Ready)
            }
        }
      val queue = queue(steps)
      val one = tapeOf("a")
      val two = tapeOf("x")

      queue.addTo(one.id, "b")
      queue.addTo(two.id, "y")
      runCurrent()
      assertTrue(background.events.isEmpty())

      gate.complete(Unit)
      runCurrent()

      assertEquals(BackgroundJob.Prepare, background.job)
      assertEquals(1, background.events.count { it is Begin })
      assertEquals(1, background.events.count { it == End })
      assertEquals(End, background.events.last())
    }

  @Test
  fun adopt_aFirstVideoWhoseCopyFailed_staysOnTheTapeAndIsTriedAgainOnlyOnceItsFailureIsSeen() =
    runTest {
      val tape = tapeOf("a", "b")
      val (a, b) = ids(tape.id)
      repository.setReady(tape.id, a, false)
      prepare.script[a] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      val queue = queue()
      runCurrent()

      assertEquals(listOf(a, b), ids(tape.id))
      assertEquals(PrepareProgress.Failed(MediaError.NoSpace), queue.progressOf(a))
      repository.setReady(tape.id, b, true)
      runCurrent()
      assertEquals(1, prepare.requests.count { it.part.id == a })

      prepare.script.clear()
      foreground.arrive()
      queue.dismiss(a)
      runCurrent()

      assertEquals(2, prepare.requests.count { it.part.id == a })
      assertTrue(queue.parts.value.isEmpty())
      assertEquals(listOf(a, b), ids(tape.id))
    }

  @Test
  fun retry_aPartOnTheTapeWhoseCopyFailed_isPreparedAgainAndStaysOnTheTape() =
    runTest {
      val tape = tapeOf("a", "b")
      val (a, b) = ids(tape.id)
      repository.setReady(tape.id, a, false)
      prepare.script[a] = listOf(PrepareProgress.Failed(MediaError.NoSpace))
      val queue = queue()
      runCurrent()
      prepare.script.remove(a)

      queue.retry(a)
      runCurrent()

      assertEquals(2, prepare.requests.count { it.part.id == a })
      assertEquals(listOf(a, b), ids(tape.id))
      assertTrue(queue.parts.value.none { it.progress is PrepareProgress.Failed })
    }

  @Test
  fun retry_aPartThatFailsAgain_keepsItsFailureToBeSeenAndIsNotTakenOff() =
    runTest {
      val tape = tapeOf("a", "b")
      val (a, b) = ids(tape.id)
      repository.setReady(tape.id, a, false)
      prepare.script[a] = listOf(PrepareProgress.Failed(MediaError.NoSpace))
      val queue = queue()
      runCurrent()

      queue.retry(a)
      runCurrent()

      assertEquals(2, prepare.requests.count { it.part.id == a })
      assertEquals(PrepareProgress.Failed(MediaError.NoSpace), queue.progressOf(a))
      assertEquals(listOf(a, b), ids(tape.id))
    }

  @Test
  fun retry_aPartThatIsBeingMadeReady_queuesNothingMore() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b")
      val (_, b) = ids(tape.id)
      repository.setReady(tape.id, b, false)
      gated.gated += b
      val queue = queue(gated)
      runCurrent()
      assertEquals(1, gated.ran.count { it == b })

      queue.retry(b)
      runCurrent()

      assertEquals(1, gated.ran.count { it == b })
      assertTrue(gated.stopped.isEmpty())
      assertEquals(1, gated.mostAtOnce)
    }

  @Test
  fun retry_aPartThatIsReady_queuesNothing() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b")
      val (a, _) = ids(tape.id)
      val queue = queue(gated)
      runCurrent()
      assertTrue(current(tape.id).parts.all { it.ready })
      val before = gated.ran.toList()

      queue.retry(a)
      runCurrent()

      assertEquals(before, gated.ran)
      assertTrue(current(tape.id).parts.all { it.ready })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun retry_aPartThatFailedAndWasLeftOffItsTape_queuesNothingAndPutsNothingOnTheTape() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val leftOff = PartId("part-1")
      prepare.script[leftOff] = listOf(PrepareProgress.Failed(MediaError.NoSpace))
      queue.addTo(tape.id, "b")
      runCurrent()
      assertEquals(listOf(tape.parts.single().id), ids(tape.id))
      val before = prepare.requests.size

      queue.retry(leftOff)
      runCurrent()

      assertEquals(before, prepare.requests.size)
      assertEquals(listOf(tape.parts.single().id), ids(tape.id))
      assertEquals(PrepareProgress.Failed(MediaError.NoSpace), queue.progressOf(leftOff))
    }

  @Test
  fun adopt_aTapeLeftAllNotReadyByACrashAndAFullDisk_keepsEveryVideoAndTheTape() =
    runTest {
      val tape = tapeOf("a", "b", "c", ready = false)
      ids(tape.id).forEach { prepare.script[it] = listOf(PrepareProgress.Failed(MediaError.NoSpace)) }

      val queue = queue()
      runCurrent()

      assertEquals(listOf(tape.id), repository.current.map { it.id })
      assertEquals(tape.parts.map { it.id }, ids(tape.id))
      assertEquals(3, queue.parts.value.size)
    }

  @Test
  fun adopt_aTapeOfOneWhoseOnlyPartFails_isNeverRemoved() =
    runTest {
      val tape = tapeOf("a", ready = false)
      prepare.script[tape.parts.single().id] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      queue()
      runCurrent()

      assertEquals(listOf(tape.id), repository.current.map { it.id })
    }

  @Test
  fun adopt_cancelledThroughTheCover_takesNothingOffTheTape() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b", ready = false)
      gated.gated += ids(tape.id)
      val queue = queue(gated)
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(tape.parts.map { it.id }, ids(tape.id))
      assertTrue(queue.parts.value.all { it.progress == PrepareProgress.Stopped })
    }

  @Test
  fun launch_aReadyAlwaysCopiedPartWhoseCopyIsGone_isPreparedAgainStillReadyAndOneThatHasItIsLeftAlone() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val tape = tapeOf("a", "b")
      val (a, b) = ids(tape.id)
      copies.store(file("a"), info)
      gated.gated += b

      queue(gated)
      runCurrent()

      assertEquals(listOf(b), gated.ran)
      assertTrue(current(tape.id).parts.first { it.id == a }.ready)
      assertTrue(current(tape.id).parts.first { it.id == b }.ready)
      gated.gate.complete(Unit)
      runCurrent()
      assertTrue(current(tape.id).parts.all { it.ready })
    }

  @Test
  fun launch_aReadyAlwaysCopiedPartWhoseVideoIsGoneWithItsCopyHeld_isNotPreparedAgain() =
    runTest {
      val tape = tapeOf("a", "b")
      copies.store(file("a"), info)
      copies.store(file("b"), info)
      access.gone = setOf(file("b"))

      val queue = queue()
      runCurrent()

      assertTrue(prepare.requests.isEmpty())
      assertTrue(queue.parts.value.isEmpty())
      assertTrue(current(tape.id).parts.all { it.ready })
    }

  @Test
  fun aPartRemovedMidCopyAndRestoredInsideTheUndoWindow_isPreparedAgainAndEndsReady() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      val part = PartId("part-1")
      gated.gated += part
      queue.addTo(tape.id, "b")
      runCurrent()

      val removed = repository.removePart(tape.id, part)!!
      runCurrent()
      gated.gate.complete(Unit)
      assertTrue(queue.parts.value.none { it.part == part })

      repository.restorePart(removed)
      runCurrent()

      assertTrue(gated.ran.count { it == part } >= 2)
      assertTrue(current(tape.id).parts.all { it.ready })
    }

  @Test
  fun aTapeRemoved_dropsItsEntriesAndDeletesNoCopy() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += listOf(PartId("part-0"), PartId("part-1"))
      queue.addTo(tape.id, "b")
      runCurrent()

      repository.remove(tape.id)
      runCurrent()

      assertTrue(queue.parts.value.isEmpty())
      assertEquals(emptyList(), copies.deleted)
    }

  @Test
  fun aRepositoryThatThrows_doesNotCrashTheQueue() =
    runTest {
      val inner = repository
      val throwing =
        object : TapeRepository by inner {
          override suspend fun setReady(
            tape: TapeId,
            part: PartId,
            ready: Boolean,
          ) = throw IllegalStateException("disk")
        }
      val queue = queue(over = throwing)
      val tape = tapeOf("a")

      queue.addTo(tape.id, "b")
      runCurrent()

      assertEquals(ids(tape.id), prepare.requests.map { it.part.id })
    }

  @Test
  fun add_whoseCommitReturnsATapeThatWasOnTheShelf_neverRemovesItOnCancelOrFailure() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += PartId("part-1")

      val batch =
        queue.add(null) {
          repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
          tape.id
        }!!
      runCurrent()
      queue.cancel(batch)
      runCurrent()

      assertEquals(listOf(tape.id), repository.current.map { it.id })
      assertEquals(listOf(tape.parts.single().id), ids(tape.id))
      assertTrue(current(tape.id).parts.single().ready)
    }

  @Test
  fun add_whoseCommitReturnsATapeThatWasOnTheShelf_takesOffOnlyTheFailingNewPart() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      prepare.script[PartId("part-1")] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      queue.add(null) {
        repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
        tape.id
      }
      runCurrent()

      assertEquals(listOf(tape.id), repository.current.map { it.id })
      assertEquals(listOf(tape.parts.single().id), ids(tape.id))
    }

  @Test
  fun add_whoseCommitAddsNothingToATapeThatWasThere_queuesNothing() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")

      assertNull(queue.add(null) { tape.id })
      runCurrent()

      assertEquals(emptyList(), prepare.requests)
      assertEquals(listOf(tape.id), repository.current.map { it.id })
    }

  @Test
  fun fail_aVideoTheTapeAlreadyHad_revertsTheWholeAddAndLeavesItsReadinessAsItWas() =
    runTest {
      val queue = queue()
      val seen = results(queue)
      val tape = tapeOf("a")
      val a = tape.parts.single().id
      prepare.script[a] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(listOf(a), ids(tape.id))
      assertTrue(current(tape.id).parts.single().ready)
      assertEquals(
        listOf(PartId("part-1"), PartId("part-2")),
        queue.parts.value
          .filter { it.progress is PrepareProgress.Failed }
          .map { it.part },
      )
      assertEquals(setOf(PartId("part-1"), PartId("part-2")), seen.single().failed.keys)
    }

  @Test
  fun fail_everythingBecauseTheDiskIsFull_leavesTheTapeExactlyAsItWas() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      listOf("part-0", "part-1", "part-2").forEach {
        prepare.script[PartId(it)] =
          listOf(PrepareProgress.Failed(MediaError.NoSpace))
      }

      queue.addTo(tape.id, "b", "c")
      runCurrent()

      assertEquals(listOf(tape.id), repository.current.map { it.id })
      assertEquals(listOf(tape.parts.single().id), ids(tape.id))
      assertTrue(current(tape.id).parts.single().ready)
    }

  @Test
  fun stop_byTheSystemWithALiveAddWhileTheAppIsBehind_leavesItsPartsNotReadyAndUnqueuedUntilTheNextLaunch() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      val tape = tapeOf("a")
      gated.gated += listOf(PartId("part-0"), PartId("part-1"))
      queue.addTo(tape.id, "b")
      runCurrent()

      background.cancel?.invoke(StoppedBy.System)
      runCurrent()

      assertEquals(listOf(PartId("part-0"), PartId("part-1")), ids(tape.id))
      assertFalse(current(tape.id).parts[1].ready)
      assertTrue(queue.parts.value.isEmpty())
      gated.gate.complete(Unit)
      repository.addVideo(file("z"), Length)
      runCurrent()
      assertEquals(0, gated.ran.count { it == PartId("part-1") })

      queue(gated)
      runCurrent()
      assertEquals(1, gated.ran.count { it == PartId("part-1") })
    }

  @Test
  fun cover_isNotBegunByAPartThatNeedsNoWorkOrFails() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      prepare.script[PartId("part-1")] = listOf(PrepareProgress.Failed(MediaError.NoSpace))

      queue.addTo(tape.id, "b")
      runCurrent()

      assertTrue(background.events.isEmpty())
    }

  @Test
  fun add_whoseCommitThrows_leavesTheRowsItWroteToBeAdoptedByTheShelf() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")

      runCatching {
        queue.add(tape.id) {
          repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
          error("the second write failed")
        }
      }
      runCurrent()

      assertTrue(prepare.requests.any { it.part.id == PartId("part-1") })
      assertEquals(2, ids(tape.id).size)
    }

  @Test
  fun add_whoseCommitIsCancelled_leavesTheRowsItWroteToBeAdoptedByTheShelf() =
    runTest {
      val queue = queue()
      val tape = tapeOf("a")
      val job =
        launch {
          queue.add(tape.id) {
            repository.addParts(tape.id, listOf(NewPart(file("b"), Length, recordedAt = null)))
            awaitCancellation()
          }
        }
      runCurrent()

      job.cancel()
      runCurrent()

      assertTrue(prepare.requests.any { it.part.id == PartId("part-1") })
    }

  @Test
  fun cancel_anAddThatMadeTheTapeAfterALaterAddPutMoreVideosOnIt_keepsTheTapeAndThoseVideos() =
    runTest {
      val gated = GatedPrepareVideo(repository)
      val queue = queue(gated)
      gated.gated += PartId("part-0")
      val first = queue.add(null) { repository.addVideo(file("a"), Length).id }!!
      runCurrent()
      val tape = repository.current.single()
      repository.addParts(tape.id, listOf(NewPart(file("later"), Length, recordedAt = null)))
      runCurrent()

      queue.cancel(first)
      runCurrent()

      assertEquals(listOf(tape.id), repository.current.map { it.id })
      assertEquals(listOf(PartId("part-1")), ids(tape.id))
    }

  @Test
  fun add_twoThatEachMakeATape_judgeTheirOwnTapeCreated() =
    runTest {
      val queue = queue()

      val one = queue.add(null) { repository.addVideo(file("a"), Length).id }
      val two = queue.add(null) { repository.addVideo(file("b"), Length).id }
      runCurrent()

      assertNotNull(one)
      assertNotNull(two)
      assertEquals(2, repository.current.size)
    }
}
