package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeRestore
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultTapeRemovalsTest {
  private val repository = FakeTapeRepository()
  private val guest = Standing()

  private fun test(body: suspend TestScope.() -> Unit) = runTest { body() }

  private fun TestScope.removals() = DefaultTapeRemovals(repository, backgroundScope)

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

      val restored = removals.restore(tape.id, guest)

      assertEquals(TapeRestore.Restored, restored)
      assertEquals(listOf(tape), repository.tapes.first())
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun restore_onAGuestShelfFilledSince_refusesAndDiscardsTheTape() =
    test {
      val tapes = shelve(GuestLimits.ShelfVideos)
      val removals = removals()
      removals.remove(tapes.first().id)
      repository.addVideo(VideoRef.File("another.mp4"), 1.minutes)

      val restored = removals.restore(tapes.first().id, guest)

      assertEquals(TapeRestore.ShelfFull, restored)
      assertEquals(listOf(tapes.first()), repository.discarded)
    }

  @Test
  fun restore_afterTheOfferEnded_doesNothing() =
    test {
      val tape = shelve(1).single()
      val removals = removals()
      removals.remove(tape.id)
      removals.discard(tape.id)

      assertNull(removals.restore(tape.id, guest))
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
}
