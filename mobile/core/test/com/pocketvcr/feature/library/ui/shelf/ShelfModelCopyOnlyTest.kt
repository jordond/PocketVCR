package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import com.pocketvcr.testing.collected
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ShelfModelCopyOnlyTest : ShelfModelTestBase() {
  @Test
  fun tapeWhoseVideoIsGoneWithItsCopyHeld_isNotMissingAndPlays() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      copies.store(video, videoInfo(length))
      val model = model()
      val events = collected(model.events)

      model.play(tape.id)
      runCurrent()

      assertTrue(
        model.state.value.missing
          .isEmpty(),
      )
      assertEquals(emptyMap(), model.state.value.goneParts)
      assertNull(model.state.value.asking)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
    }

  @Test
  fun tapeWhoseVideoIsGoneWithItsCopyHeld_saysSoInItsDetailsAndNotOnTheSleeve() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      copies.store(video, videoInfo(length))

      val model = model()

      val summary =
        model.state.value.summaries
          .getValue(tape.id)
      assertEquals(1, summary.copyOnly)
      assertFalse(summary.copyOnlyOutside)
      assertEquals(0, summary.missing)
      assertNull(summary.line)
    }

  @Test
  fun remove_tapeHoldingTheOnlyCopyOfAGoneVideo_saysTheCopyGoesWithIt() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      copies.store(video, videoInfo(length))
      val model = model()

      model.remove(tape.id)
      runCurrent()

      assertEquals(
        listOf(tape.id),
        model.state.value.removed
          .map { it.id },
      )
      assertEquals(setOf(tape.id), model.state.value.lastCopies)
    }

  @Test
  fun remove_tapeWhoseGoneVideoAnotherTapeHolds_saysNothingOfACopy() =
    test {
      val tape = repository.addVideo(video, length)
      repository.addVideo(video, length, reuse = TapeReuse.Never)
      access.gone = setOf(video)
      copies.store(video, videoInfo(length))
      val model = model()

      model.remove(tape.id)
      runCurrent()

      assertEquals(
        listOf(tape.id),
        model.state.value.removed
          .map { it.id },
      )
      assertEquals(emptySet(), model.state.value.lastCopies)
    }

  @Test
  fun tapeWhoseGoneVideoIsHeldUnderALimitedSelection_saysItMayBeOutsideInItsDetails() =
    test {
      val asset = VideoRef.Asset("holiday")
      val tape = repository.addVideo(asset, length)
      access.limited = true
      access.gone = setOf(asset)
      copies.store(asset, videoInfo(length))

      val model = model()

      val summary =
        model.state.value.summaries
          .getValue(tape.id)
      assertEquals(1, summary.copyOnly)
      assertTrue(summary.copyOnlyOutside)
      assertTrue(
        model.state.value.missing
          .isEmpty(),
      )
    }

  @Test
  fun remove_tapeWhoseVideoIsHere_saysNothingOfACopy() =
    test {
      val tape = repository.addVideo(video, length)
      copies.store(video, videoInfo(length))
      val model = model()

      model.remove(tape.id)
      runCurrent()

      assertEquals(emptySet(), model.state.value.lastCopies)
    }
}
