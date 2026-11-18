package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoLoss
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.ChangeSettle
import com.pocketvcr.feature.library.ui.ShelfModel.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
internal class ShelfModelMissingTest : ShelfModelTestBase() {
  @Test
  fun missing_tapeWhoseVideoIsGone_isMarked() =
    test {
      val gone = repository.addVideo(video, length)
      repository.addVideo(otherVideo, length)
      access.gone = setOf(video)

      val model = model()

      assertEquals(setOf(gone.id), model.state.value.missing)
    }

  @Test
  fun rename_doesNotAskAgainWhichVideosAreMissing() =
    test {
      val tape = repository.addVideo(video, length)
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
      val tape = repository.addVideo(video, length)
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
      val tape = repository.addVideo(video, length)
      val model = model()
      access.gone = setOf(video)

      model.addVideo()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
    }

  @Test
  fun resume_asksAgainWhichVideosAreMissing() =
    test {
      val tape = repository.addVideo(video, length)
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
      val tape = repository.addVideo(video, length)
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
      val tape = repository.addVideo(asset, length)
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
      val tape = repository.addVideo(asset, length)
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
      val tape = repository.addVideo(listed, length)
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
      val tape = repository.addVideo(kept, length)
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
      repository.addVideo(asset, length)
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
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      val model = model()
      val events = eventsOf(model)
      model.play(tape.id)

      model.remove(tape.id)
      runCurrent()

      assertNull(model.state.value.asking)
      assertEquals(listOf(tape), model.state.value.removed)
      assertTrue(events.isEmpty())
    }

  private val thirdVideo = VideoRef.File("third.mp4")

  private suspend fun severalVideos(): Tape {
    val tape = repository.addVideo(video, length)
    repository.addParts(tape.id, listOf(NewPart(otherVideo, length, null), NewPart(thirdVideo, length, null)))
    return repository.current.single { it.id == tape.id }
  }

  private fun Tape.partOf(video: VideoRef): PartId = parts.first { it.video == video }.id

  @Test
  fun goneParts_tapeOfOneWhoseVideoIsGone_holdsThatPart() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)

      val model = model()

      assertEquals(mapOf(tape.id to setOf(tape.parts.single().id)), model.state.value.goneParts)
      assertEquals(VideoLoss.All, model.state.value.lossOf(tape))
    }

  @Test
  fun goneParts_noVideoGone_isEmpty() =
    test {
      val tape = severalVideos()

      val model = model()

      assertEquals(emptyMap(), model.state.value.goneParts)
      assertEquals(VideoLoss.None, model.state.value.lossOf(tape))
    }

  @Test
  fun goneParts_someVideosGone_tapeIsNotMissingAndOpens() =
    test {
      val tape = severalVideos()
      access.gone = setOf(otherVideo)
      val model = model()
      val events = eventsOf(model)

      model.play(tape.id)
      runCurrent()

      assertEquals(mapOf(tape.id to setOf(tape.partOf(otherVideo))), model.state.value.goneParts)
      assertEquals(VideoLoss.Some(gone = 1, of = 3), model.state.value.lossOf(tape))
      assertTrue(
        model.state.value.missing
          .isEmpty(),
      )
      assertNull(model.state.value.asking)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
    }

  @Test
  fun goneParts_allVideosGone_tapeIsMissingAndAsks() =
    test {
      val tape = severalVideos()
      access.gone = setOf(video, otherVideo, thirdVideo)
      val model = model()
      val events = eventsOf(model)

      model.play(tape.id)
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
      assertEquals(
        tape.parts.map { it.id }.toSet(),
        model.state.value.goneParts
          .getValue(tape.id),
      )
      assertEquals(VideoLoss.All, model.state.value.lossOf(tape))
      assertTrue(events.isEmpty())
      assertEquals(tape, model.state.value.asking)
    }

  @Test
  fun resume_aVideoOfSeveralGoesAndComesBack_updatesTheMap() =
    test {
      val tape = severalVideos()
      val model = model()
      access.gone = setOf(thirdVideo)

      model.resume()
      runCurrent()
      assertEquals(mapOf(tape.id to setOf(tape.partOf(thirdVideo))), model.state.value.goneParts)

      access.gone = emptySet()
      model.resume()
      runCurrent()
      assertEquals(emptyMap(), model.state.value.goneParts)
    }

  @Test
  fun goneParts_everyPartsVideoIsAsked() =
    test {
      severalVideos()

      model()

      assertEquals(setOf(video, otherVideo, thirdVideo), access.asked.last().toSet())
    }

  @Test
  fun outsideParts_limitedLibrary_namesTheGoneVideosThatMayBeOutside() =
    test {
      val asset = VideoRef.Asset("A1")
      val tape = repository.addVideo(video, length)
      repository.addParts(tape.id, listOf(NewPart(asset, length, null)))
      val stored = repository.current.single()
      access.gone = setOf(asset)
      access.limited = true

      val model = model()

      assertEquals(mapOf(tape.id to setOf(stored.partOf(asset))), model.state.value.outsideParts)
      assertTrue(
        model.state.value.outside
          .isEmpty(),
      )
    }

  @Test
  fun missing_anUnrelatedStateChange_keepsTheSameSet() =
    test {
      repository.addVideo(video, length)
      access.gone = setOf(video)
      val model = model()
      val before = model.state.value.missing
      val tape =
        model.state.value.tapes
          .single()

      exports.current.value = ExportState.Running(tape.id, fraction = 0.25f, remaining = null)
      runCurrent()

      assertEquals(
        tape.id,
        model.state.value.export
          ?.tape,
      )
      assertSame(before, model.state.value.missing)
    }
}
