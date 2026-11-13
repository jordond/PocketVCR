package app.bekindrewind.feature.deck.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.ExportProgress
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.ui.components.takeover.TakeoverStage
import app.bekindrewind.ui.navigation.PlayerEntry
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
  private fun TestScope.finishConversion() {
    advanceTimeBy(TakeoverStage.Converting.length)
    runCurrent()
  }

  private fun stepped(): Channel<ExportProgress> = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }

  @Test
  fun insert_videoUpTo1080p_playsTheVideoAndMakesNoCopy() =
    test {
      model(entry = PlayerEntry.NewTape)
      finishConversion()

      assertEquals(listOf<VideoRef>(Video), deck.inserted)
      assertTrue(copies.made.isEmpty())
    }

  @Test
  fun insert_largerVideo_makesACopyAndTheDeckPlaysIt() =
    test {
      prober.outcome = Large

      val model = model(entry = PlayerEntry.NewTape)
      finishConversion()

      assertEquals(listOf(stored.id), copies.made)
      assertEquals(listOf(copies.copyOf(stored.id)), deck.inserted)
      assertNull(model.state.value.wait)
    }

  @Test
  fun insert_largerVideo_showsTheProgressAndHoldsTheConversionUntilTheCopyIsMade() =
    test {
      prober.outcome = Large
      val copy = stepped()

      val model = model(entry = PlayerEntry.NewTape)
      assertEquals(PlayerWait(PlayerWait.Reason.Copying, 0f), model.state.value.wait)

      copy.send(ExportProgress.Running(fraction = 0.4f, remaining = null))
      finishConversion()
      assertEquals(PlayerWait(PlayerWait.Reason.Copying, 0.4f), model.state.value.wait)
      assertEquals(TakeoverStage.Converting, model.state.value.takeover)
      assertTrue(deck.inserted.isEmpty())

      copy.send(ExportProgress.Finished(copies.copyOf(stored.id)))
      copy.close()
      runCurrent()
      assertEquals(listOf(copies.copyOf(stored.id)), deck.inserted)
      assertNull(model.state.value.wait)
    }

  @Test
  fun insert_tapeWithACopy_playsItAndMakesNoOther() =
    test {
      prober.outcome = Large
      val id = repository.add(Video, TapeLength).id
      copies.stored[id] = copies.copyOf(id)

      newModel().insert(id)
      runCurrent()

      assertEquals(listOf(copies.copyOf(id)), deck.inserted)
      assertTrue(copies.made.isEmpty())
    }

  @Test
  fun insert_tapeWhoseCopyDoesNotPlay_makesItAgain() =
    test {
      prober.outcome = Large
      val id = repository.add(Video, TapeLength).id
      copies.stored[id] = copies.copyOf(id)
      prober.outcomes[copies.copyOf(id)] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      newModel().insert(id)
      runCurrent()

      assertEquals(listOf(id), copies.deleted)
      assertEquals(listOf(id), copies.made)
      assertEquals(listOf(copies.copyOf(id)), deck.inserted)
    }

  @Test
  fun cancelWait_newTape_takesItOffTheShelfAndLeaves() =
    test {
      prober.outcome = Large
      stepped()
      val model = model(entry = PlayerEntry.NewTape)
      val tape = stored

      model.cancelWait()
      finishConversion()

      assertTrue(repository.current.isEmpty())
      assertEquals(listOf(tape), repository.discarded)
      assertEquals(0, copies.making)
      assertTrue(deck.inserted.isEmpty())
      assertNull(model.state.value.wait)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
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
      val model = model(entry = PlayerEntry.NewTape)

      model.back()
      runCurrent()

      assertTrue(repository.current.isEmpty())
      assertEquals(0, copies.making)
    }

  @Test
  fun insert_copyThatFails_failsWithTheCauseAndInsertsNothing() =
    test {
      prober.outcome = Large
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))

      val model = model(entry = PlayerEntry.NewTape)
      finishConversion()

      assertTrue(model.state.value.failed)
      assertEquals(MediaError.NoSpace, model.state.value.failure)
      assertNull(model.state.value.takeover)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun eject_newTapeWhoseCopyFailed_takesItOffTheShelf() =
    test {
      prober.outcome = Large
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))
      val model = model(entry = PlayerEntry.NewTape)
      finishConversion()
      val tape = stored

      model.eject()
      runCurrent()

      assertTrue(repository.current.isEmpty())
      assertEquals(listOf(tape), repository.discarded)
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

      assertEquals(listOf(stored.id, stored.id), copies.made)
      assertEquals(listOf(copies.copyOf(stored.id)), deck.inserted)
      assertNull(model.state.value.failure)
    }
}
