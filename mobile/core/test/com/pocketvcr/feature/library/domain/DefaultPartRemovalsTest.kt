package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.PartRestore
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.tape
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefaultPartRemovalsTest {
  private val repository = FakeTapeRepository()
  private val prepare = FakePrepareParts()
  private val member = Standing(hasCard = true)

  private fun test(body: suspend TestScope.() -> Unit) = runTest { body() }

  private fun TestScope.removals() = DefaultPartRemovals(repository, prepare, backgroundScope)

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

      assertEquals(mapOf(PartRestore.AlreadyOnTape to 1), unsaid)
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
}
