package app.bekindrewind.feature.deck.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.DownloadProgress
import app.bekindrewind.core.platform.files.PendingVideo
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

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelDownloadTest : PlayerModelTestBase() {
  private fun TestScope.finishConversion() {
    advanceTimeBy(TakeoverStage.Converting.length)
    runCurrent()
  }

  private fun inCloud(): Channel<DownloadProgress> {
    downloads.pending[Video] = PendingVideo(TapeLength)
    return Channel<DownloadProgress>(Channel.UNLIMITED).also { downloads.live = it }
  }

  @Test
  fun insert_videoOnTheDevice_downloadsNothing() =
    test {
      val model = model(entry = PlayerEntry.NewTape)
      finishConversion()

      assertTrue(downloads.downloaded.isEmpty())
      assertNull(model.state.value.wait)
    }

  @Test
  fun insert_videoInTheCloud_showsTheDownloadAndReadsTheVideoOnlyAfterIt() =
    test {
      val download = inCloud()

      val model = model(entry = PlayerEntry.NewTape)
      download.send(DownloadProgress.Running(0.25f))
      finishConversion()

      assertEquals(PlayerWait(PlayerWait.Reason.Downloading, 0.25f), model.state.value.wait)
      assertEquals(TakeoverStage.Converting, model.state.value.takeover)
      assertTrue(prober.probed.isEmpty())
      assertTrue(deck.inserted.isEmpty())

      download.send(DownloadProgress.Finished)
      download.close()
      runCurrent()

      assertNull(model.state.value.wait)
      assertEquals(listOf<VideoRef>(Video), deck.inserted)
    }

  @Test
  fun insert_largeVideoInTheCloud_downloadsThenCopies() =
    test {
      prober.outcome =
        ProbeOutcome.Playable(VideoInfo(duration = TapeLength, displaySize = IntSize(3840, 2160), frameRate = 30f))
      downloads.pending[Video] = PendingVideo(TapeLength)

      model(entry = PlayerEntry.NewTape)
      finishConversion()

      assertEquals(listOf<VideoRef>(Video), downloads.downloaded)
      assertEquals(listOf(copies.copyOf(stored.id)), deck.inserted)
    }

  @Test
  fun insert_downloadThatFails_failsAndInsertsNothing() =
    test {
      downloads.pending[Video] = PendingVideo(TapeLength)
      downloads.script = listOf(DownloadProgress.Failed)

      val model = model(entry = PlayerEntry.NewTape)
      finishConversion()

      assertTrue(model.state.value.failed)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun cancelWait_duringTheDownloadOfANewTape_stopsItAndTakesTheTapeOffTheShelf() =
    test {
      inCloud()
      val model = model(entry = PlayerEntry.NewTape)

      model.cancelWait()
      finishConversion()

      assertEquals(0, downloads.running)
      assertTrue(repository.current.isEmpty())
      assertTrue(deck.inserted.isEmpty())
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
    }

  @Test
  fun cancelWait_duringTheDownloadOfAShelfTape_keepsTheTape() =
    test {
      inCloud()
      val model = model()

      model.cancelWait()
      runCurrent()

      assertEquals(0, downloads.running)
      assertEquals(1, repository.current.size)
    }
}
