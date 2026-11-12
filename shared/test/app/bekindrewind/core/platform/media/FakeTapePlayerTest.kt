package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

private val Video = VideoRef.File("tape.mp4")

class FakeTapePlayerTest {
  @Test
  fun load_readableVideo_isReadyAndPaused() =
    runTest {
      val player = FakeTapePlayer(duration = 5.minutes)

      assertNull(player.load(Video, VhsLook()))

      assertEquals(TapePlayerState(TapePlayerPhase.Ready, duration = 5.minutes), player.state.value)
    }

  @Test
  fun load_failingVideo_reportsTheError() =
    runTest {
      val player = FakeTapePlayer().apply { loadError = MediaError.Unsupported }

      assertEquals(MediaError.Unsupported, player.load(Video, VhsLook()))

      assertEquals(TapePlayerPhase.Failed, player.state.value.phase)
    }

  @Test
  fun endShuttle_enteredFromPlay_resumesPlay() =
    runTest {
      val player = FakeTapePlayer().apply { load(Video, VhsLook()) }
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
      val player = FakeTapePlayer(supportsShuttle = false).apply { load(Video, VhsLook()) }

      player.beginShuttle(3f)

      assertNull(player.state.value.shuttleRate)
    }
}
