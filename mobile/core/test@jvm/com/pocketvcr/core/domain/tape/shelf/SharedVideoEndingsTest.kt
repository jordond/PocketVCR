package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Offers ending other than by their time: a delete that fails, a holder that has left, a shelf that is cleared.
 */
class SharedVideoEndingsTest : SharedVideoTestBase() {
  private val restoreShut = CompletableDeferred<Unit>()

  private val restoreFailingLate = { shelf: TapeRepository ->
    object : TapeRepository by shelf {
      override suspend fun restore(
        tape: Tape,
        mostOnShelf: Int?,
      ): TapeRestoreOutcome {
        restoreShut.await()
        throw IllegalStateException("disk full")
      }
    }
  }

  private val unwritten = CompletableDeferred<Unit>()
  private val first: VideoRef = VideoRef.Kept("first.mp4")

  private val failingFirstDiscard = { shelf: TapeRepository ->
    object : TapeRepository by shelf {
      override suspend fun discardPart(removed: RemovedPart) =
        if (removed.part.video == first) throw IllegalStateException("disk full") else shelf.discardPart(removed)
    }
  }

  private val putBackFailingLate = { shelf: TapeRepository ->
    object : TapeRepository by shelf {
      override suspend fun restorePart(
        removed: RemovedPart,
        mostOnShelf: Int?,
      ): PartRestoreOutcome {
        unwritten.await()
        throw IllegalStateException("disk full")
      }
    }
  }

  @Test
  fun discard_whoseFirstDeleteFails_leavesNoEndedOfferHoldingAVideo() =
    test(failingFirstDiscard) { rigged ->
      val tape = rigged.tapeOf(other)
      val one = rigged.addTo(tape.id, first)
      val two = rigged.addTo(tape.id, shared)
      val offered =
        listOf(one, two).map { checkNotNull(rigged.parts.takeOff(tape.id, it.id, failed = false)) }

      assertFailsWith<IllegalStateException> { rigged.parts.discard(offered) }

      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
        "still held: ${rigged.rig.onOffer.videos}",
      )
    }

  @Test
  fun putBack_thatFailsAfterTheHolderLeft_isClosedAndDeleted() =
    test(putBackFailingLate) { rigged ->
      val part = rigged.partOffer()
      val scope = this

      supervisorScope {
        val putting = async { rigged.parts.putBack(listOf(part), member) }
        scope.runCurrent()
        rigged.parts.closeAll()
        unwritten.complete(Unit)
        assertFailsWith<IllegalStateException> { putting.await() }
      }
      runCurrent()

      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
        "still held: ${rigged.rig.onOffer.videos}",
      )
      assertEquals(listOf(shared), rigged.rig.copies.deleted)
    }

  @Test
  fun clear_endsEveryOfferSoNothingComesBack() =
    test { rigged ->
      val removed = rigged.tapeOf(shared)
      rigged.tapes.remove(removed.id)

      rigged.rig.repository.clear()
      runCurrent()

      assertTrue(
        rigged.tapes.offered.value
          .isEmpty(),
      )
      assertNull(rigged.tapes.restore(removed.id, member))
      assertTrue(
        rigged.rig.repository.tapes
          .first()
          .isEmpty(),
      )
      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
      )
    }

  @Test
  fun remove_afterTheShelfWasCleared_isOfferedAgain() =
    test { rigged ->
      rigged.tapes.remove(rigged.tapeOf(shared).id)
      rigged.rig.repository.clear()
      runCurrent()

      val later = rigged.tapeOf(other)
      rigged.tapes.remove(later.id)

      assertEquals(listOf(later), rigged.tapes.offered.value)
    }

  @Test
  fun clear_afterATapeWasOfferedAgainDuringAnEarlierClear_endsThatOfferToo() =
    test(restoreFailingLate) { rigged ->
      val removed = rigged.tapeOf(shared)
      rigged.tapes.remove(removed.id)
      val scope = this

      supervisorScope {
        val restoring = async { rigged.tapes.restore(removed.id, member) }
        scope.runCurrent()
        rigged.rig.repository.clear()
        restoreShut.complete(Unit)
        assertFailsWith<IllegalStateException> { restoring.await() }
      }
      assertEquals(listOf(removed), rigged.tapes.offered.value)

      rigged.rig.repository.clear()
      runCurrent()

      assertTrue(
        rigged.tapes.offered.value
          .isEmpty(),
      )
    }
}
