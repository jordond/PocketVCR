package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/**
 * Checks that of two Undo offers sharing a video, the one that ends first and is deleted for good leaves the other the
 * app's copy of the video and its access, which it needs if it is put back.
 */
class SharedVideoDiscardTest : SharedVideoTestBase() {
  @Test
  fun tapeDiscard_beforeTheUndoOfATapeOfTheSameVideo_keepsWhatThatTapeNeeds() =
    test { rigged ->
      val kept = rigged.tapeOf(shared)
      val other = rigged.tapeOf(shared)
      rigged.tapes.remove(kept.id)
      rigged.tapes.remove(other.id)

      rigged.tapes.discard(other.id)
      val restored = rigged.tapes.restore(kept.id, member)

      assertEquals(TapeRestoreOutcome.Restored, restored)
      assertEquals(
        listOf(kept.id),
        rigged.rig.repository.tapes
          .first()
          .map { it.id },
      )
      rigged.assertSharedKept()
    }

  @Test
  fun lapse_beforeTheUndoOfATapeOfTheSameVideo_keepsWhatThatTapeNeeds() =
    test { rigged ->
      val other = rigged.tapeOf(shared)
      val kept = rigged.tapeOf(shared)
      rigged.tapes.remove(other.id)
      advanceTimeBy(TapeLimits.UndoWindow / 2)
      rigged.tapes.remove(kept.id)
      advanceTimeBy(TapeLimits.UndoWindow / 2 + 1.milliseconds)
      runCurrent()

      assertEquals(listOf(kept), rigged.tapes.offered.value)
      assertEquals(TapeRestoreOutcome.Restored, rigged.tapes.restore(kept.id, member))
      rigged.assertSharedKept()
    }

  @Test
  fun partDiscard_beforeTheUndoOfATapeOfTheSameVideo_keepsWhatThatTapeNeeds() =
    test { rigged ->
      val kept = rigged.tapeOf(shared)
      val part = rigged.partOffer()
      rigged.tapes.remove(kept.id)

      rigged.parts.discard(listOf(part))
      val restored = rigged.tapes.restore(kept.id, member)

      assertEquals(TapeRestoreOutcome.Restored, restored)
      rigged.assertSharedKept()
    }

  @Test
  fun tapeDiscard_beforeThePutBackOfAPartOfTheSameVideo_keepsWhatThatPartNeeds() =
    test { rigged ->
      val gone = rigged.tapeOf(shared)
      val part = rigged.partOffer()
      rigged.tapes.remove(gone.id)

      rigged.tapes.discard(gone.id)
      val unsaid = rigged.parts.putBack(listOf(part), member)

      assertTrue(unsaid.isEmpty())
      val tape =
        rigged.rig.repository
          .tape(part.tape)
          .first()!!
      assertEquals(listOf(other, shared), tape.parts.map { it.video })
      rigged.assertSharedKept()
    }

  @Test
  fun discard_ofBothOffersOfTheSameVideo_deletesItsCopyAndAccessOnce() =
    test { rigged ->
      val first = rigged.tapeOf(shared)
      val second = rigged.tapeOf(shared)
      rigged.tapes.remove(first.id)
      rigged.tapes.remove(second.id)

      rigged.tapes.discard(second.id)
      rigged.tapes.discard(first.id)

      assertEquals(listOf(shared), rigged.rig.copies.deleted)
      assertEquals(listOf(shared), rigged.rig.access.forgotten)
    }

  @Test
  fun closeAll_withTwoOffersOfTheSameVideo_deletesItsCopyAndAccess() =
    test { rigged ->
      val first = rigged.tapeOf(shared)
      val second = rigged.tapeOf(shared)
      rigged.tapes.remove(first.id)
      rigged.tapes.remove(second.id)

      rigged.tapes.closeAll()
      runCurrent()

      // Both end at once, so each may find the other already released and delete it too.
      assertEquals(
        setOf(shared),
        rigged.rig.copies.deleted
          .toSet(),
      )
      assertEquals(
        setOf(shared),
        rigged.rig.access.forgotten
          .toSet(),
      )
    }

  @Test
  fun putBack_refusedWhileATapeOfTheSameVideoIsOnOffer_keepsWhatThatTapeNeeds() =
    test { rigged ->
      val kept = rigged.tapeOf(shared)
      val part = rigged.partOffer()
      rigged.tapes.remove(kept.id)
      rigged.rig.repository.remove(part.tape)

      val unsaid = rigged.parts.putBack(listOf(part), member)
      val restored = rigged.tapes.restore(kept.id, member)

      assertTrue(unsaid.isEmpty())
      assertEquals(TapeRestoreOutcome.Restored, restored)
      rigged.assertSharedKept()
    }

  @Test
  fun restore_thatPutsATapeBack_leavesTheVideoToTheShelf() =
    test { rigged ->
      val kept = rigged.tapeOf(shared)
      rigged.tapes.remove(kept.id)
      rigged.tapes.restore(kept.id, member)

      rigged.tapes.remove(kept.id)
      rigged.tapes.discard(kept.id)

      assertEquals(listOf(shared), rigged.rig.copies.deleted)
    }
}
