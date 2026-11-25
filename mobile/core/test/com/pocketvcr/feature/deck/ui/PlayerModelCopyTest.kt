package com.pocketvcr.feature.deck.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.crash.FailureTrigger
import com.pocketvcr.core.domain.crash.MediaFailure
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PlayedFile
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.ui.components.takeover.TakeoverStage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Large =
  ProbeOutcome.Playable(VideoInfo(duration = TapeLength, displaySize = IntSize(3840, 2160), frameRate = 30f))

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelCopyTest : PlayerModelTestBase() {
  private fun stepped(): Channel<ExportProgress> = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }

  @Test
  fun insert_videoUpTo1080p_playsTheVideoAndMakesNoCopy() =
    test {
      model()
      runCurrent()

      assertEquals(listOf<VideoRef>(Video), deck.inserted)
      assertTrue(copies.made.isEmpty())
    }

  @Test
  fun insert_largerVideo_makesACopyAndTheDeckPlaysIt() =
    test {
      prober.outcome = Large

      val model = model()
      runCurrent()

      assertEquals(listOf<VideoRef>(Video), copies.made)
      assertEquals(listOf(copies.copyOf(Video)), deck.inserted)
      assertNull(model.state.value.wait)
    }

  @Test
  fun insert_videoPlayedAsItIs_tellsTheDeckItIsTheOriginal() =
    test {
      model()
      runCurrent()

      assertEquals(listOf<PlayedFile>(PlayedFile.Original), deck.insertedFiles)
    }

  @Test
  fun insert_largerVideo_tellsTheDeckTheSizeItFoundForTheCopyItMade() =
    test {
      prober.outcome = Large
      prober.outcomes[copies.copyOf(Video)] = ProbeOutcome.Playable(VideoInfo(TapeLength, IntSize(1920, 1080), 30f))

      model()
      runCurrent()

      assertEquals(listOf<PlayedFile>(PlayedFile.Copy(IntSize(1920, 1080))), deck.insertedFiles)
    }

  @Test
  fun insert_tapeWithAStoredCopy_givesTheDeckTheCopysOwnSize() =
    test {
      prober.outcome = Large
      val id = repository.addVideo(Video, TapeLength, displaySize = Large.info.displaySize).id
      copies.store(Video, Large.info)
      prober.outcomes[copies.copyOf(Video)] =
        ProbeOutcome.Playable(VideoInfo(TapeLength, IntSize(1920, 1080), 30f))

      newModel().insert(id)
      runCurrent()

      assertEquals(listOf<PlayedFile>(PlayedFile.Copy(IntSize(1920, 1080))), deck.insertedFiles)
    }

  @Test
  fun insert_partWithNoStoredSize_storesTheOriginalsProbedSizeAndNotTheCopys() =
    test {
      prober.outcome = Large
      val id = repository.addVideo(Video, TapeLength).id
      copies.store(Video, Large.info)
      prober.outcomes[copies.copyOf(Video)] =
        ProbeOutcome.Playable(VideoInfo(TapeLength, IntSize(1920, 1080), 30f))

      newModel().insert(id)
      runCurrent()

      assertEquals(
        IntSize(3840, 2160),
        repository.current
          .single()
          .parts
          .single()
          .displaySize,
      )
    }

  @Test
  fun insert_largerVideo_showsTheCopysProgressAndHoldsTheTapeUntilItIsMade() =
    test {
      prober.outcome = Large
      val copy = stepped()

      val model = model()
      assertEquals(PlayerWait(PlayerWait.Reason.Copying, 0f), model.state.value.wait)

      copy.send(ExportProgress.Running(fraction = 0.4f, remaining = null))
      runCurrent()
      assertEquals(PlayerWait(PlayerWait.Reason.Copying, 0.4f), model.state.value.wait)
      assertEquals(TakeoverStage.Seating, model.state.value.takeover)
      assertTrue(deck.inserted.isEmpty())

      copy.send(ExportProgress.Finished(copies.copyOf(Video)))
      copy.close()
      runCurrent()
      assertEquals(listOf(copies.copyOf(Video)), deck.inserted)
      assertNull(model.state.value.wait)
    }

  @Test
  fun insert_tapeWithACopy_playsItAndMakesNoOther() =
    test {
      prober.outcome = Large
      val id = repository.addVideo(Video, TapeLength).id
      copies.store(Video, Large.info)

      newModel().insert(id)
      runCurrent()

      assertEquals(listOf(copies.copyOf(Video)), deck.inserted)
      assertTrue(copies.made.isEmpty())
    }

  @Test
  fun insert_tapeWhoseCopyDoesNotPlay_makesItAgain() =
    test {
      prober.outcome = Large
      val id = repository.addVideo(Video, TapeLength).id
      copies.store(Video, Large.info)
      prober.outcomes[copies.copyOf(Video)] = ProbeOutcome.Unplayable(MediaError.Unreadable)
      val remade = stepped()

      newModel().insert(id)
      runCurrent()
      prober.outcomes.remove(copies.copyOf(Video))
      remade.send(ExportProgress.Finished(copies.copyOf(Video)))
      remade.close()
      runCurrent()

      assertEquals(listOf<VideoRef>(Video), copies.deleted)
      assertEquals(listOf<VideoRef>(Video), copies.made)
      assertEquals(listOf(copies.copyOf(Video)), deck.inserted)
    }

  @Test
  fun cancelWait_tapeFromTheShelf_keepsTheTape() =
    test {
      prober.outcome = Large
      stepped()
      val model = model()

      model.cancelWait()
      runCurrent()

      assertEquals(1, repository.current.size)
      assertTrue(repository.discarded.isEmpty())
      assertEquals(0, copies.making)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
    }

  @Test
  fun cancelWait_withNoCopyBeingMade_doesNothing() =
    test {
      val model = model()

      model.cancelWait()
      runCurrent()

      assertEquals(1, repository.current.size)
      assertTrue(model.events.value.isEmpty())
    }

  @Test
  fun back_whileTheCopyIsMade_cancelsIt() =
    test {
      prober.outcome = Large
      stepped()
      val model = model()

      model.back()
      runCurrent()

      assertEquals(0, copies.making)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
    }

  @Test
  fun insert_copyThatFails_failsWithTheCauseAndInsertsNothing() =
    test {
      prober.outcome = Large
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))

      val model = model()
      runCurrent()

      assertTrue(model.state.value.failed)
      assertEquals(MediaError.NoSpace, model.state.value.failure)
      assertNull(model.state.value.takeover)
      assertTrue(deck.inserted.isEmpty())
      assertEquals(listOf(MediaFailure(MediaError.NoSpace, FailureTrigger.Playback)), crashReporter.failures)
    }

  @Test
  fun eject_shelfTapeWhoseCopyFailed_keepsTheTape() =
    test {
      prober.outcome = Large
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))
      val model = model()

      model.eject()
      runCurrent()

      assertEquals(1, repository.current.size)
    }

  @Test
  fun retry_afterTheCopyFailed_makesItAgainAndClearsTheCause() =
    test {
      prober.outcome = Large
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))
      val model = model()
      copies.script = null

      model.retry()
      runCurrent()

      assertEquals(listOf<VideoRef>(Video, Video), copies.made)
      assertEquals(listOf(copies.copyOf(Video)), deck.inserted)
      assertNull(model.state.value.failure)
    }
}
