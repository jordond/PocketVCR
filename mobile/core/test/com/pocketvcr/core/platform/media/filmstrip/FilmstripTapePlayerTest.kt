package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.TapePlayerPhase
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.FakeReducedMotion
import com.pocketvcr.testing.playable
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PlaybackError
import dev.jordond.filmstrip.player.SetCompositionResult
import dev.jordond.filmstrip.testing.FakeFilmstrip
import dev.jordond.filmstrip.testing.PlayerCall
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

private val Reclaimed = PlaybackError.Underlying(4006, "Decoder failed")

class FilmstripTapePlayerTest {
  @Test
  fun play_afterAFailure_loadsTheTapeAgainAndPlays() =
    rigged { rig ->
      val loads = rig.fake.compositions.size
      rig.fail()

      rig.player.play()
      runCurrent()

      assertEquals(loads + 1, rig.fake.compositions.size)
      assertEquals(rig.fake.compositions.first(), rig.fake.compositions.last())
      assertEquals(1, rig.plays)
      assertEquals(TapePlayerPhase.Ready, rig.player.state.value.phase)
    }

  @Test
  fun play_whenTheLoadFailsAgain_staysFailed() =
    rigged { rig ->
      rig.fail()
      rig.fake.onSetComposition = { SetCompositionResult.Failure(Reclaimed) }

      rig.player.play()
      runCurrent()

      assertEquals(0, rig.plays)
      assertEquals(TapePlayerPhase.Failed, rig.player.state.value.phase)
    }

  @Test
  fun pause_beforeTheLoadIsDone_doesNotPlay() =
    rigged { rig ->
      rig.fail()

      rig.player.play()
      rig.player.pause()
      runCurrent()

      assertEquals(0, rig.plays)
    }

  @Test
  fun play_withNoFailure_doesNotLoadAgain() =
    rigged { rig ->
      val loads = rig.fake.compositions.size

      rig.player.play()
      runCurrent()

      assertEquals(loads, rig.fake.compositions.size)
      assertEquals(1, rig.plays)
    }

  private fun rigged(body: suspend TestScope.(Rig) -> Unit) =
    runTest {
      val rig = Rig(this)
      try {
        body(rig)
      } finally {
        rig.player.close()
      }
    }

  private class Rig private constructor(
    private val scope: TestScope,
    private val filmstrip: FakeFilmstrip,
    val player: FilmstripTapePlayer,
  ) {
    val fake get() = filmstrip.players.single()
    val plays get() = fake.calls.count { it == PlayerCall.Play }

    fun fail() {
      fake.fail(Reclaimed)
      scope.runCurrent()
    }

    companion object {
      suspend operator fun invoke(scope: TestScope): Rig {
        val filmstrip = FakeFilmstrip(scope)
        val compositions = CompositionFactory()
        val sources = VideoSourceResolver { MediaSource.ofPath("/videos/a.mp4") }
        val prober =
          object : VideoProber {
            override suspend fun probe(video: VideoRef) = playable(2.minutes)
          }
        val player =
          FilmstripTapePlayer(
            filmstrip,
            compositions,
            sources,
            prober,
            FilmstripSourceSizer(filmstrip),
            FakeReducedMotion(),
            filmstrip,
            ExportLayouts(
              compositions,
              sources,
              prober,
              filmstrip,
              WatermarkOverlays({ null }, prober),
              LeaderFiles({ null }, { null }),
            ),
            scope.backgroundScope,
          )
        assertNull(player.loadClip(VideoRef.File("a")))
        scope.runCurrent()
        return Rig(scope, filmstrip, player)
      }
    }
  }
}
