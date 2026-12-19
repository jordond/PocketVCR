package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.VideoLoss
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.ChangeSettle
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import com.pocketvcr.testing.collected
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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
      val events = collected(model.events)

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
  fun resume_afterTheVideoIsAllowed_clearsMissingAndOutside() =
    test {
      val asset = VideoRef.Asset("A1")
      repository.addVideo(asset, length)
      access.gone = setOf(asset)
      access.limited = true
      val model = model()
      runCurrent()

      access.gone = emptySet()
      model.resume()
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
      val events = collected(model.events)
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
      val events = collected(model.events)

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
      val events = collected(model.events)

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

  @Test
  fun findVideo_missingTapeOfOne_closesTheDialogAndOpensThePicker() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      val model = model()
      val events = collected(model.events)
      model.play(tape.id)

      model.findVideo()
      runCurrent()

      assertNull(model.state.value.asking)
      assertEquals(listOf<Event>(Event.FindVideo(tape.id)), events)
    }

  @Test
  fun findVideo_missingTapeOfSeveral_isNotOffered() =
    test {
      val tape = severalVideos()
      access.gone = setOf(video, otherVideo, thirdVideo)
      val model = model()
      val events = collected(model.events)
      model.play(tape.id)

      model.findVideo()
      runCurrent()

      assertEquals(tape, model.state.value.asking)
      assertTrue(events.isEmpty())
    }

  @Test
  fun foundVideo_isPutOnTheTapeWhichIsNoLongerMissing() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      val model = model()
      model.play(tape.id)
      model.findVideo()

      model.foundVideo(tape.id, listOf(thirdVideo))
      runCurrent()

      assertEquals(
        thirdVideo,
        repository.current
          .single()
          .parts
          .single()
          .video,
      )
      assertEquals(emptySet(), model.state.value.missing)
    }

  @Test
  fun foundVideo_thatCannotBeRead_saysSoAndLeavesTheTape() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      prober.outcomes[thirdVideo] = ProbeOutcome.Unplayable(MediaError.Unreadable)
      val model = model()
      model.play(tape.id)
      model.findVideo()

      model.foundVideo(tape.id, listOf(thirdVideo))
      runCurrent()

      assertNotNull(model.state.value.cannotPlay)
      assertEquals(listOf(tape), repository.current)
      assertEquals(setOf(tape.id), model.state.value.missing)
    }

  @Test
  fun foundVideo_ofAnotherLengthForATrimmedTape_saysTheTrimWasCleared() =
    test {
      val tape = repository.addVideo(video, length)
      repository.setTrim(tape.id, tape.parts.single().id, 5.seconds, 20.seconds)
      access.gone = setOf(video)
      prober.outcomes[thirdVideo] = playable(length + 5.seconds)
      val model = model()
      model.play(tape.id)
      model.findVideo()

      model.foundVideo(tape.id, listOf(thirdVideo))
      runCurrent()

      assertEquals(
        true,
        model.state.value.found
          ?.trimCleared,
      )
    }

  @Test
  fun undoFound_leavesTheTapeMissingAgain() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      val model = model()
      model.foundVideo(tape.id, listOf(thirdVideo))
      runCurrent()

      model.undoFound()
      runCurrent()

      assertEquals(listOf(tape), repository.current)
      assertEquals(setOf(tape.id), model.state.value.missing)
      assertNull(model.state.value.found)
    }

  @Test
  fun foundVideo_offersUndoForTheUndoWindow() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)
      val model = model()
      model.foundVideo(tape.id, listOf(thirdVideo))
      runCurrent()
      assertNotNull(model.state.value.found)

      advanceTimeBy(TapeLimits.UndoWindow + 1.milliseconds)
      runCurrent()

      assertNull(model.state.value.found)
      assertEquals(1, repository.discardedReplaced.size)
    }

  @Test
  fun foundVideo_forATapeNoLongerOnTheShelf_changesNothing() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()

      model.foundVideo(TapeId("absent"), listOf(thirdVideo))
      runCurrent()

      assertEquals(listOf(tape), repository.current)
    }

  @Test
  fun foundVideo_inANewModelThatWasNotAskedToFind_isPutOnTheTape() =
    test {
      val tape = repository.addVideo(video, length)
      access.gone = setOf(video)

      model().foundVideo(tape.id, listOf(thirdVideo))
      runCurrent()

      assertEquals(
        thirdVideo,
        repository.current
          .single()
          .parts
          .single()
          .video,
      )
    }
}
