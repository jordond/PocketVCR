package com.pocketvcr.feature.player.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.DownloadProgress
import com.pocketvcr.core.platform.video.PendingVideo
import com.pocketvcr.testing.playable
import com.pocketvcr.ui.takeover.TakeoverStage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerModelDownloadTest : PlayerModelTestBase() {
  private fun inCloud(): Channel<DownloadProgress> {
    downloads.pending[TapeVideo] = PendingVideo(TapeLength)
    return Channel<DownloadProgress>(Channel.UNLIMITED).also { downloads.live = it }
  }

  @Test
  fun insert_videoOnTheDevice_downloadsNothing() =
    test {
      val model = model()
      runCurrent()

      assertTrue(downloads.downloaded.isEmpty())
      assertNull(model.state.value.load.wait)
    }

  @Test
  fun insert_videoInTheCloud_showsTheDownloadAndReadsTheVideoOnlyAfterIt() =
    test {
      val download = inCloud()

      val model = model()
      download.send(DownloadProgress.Running(0.25f))
      runCurrent()

      assertEquals(PlayerWait(PlayerWait.Reason.Downloading, 0.25f), model.state.value.load.wait)
      assertEquals(TakeoverStage.Seating, model.state.value.load.takeover)
      assertTrue(prober.probed.isEmpty())
      assertTrue(deck.inserted.isEmpty())

      download.send(DownloadProgress.Finished)
      download.close()
      runCurrent()

      assertNull(model.state.value.load.wait)
      assertEquals(listOf<VideoRef>(TapeVideo), deck.inserted)
    }

  @Test
  fun insert_largeVideoInTheCloud_downloadsThenCopies() =
    test {
      prober.outcome =
        playable(TapeLength, IntSize(3840, 2160))
      downloads.pending[TapeVideo] = PendingVideo(TapeLength)

      model()
      runCurrent()

      assertEquals(listOf<VideoRef>(TapeVideo), downloads.downloaded)
      assertEquals(listOf(copies.copyOf(TapeVideo)), deck.inserted)
    }

  @Test
  fun insert_downloadThatFails_failsAndInsertsNothing() =
    test {
      downloads.pending[TapeVideo] = PendingVideo(TapeLength)
      downloads.script = listOf(DownloadProgress.Failed)

      val model = model()
      runCurrent()

      assertTrue(model.state.value.load.failed)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun cancelWait_duringTheDownload_stopsItAndKeepsTheTape() =
    test {
      inCloud()
      val model = model()

      model.cancelWait()
      runCurrent()

      assertEquals(0, downloads.running)
      assertEquals(1, repository.current.size)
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
