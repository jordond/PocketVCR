package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

private val Video = VideoRef.File("tape.mp4")
private val Parts = listOf(PartToPlay.original(wholeVideo(PartId("p"), Video, 1.minutes)))

class FakeTapePlayerTest {
  @Test
  fun load_readableVideo_isReadyAndPaused() =
    runTest {
      val player = FakeTapePlayer(duration = 5.minutes)

      assertNull(player.load(Parts, PictureRatio(16, 9), VhsLook()))

      assertEquals(TapePlayerState(TapePlayerPhase.Ready, duration = 5.minutes), player.state.value)
    }

  @Test
  fun load_failingVideo_reportsTheError() =
    runTest {
      val player = FakeTapePlayer().apply { loadError = MediaError.Unsupported }

      assertEquals(MediaError.Unsupported, player.load(Parts, PictureRatio(16, 9), VhsLook()))

      assertEquals(TapePlayerPhase.Failed, player.state.value.phase)
    }

  @Test
  fun endShuttle_enteredFromPlay_resumesPlay() =
    runTest {
      val player = FakeTapePlayer().apply { load(Parts, PictureRatio(16, 9), VhsLook()) }
      player.play()

      player.beginShuttle(-3f)
      assertEquals(-3f, player.state.value.shuttleRate)
      player.endShuttle()

      assertEquals(true, player.state.value.playing)
      assertNull(player.state.value.shuttleRate)
    }

  @Test
  fun beginShuttle_unsupported_doesNothing() =
    runTest {
      val player = FakeTapePlayer(supportsShuttle = false).apply { load(Parts, PictureRatio(16, 9), VhsLook()) }

      player.beginShuttle(3f)

      assertNull(player.state.value.shuttleRate)
    }
}
