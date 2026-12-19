package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class DefaultTapeRemovalsTest {
  private val repository = FakeTapeRepository()

  private fun test(body: suspend TestScope.() -> Unit) = runTest { body() }

  private fun TestScope.removals() = DefaultTapeRemovals(repository, backgroundScope, VideosOnOffer())

  private suspend fun shelve(count: Int) =
    List(count) { repository.addVideo(VideoRef.File("video-$it.mp4"), 1.minutes) }

  @Test
  fun remove_aTapeOnTheShelf_takesItOffAndOffersItBack() =
    test {
      val tape = shelve(1).single()
      val removals = removals()

      val removed = removals.remove(tape.id)

      assertEquals(tape, removed)
      assertEquals(listOf(tape), removals.offered.value)
      assertTrue(repository.tapes.first().isEmpty())
    }

  @Test
  fun remove_aTapeNotOnTheShelf_offersNothing() =
    test {
      val removals = removals()

      assertNull(removals.remove(TapeId("absent")))
      assertTrue(removals.offered.value.isEmpty())
    }

  @Test
  fun remove_afterTheUndoWindow_discardsTheTape() =
    test {
      val tape = shelve(1).single()
      val removals = removals()
      removals.remove(tape.id)

      advanceTimeBy(TapeLimits.UndoWindow + 1.milliseconds)
      runCurrent()

      assertEquals(listOf(tape), repository.discarded)
      assertTrue(removals.offered.value.isEmpty())
    }

  @Test
  fun restore_insideTheWindow_putsTheTapeBack() =
    test {
      val tape = shelve(1).single()
      val removals = removals()
      removals.remove(tape.id)

      removals.restore(tape.id)

      assertEquals(listOf(tape), repository.tapes.first())
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun restore_afterTheOfferEnded_doesNothing() =
    test {
      val tape = shelve(1).single()
      val removals = removals()
      removals.remove(tape.id)
      removals.discard(tape.id)

      removals.restore(tape.id)

      assertEquals(listOf(tape), repository.discarded)
    }

  @Test
  fun closeAll_withAnOfferOpen_discardsTheTapeAndOffersNothing() =
    test {
      val tape = shelve(1).single()
      val removals = removals()
      removals.remove(tape.id)

      removals.closeAll()
      runCurrent()

      assertEquals(listOf(tape), repository.discarded)
      assertTrue(removals.offered.value.isEmpty())
    }

  private val failure = IllegalStateException("The disk is full")

  private var failRestores = false
  private var failDiscards = false

  // Holds each put-back until it is opened, where it is set.
  private var gate: CompletableDeferred<Unit>? = null

  private val failingTapes =
    object : TapeRepository by repository {
      override suspend fun restore(tape: Tape) {
        gate?.await()
        if (failRestores) throw failure
        repository.restore(tape)
      }

      override suspend fun discard(tape: Tape) = if (failDiscards) throw failure else repository.discard(tape)
    }

  private fun TestScope.failingRemovals() = DefaultTapeRemovals(failingTapes, backgroundScope, VideosOnOffer())

  @Test
  fun restore_whenThePutBackFails_offersTheTapeAgain() =
    test {
      val tape = shelve(1).single()
      val removals = failingRemovals()
      removals.remove(tape.id)
      failRestores = true

      assertFailsWith<IllegalStateException> { removals.restore(tape.id) }

      assertEquals(listOf(tape), removals.offered.value)
      assertTrue(repository.tapes.first().isEmpty())
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun restore_ofALastCopyWhenThePutBackFails_isStillOfferedAsALastCopy() =
    test {
      val (first, second) = shelve(2)
      val removals = failingRemovals()
      removals.remove(first.id, lastCopy = true)
      removals.remove(second.id)
      assertEquals(setOf(first.id), removals.lastCopies.value)
      failRestores = true

      assertFailsWith<IllegalStateException> { removals.restore(first.id) }
      assertEquals(setOf(first.id), removals.lastCopies.value)

      removals.discard(first.id)
      assertTrue(removals.lastCopies.value.isEmpty())
    }

  @Test
  fun restore_twoTapesWhosePutBacksFail_areOfferedAgainInTheirOrder() =
    test {
      val (first, second) = shelve(2)
      val removals = failingRemovals()
      removals.remove(first.id)
      removals.remove(second.id)
      failRestores = true

      assertFailsWith<IllegalStateException> { removals.restore(second.id) }
      assertFailsWith<IllegalStateException> { removals.restore(first.id) }

      assertEquals(listOf(first, second), removals.offered.value)
    }

  @Test
  fun restore_offeredAgain_hasAWholeWindowAndIsDiscardedAtItsEnd() =
    test {
      val tape = shelve(1).single()
      val removals = failingRemovals()
      removals.remove(tape.id)
      advanceTimeBy(TapeLimits.UndoWindow / 2)
      failRestores = true
      assertFailsWith<IllegalStateException> { removals.restore(tape.id) }

      advanceTimeBy(TapeLimits.UndoWindow - 1.milliseconds)
      assertEquals(listOf(tape), removals.offered.value)
      assertTrue(repository.discarded.isEmpty())

      advanceTimeBy(2.milliseconds)
      assertTrue(removals.offered.value.isEmpty())
      assertEquals(listOf(tape), repository.discarded)
    }

  @Test
  fun restore_cancelledWhileThePutBackIsWritten_putsTheTapeBackAndNeverOffersOrDiscardsIt() =
    test {
      val tape = shelve(1).single()
      val removals = failingRemovals()
      removals.remove(tape.id)
      val opened = CompletableDeferred<Unit>().also { gate = it }
      val undo = launch { removals.restore(tape.id) }
      runCurrent()

      undo.cancel()
      removals.closeAll()
      opened.complete(Unit)
      runCurrent()
      advanceTimeBy(TapeLimits.UndoWindow * 2)

      assertEquals(listOf(tape.id), repository.tapes.first().map { it.id })
      assertTrue(removals.offered.value.isEmpty())
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun restore_cancelledAndThenFailing_leavesTheTapeOffAndOnOffer() =
    test {
      val tape = shelve(1).single()
      val removals = failingRemovals()
      removals.remove(tape.id)
      val opened = CompletableDeferred<Unit>().also { gate = it }
      failRestores = true
      val undo = launch { assertFailsWith<IllegalStateException> { removals.restore(tape.id) } }
      runCurrent()

      undo.cancel()
      opened.complete(Unit)
      runCurrent()

      assertTrue(repository.tapes.first().isEmpty())
      assertEquals(listOf(tape), removals.offered.value)
    }

  @Test
  fun lapse_whenTheDiscardFails_endsTheOfferWithoutFailing() =
    test {
      val tape = shelve(1).single()
      val removals = failingRemovals()
      removals.remove(tape.id)
      failDiscards = true

      advanceTimeBy(TapeLimits.UndoWindow + 1.milliseconds)

      assertTrue(removals.offered.value.isEmpty())
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun closeAll_whenTheDiscardFails_endsTheOffersWithoutFailing() =
    test {
      val (first, second) = shelve(2)
      val removals = failingRemovals()
      removals.remove(first.id)
      removals.remove(second.id)
      failDiscards = true

      removals.closeAll()
      runCurrent()

      assertTrue(removals.offered.value.isEmpty())
      assertTrue(repository.discarded.isEmpty())
    }
}
