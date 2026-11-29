package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.RemovedTape
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class SharedVideoHoldsTest : SharedVideoTestBase() {
  private val removalShut = CompletableDeferred<Unit>()
  private var shutAfter: TapeId? = null

  // Holds a removal open after the repository has taken the tape off, outside its lock.
  private val shutRemovals = { shelf: TapeRepository ->
    object : TapeRepository by shelf {
      override suspend fun remove(
        id: TapeId,
        held: (List<VideoRef>) -> Unit,
      ): RemovedTape? = shelf.remove(id, held).also { if (id == shutAfter) removalShut.await() }
    }
  }

  private val failingRestores = { shelf: TapeRepository ->
    object : TapeRepository by shelf {
      override suspend fun restore(
        tape: Tape,
        mostOnShelf: Int?,
      ): TapeRestoreOutcome = throw IllegalStateException("disk full")

      override suspend fun restorePart(
        removed: RemovedPart,
        mostOnShelf: Int?,
      ): PartRestoreOutcome = throw IllegalStateException("disk full")
    }
  }

  @Test
  fun restore_thatFails_keepsItsHoldAndIsDeletedOnceWhenItLapses() =
    test(failingRestores) { rigged ->
      val kept = rigged.tapeOf(shared)
      val gone = rigged.tapeOf(shared)
      rigged.tapes.remove(kept.id)
      rigged.tapes.remove(gone.id)

      assertFailsWith<IllegalStateException> { rigged.tapes.restore(kept.id, member) }
      rigged.tapes.discard(gone.id)
      rigged.assertSharedKept()

      advanceTimeBy(TapeLimits.UndoWindow + 1.milliseconds)
      runCurrent()

      assertEquals(listOf(shared), rigged.rig.copies.deleted)
      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
      )
    }

  @Test
  fun putBack_thatFails_keepsItsHoldAndIsDeletedOnceWhenItsOfferEnds() =
    test(failingRestores) { rigged ->
      val part = rigged.partOffer()
      val gone = rigged.tapeOf(shared)
      rigged.tapes.remove(gone.id)

      assertFailsWith<IllegalStateException> { rigged.parts.putBack(listOf(part), member) }
      rigged.tapes.discard(gone.id)
      rigged.assertSharedKept()

      rigged.parts.discard(listOf(part))

      assertEquals(listOf(shared), rigged.rig.copies.deleted)
      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
      )
    }

  @Test
  fun restore_refusedAsTheShelfIsFull_releasesItsHold() =
    test { rigged ->
      val refused = rigged.tapeOf(shared)
      rigged.tapes.remove(refused.id)
      repeat(6) { rigged.tapeOf(VideoRef.Kept("filler-$it.mp4")) }

      val restored = rigged.tapes.restore(refused.id, Standing())

      assertEquals(TapeRestoreOutcome.ShelfFull, restored)
      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
      )
      assertEquals(listOf(shared), rigged.rig.copies.deleted)
    }

  @Test
  fun putBack_refusedAsTheTapeIsFull_releasesItsHold() =
    test { rigged ->
      val part = rigged.partOffer()
      repeat(TapeLimits.MostVideos - 1) { rigged.addTo(part.tape, VideoRef.Kept("filler-$it.mp4")) }

      val unsaid = rigged.parts.putBack(listOf(part), member)

      assertEquals(mapOf(PartRestoreOutcome.TapeFull to 1), unsaid)
      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
      )
      assertEquals(listOf(shared), rigged.rig.copies.deleted)
    }

  @Test
  fun putBack_refusedAsTheVideoIsOnTheTapeAgain_releasesItsHold() =
    test { rigged ->
      // A kept video is never matched to another, so only a device one is ever on a tape already.
      val device = VideoRef.Uri("content://media/7")
      val part = rigged.partOffer(device)
      rigged.addTo(part.tape, device)

      val unsaid = rigged.parts.putBack(listOf(part), member)

      assertEquals(mapOf(PartRestoreOutcome.AlreadyOnTape to 1), unsaid)
      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
      )
      rigged.assertSharedKept()
    }

  @Test
  fun putBack_restored_leavesTheVideoToALaterDiscard() =
    test { rigged ->
      val part = rigged.partOffer()
      rigged.parts.putBack(listOf(part), member)
      assertTrue(
        rigged.rig.onOffer.videos
          .isEmpty(),
      )

      val again = checkNotNull(rigged.parts.takeOff(part.tape, part.part.id, failed = false))
      rigged.parts.discard(listOf(again))

      assertEquals(listOf(shared), rigged.rig.copies.deleted)
    }

  @Test
  fun partCloseAll_whileATapeOfTheSameVideoIsOnOffer_keepsWhatThatTapeNeeds() =
    test { rigged ->
      rigged.partOffer()
      val kept = rigged.tapeOf(shared)
      rigged.tapes.remove(kept.id)

      rigged.parts.closeAll()
      runCurrent()

      assertEquals(TapeRestoreOutcome.Restored, rigged.tapes.restore(kept.id, member))
      rigged.assertSharedKept()
    }

  @Test
  fun discard_ofATapeWithTheVideoTwice_keepsItForAnotherOffer() =
    test { rigged ->
      val twice = tape(shared, shared, id = "twice")
      rigged.rig.repository.restore(twice, null)
      val single = rigged.tapeOf(shared)
      rigged.tapes.remove(twice.id)
      rigged.tapes.remove(single.id)

      rigged.tapes.discard(twice.id)
      rigged.assertSharedKept()
      rigged.tapes.discard(single.id)

      assertEquals(listOf(shared), rigged.rig.copies.deleted)
    }

  @Test
  fun discard_whileAnotherRemovalOfTheSameVideoIsStillReturning_keepsWhatThatTapeNeeds() =
    test(shutRemovals) { rigged ->
      val gone = rigged.tapeOf(shared)
      val kept = rigged.tapeOf(shared)
      rigged.tapes.remove(gone.id)
      shutAfter = kept.id

      val removing = launch { rigged.tapes.remove(kept.id) }
      runCurrent()
      rigged.tapes.discard(gone.id)
      rigged.assertSharedKept()

      removalShut.complete(Unit)
      removing.join()
      assertEquals(TapeRestoreOutcome.Restored, rigged.tapes.restore(kept.id, member))
      rigged.assertSharedKept()
    }
}
