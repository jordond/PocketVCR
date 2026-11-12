package app.bekindrewind.feature.library.ui

import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.ChangeSettle
import app.bekindrewind.feature.library.ui.ShelfModel.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
internal class ShelfModelMissingTest : ShelfModelTestBase() {
  @Test
  fun missing_tapeWhoseVideoIsGone_isMarked() =
    test {
      val gone = repository.add(video, length)
      repository.add(otherVideo, length)
      access.gone = setOf(video)

      val model = model()

      assertEquals(setOf(gone.id), model.state.value.missing)
    }

  @Test
  fun rename_doesNotAskAgainWhichVideosAreMissing() =
    test {
      val tape = repository.add(video, length)
      val model = model()
      val asks = access.asked.size

      repository.rename(tape.id, "Holiday")
      runCurrent()

      assertEquals(
        "Holiday",
        model.state.value.tapes
          .single()
          .name,
      )
      assertEquals(asks, access.asked.size)
    }

  @Test
  fun changes_libraryChanged_rechecksMissingTapes() =
    test {
      val tape = repository.add(video, length)
      val model = model()
      assertTrue(
        model.state.value.missing
          .isEmpty(),
      )
      access.gone = setOf(video)

      library.change()
      advanceTimeBy(ChangeSettle + 1.milliseconds)
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
    }

  @Test
  fun addVideo_accessAnswered_rechecksMissingTapes() =
    test {
      val tape = repository.add(video, length)
      val model = model()
      access.gone = setOf(video)

      model.addVideo()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
    }

  @Test
  fun resume_asksAgainWhichVideosAreMissing() =
    test {
      val tape = repository.add(video, length)
      val model = model()
      assertTrue(
        model.state.value.missing
          .isEmpty(),
      )
      access.gone = setOf(video)

      model.resume()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
    }

  @Test
  fun play_missingTape_asksInsteadOfPlaying() =
    test {
      val tape = repository.add(video, length)
      access.gone = setOf(video)
      val model = model()
      val events = eventsOf(model)

      model.play(tape.id)
      runCurrent()

      assertTrue(events.isEmpty())
      assertEquals(tape, model.state.value.asking)
    }

  @Test
  fun missing_assetWithLimitedLibrary_isOutsideTheSelection() =
    test {
      val asset = VideoRef.Asset("A1")
      val tape = repository.add(asset, length)
      access.gone = setOf(asset)
      access.limited = true
      val model = model()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.outside)
    }

  @Test
  fun missing_assetWithFullLibrary_isNotOutsideTheSelection() =
    test {
      val asset = VideoRef.Asset("A1")
      val tape = repository.add(asset, length)
      access.gone = setOf(asset)
      val model = model()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
      assertEquals(emptySet(), model.state.value.outside)
    }

  @Test
  fun missing_limitedLibraryMediaStoreTape_offersChoose() =
    test {
      val listed = VideoRef.Uri("content://media/external/video/media/42")
      val tape = repository.add(listed, length)
      access.gone = setOf(listed)
      access.limited = true
      val model = model()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.outside)
    }

  @Test
  fun missing_keptCopyWithLimitedLibrary_isNotOutsideTheSelection() =
    test {
      val kept = VideoRef.Kept("copy.mov")
      val tape = repository.add(kept, length)
      access.gone = setOf(kept)
      access.limited = true
      val model = model()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
      assertEquals(emptySet(), model.state.value.outside)
    }

  @Test
  fun recheck_afterTheVideoIsAllowed_clearsMissingAndOutside() =
    test {
      val asset = VideoRef.Asset("A1")
      repository.add(asset, length)
      access.gone = setOf(asset)
      access.limited = true
      val model = model()
      runCurrent()

      access.gone = emptySet()
      model.recheck()
      runCurrent()

      assertEquals(emptySet(), model.state.value.missing)
      assertEquals(emptySet(), model.state.value.outside)
    }

  @Test
  fun remove_missingTapeBeingAskedAbout_removesItAndStopsAsking() =
    test {
      val tape = repository.add(video, length)
      access.gone = setOf(video)
      val model = model()
      val events = eventsOf(model)
      model.play(tape.id)

      model.remove(tape.id)
      runCurrent()

      assertNull(model.state.value.asking)
      assertEquals(listOf<Event>(Event.Removed(tape)), events)
    }
}
