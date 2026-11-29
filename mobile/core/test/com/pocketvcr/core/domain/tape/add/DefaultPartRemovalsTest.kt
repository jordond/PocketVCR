package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DefaultPartRemovalsTest {
  private val repository = FakeTapeRepository()
  private val prepare = FakePrepareParts()
  private val member = Standing(hasCard = true)

  private fun test(body: suspend TestScope.() -> Unit) = runTest { body() }

  private fun TestScope.removals() = DefaultPartRemovals(repository, prepare, backgroundScope, VideosOnOffer())

  private suspend fun shelve(count: Int): Tape {
    val made = tape(*Array(count) { VideoRef.File("video-$it.mp4") })
    repository.restore(made)
    return made
  }

  private suspend fun current(id: TapeId): Tape = repository.tape(id).first()!!

  @Test
  fun takeOff_aVideoWhoseCopyFailed_dismissesTheFailure() =
    test {
      val tape = shelve(2)
      val part = tape.parts.last().id

      removals().takeOff(tape.id, part, failed = true)

      assertEquals(listOf(part), prepare.dismissed)
    }

  @Test
  fun takeOff_theLastVideo_takesNothingOff() =
    test {
      val tape = shelve(1)

      val removed = removals().takeOff(tape.id, tape.parts.single().id, failed = false)

      assertEquals(null, removed)
      assertEquals(tape.parts, current(tape.id).parts)
    }

  @Test
  fun putBack_videosTakenOff_putsEachBackInItsPlace() =
    test {
      val tape = shelve(3)
      val removals = removals()
      val first = removals.takeOff(tape.id, tape.parts[0].id, failed = false)!!
      val second = removals.takeOff(tape.id, tape.parts[1].id, failed = false)!!

      val unsaid = removals.putBack(listOf(first, second), member)

      assertTrue(unsaid.isEmpty())
      assertEquals(tape.parts, current(tape.id).parts)
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun putBack_aVideoThatCameOffNotReady_makesItReadyAgain() =
    test {
      val tape = shelve(2)
      val part = tape.parts.last()
      repository.setReady(tape.id, part.id, false)
      val removals = removals()
      val removed = removals.takeOff(tape.id, part.id, failed = false)!!

      removals.putBack(listOf(removed), member)

      assertEquals(listOf(part.id), prepare.retried)
    }

  @Test
  fun putBack_whenTheTapeIsGone_deletesTheVideoAndSaysNothing() =
    test {
      val tape = shelve(2)
      val removals = removals()
      val removed = removals.takeOff(tape.id, tape.parts.last().id, failed = false)!!
      repository.remove(tape.id)

      val unsaid = removals.putBack(listOf(removed), member)

      assertTrue(unsaid.isEmpty())
      assertEquals(listOf(removed), repository.discardedParts)
    }

  @Test
  fun putBack_aVideoTheTapeHoldsAgain_countsItAsAlreadyBack() =
    test {
      val tape = shelve(2)
      val removals = removals()
      val removed = removals.takeOff(tape.id, tape.parts.last().id, failed = false)!!
      repository.restorePart(removed, mostOnShelf = null)

      val unsaid = removals.putBack(listOf(removed), member)

      assertEquals(mapOf(PartRestoreOutcome.AlreadyOnTape to 1), unsaid)
      assertEquals(listOf(removed), repository.discardedParts)
    }

  @Test
  fun putBack_afterTheOfferWasDiscarded_putsNothingBack() =
    test {
      val tape = shelve(2)
      val removals = removals()
      val removed = removals.takeOff(tape.id, tape.parts.last().id, failed = false)!!
      removals.discard(listOf(removed))

      removals.putBack(listOf(removed), member)

      assertEquals(1, current(tape.id).parts.size)
      assertEquals(listOf(removed), repository.discardedParts)
    }

  @Test
  fun closeAll_withAnOfferOpen_deletesTheVideo() =
    test {
      val tape = shelve(2)
      val removals = removals()
      val removed = removals.takeOff(tape.id, tape.parts.last().id, failed = false)!!

      removals.closeAll()
      runCurrent()

      assertEquals(listOf(removed), repository.discardedParts)
    }

  private val failure = IllegalStateException("The disk is full")

  // Answers the next put-backs give, in turn, before the store is asked.
  private val outcomes = ArrayDeque<PartRestoreOutcome>()
  private var failNext = false
  private val failDiscardsOf = mutableSetOf<RemovedPart>()
  private var gate: CompletableDeferred<Unit>? = null

  private val failingTapes =
    object : TapeRepository by repository {
      override suspend fun restorePart(
        removed: RemovedPart,
        mostOnShelf: Int?,
      ): PartRestoreOutcome {
        gate?.await()
        outcomes.removeFirstOrNull()?.let { return it }
        if (failNext) {
          failNext = false
          throw failure
        }
        return repository.restorePart(removed, mostOnShelf)
      }

      override suspend fun discardPart(removed: RemovedPart) =
        if (removed in failDiscardsOf) throw failure else repository.discardPart(removed)
    }

  private fun TestScope.failingRemovals() = DefaultPartRemovals(failingTapes, prepare, backgroundScope, VideosOnOffer())

  @Test
  fun putBack_aRefusedVideoAndThenAFailure_deletesNothing_offersBoth_andSaysItOnTheNextTry() =
    test {
      val tape = shelve(3)
      val removals = failingRemovals()
      val first = removals.takeOff(tape.id, tape.parts[0].id, failed = false)!!
      val second = removals.takeOff(tape.id, tape.parts[1].id, failed = false)!!
      // The newest is tried first and refused, and the next one fails.
      outcomes += PartRestoreOutcome.TapeFull
      failNext = true

      assertFailsWith<IllegalStateException> { removals.putBack(listOf(first, second), member) }

      assertTrue(repository.discardedParts.isEmpty())
      assertEquals(listOf(first, second), removals.onOffer(listOf(first, second)))

      outcomes += PartRestoreOutcome.TapeFull
      val unsaid = removals.putBack(listOf(first, second), member)

      assertEquals(mapOf(PartRestoreOutcome.TapeFull to 1), unsaid)
      assertEquals(listOf(second), repository.discardedParts)
      assertEquals(listOf(tape.parts[0], tape.parts[2]), current(tape.id).parts)
    }

  @Test
  fun putBack_cancelledWhileWritten_putsTheVideosBackAndOffersNone() =
    test {
      val tape = shelve(3)
      val removals = failingRemovals()
      val first = removals.takeOff(tape.id, tape.parts[0].id, failed = false)!!
      val second = removals.takeOff(tape.id, tape.parts[1].id, failed = false)!!
      val opened = CompletableDeferred<Unit>().also { gate = it }
      val undo = launch { removals.putBack(listOf(first, second), member) }
      runCurrent()

      undo.cancel()
      removals.closeAll()
      opened.complete(Unit)
      runCurrent()

      assertEquals(tape.parts, current(tape.id).parts)
      assertTrue(removals.onOffer(listOf(first, second)).isEmpty())
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun putBack_aRefusedVideoThatCannotBeDeleted_leavesTheOthersDeletedAndSaysThem() =
    test {
      val tape = shelve(3)
      val removals = failingRemovals()
      val first = removals.takeOff(tape.id, tape.parts[0].id, failed = false)!!
      val second = removals.takeOff(tape.id, tape.parts[1].id, failed = false)!!
      outcomes += PartRestoreOutcome.TapeFull
      outcomes += PartRestoreOutcome.ShelfFull
      failDiscardsOf += second

      val unsaid = removals.putBack(listOf(first, second), member)

      assertEquals(mapOf(PartRestoreOutcome.TapeFull to 1, PartRestoreOutcome.ShelfFull to 1), unsaid)
      assertEquals(listOf(first), repository.discardedParts)
    }
}
