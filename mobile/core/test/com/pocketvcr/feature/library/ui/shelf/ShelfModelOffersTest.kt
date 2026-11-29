package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.tape.TapeLimits
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

internal class ShelfModelOffersTest : ShelfModelTestBase() {
  @Test
  fun closeOffers_tapesRemovedAndNotPutBack_discardsEachOnce() =
    test {
      val first = repository.addVideo(video, length)
      val second = repository.addVideo(otherVideo, length)
      val model = model()
      model.remove(first.id)
      runCurrent()
      model.remove(second.id)
      runCurrent()

      model.closeOffers()
      model.closeOffers()
      runCurrent()

      assertEquals(listOf(first, second), repository.discarded)
    }

  @Test
  fun removed_untilTheUndoWindowEnds_isOfferedThenDiscarded() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.remove(tape.id)
      runCurrent()

      advanceTimeBy(TapeLimits.UndoWindow - 1.milliseconds)
      assertEquals(listOf(tape), model.state.value.removed)
      assertTrue(repository.discarded.isEmpty())

      advanceTimeBy(2.milliseconds)
      assertTrue(
        model.state.value.removed
          .isEmpty(),
      )
      assertEquals(listOf(tape), repository.discarded)
    }

  @Test
  fun restore_withinTheWindow_endsTheOfferAndNeverDiscards() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.remove(tape.id)
      runCurrent()

      model.restore(tape)
      runCurrent()
      advanceTimeBy(TapeLimits.UndoWindow * 2)

      assertTrue(
        model.state.value.removed
          .isEmpty(),
      )
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun closeOffers_tapeRestoredFirst_keepsIt() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.remove(tape.id)
      runCurrent()
      model.restore(tape)
      runCurrent()

      model.closeOffers()
      runCurrent()

      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun lapse_tapeRestoredFirst_discardsNothing() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.remove(tape.id)
      runCurrent()
      model.restore(tape)
      runCurrent()

      advanceTimeBy(TapeLimits.UndoWindow * 2)

      assertTrue(repository.discarded.isEmpty())
    }
}
