package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerPhase
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.FakeReducedMotion
import com.pocketvcr.testing.playable
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PlaybackError
import dev.jordond.filmstrip.player.PlaybackEvent
import dev.jordond.filmstrip.player.SetCompositionResult
import dev.jordond.filmstrip.testing.FakeFilmstrip
import dev.jordond.filmstrip.testing.PlayerCall
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

private val Reclaimed = PlaybackError.Underlying(4006, "Decoder failed")

private fun decoderFailed() = PlaybackError.DecoderUnavailable("Decoder failed: c2.rk.avc.decoder: Error 0xe")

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

  @Test
  fun decoderFailure_whilePlaying_loadsAgainAndPlaysWithoutReporting() =
    rigged { rig ->
      rig.player.play()
      runCurrent()
      val loads = rig.fake.compositions.size

      rig.report(decoderFailed())

      assertEquals(loads + 1, rig.fake.compositions.size)
      assertEquals(2, rig.plays)
      assertEquals(TapePlayerPhase.Ready, rig.player.state.value.phase)
      assertEquals(emptyList(), rig.failures)
    }

  @Test
  fun releaseTimeout_loadsAgainWithoutReporting() =
    rigged { rig ->
      val loads = rig.fake.compositions.size

      rig.report(PlaybackError.Underlying(1003, "Player release timed out."))

      assertEquals(loads + 1, rig.fake.compositions.size)
      assertEquals(emptyList(), rig.failures)
    }

  @Test
  fun decoderFailure_whilePaused_loadsAgainAndStaysPaused() =
    rigged { rig ->
      rig.report(decoderFailed())

      assertEquals(0, rig.plays)
      assertEquals(TapePlayerPhase.Ready, rig.player.state.value.phase)
    }

  @Test
  fun decoderFailure_afterTheReload_isReported() =
    rigged { rig ->
      rig.report(decoderFailed())
      val loads = rig.fake.compositions.size

      rig.report(decoderFailed())

      assertEquals(loads, rig.fake.compositions.size)
      assertEquals(listOf<MediaError>(MediaError.Unsupported), rig.failures)
    }

  @Test
  fun decoderFailure_behind_loadsAgainOnlyOnceInFront() =
    rigged { rig ->
      val loads = rig.fake.compositions.size
      rig.foreground.leave()

      rig.report(decoderFailed())
      assertEquals(loads, rig.fake.compositions.size)

      rig.foreground.arrive()
      runCurrent()
      assertEquals(loads + 1, rig.fake.compositions.size)
      assertEquals(emptyList(), rig.failures)
    }

  @Test
  fun pause_whileWaitingToBeInFront_staysPausedAfterTheReload() =
    rigged { rig ->
      rig.player.play()
      runCurrent()
      rig.foreground.leave()
      rig.report(decoderFailed())

      rig.player.pause()
      rig.foreground.arrive()
      runCurrent()

      assertEquals(1, rig.plays)
      assertEquals(TapePlayerPhase.Ready, rig.player.state.value.phase)
    }

  @Test
  fun loadClip_whenTheDecoderFailsOnce_loadsAgain() =
    rigged { rig ->
      var refusals = 1
      rig.fake.onSetComposition = {
        if (refusals-- > 0) SetCompositionResult.Failure(decoderFailed()) else SetCompositionResult.Success(2.minutes)
      }

      assertNull(rig.player.loadClip(VideoRef.File("b")))
    }

  @Test
  fun loadClip_whenTheDecoderKeepsFailing_givesTheError() =
    rigged { rig ->
      rig.fake.onSetComposition = { SetCompositionResult.Failure(decoderFailed()) }

      assertEquals(MediaError.Unsupported, rig.player.loadClip(VideoRef.File("b")))
    }

  @Test
  fun unreadableVideo_isReportedWithoutAReload() =
    rigged { rig ->
      val loads = rig.fake.compositions.size

      rig.report(PlaybackError.SourceUnreadable("gone"))

      assertEquals(loads, rig.fake.compositions.size)
      assertEquals(listOf<MediaError>(MediaError.Unreadable), rig.failures)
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
    val foreground: FakeAppForeground,
  ) {
    val failures = mutableListOf<MediaError>()
    val fake get() = filmstrip.players.single()
    val plays get() = fake.calls.count { it == PlayerCall.Play }

    fun fail() {
      fake.fail(Reclaimed)
      scope.runCurrent()
    }

    /**
     * Fails as a backend does, with the same error as the state and as an event.
     */
    fun report(error: PlaybackError) {
      fake.fail(error)
      fake.emit(PlaybackEvent.Failed(error))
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
        val foreground = FakeAppForeground().apply { arrive() }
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
            foreground,
            scope.backgroundScope,
          )
        assertNull(player.loadClip(VideoRef.File("a")))
        scope.runCurrent()
        val rig = Rig(scope, filmstrip, player, foreground)
        scope.backgroundScope.launch {
          player.events.collect { if (it is TapePlayerEvent.Failed) rig.failures += it.error }
        }
        scope.runCurrent()
        return rig
      }
    }
  }
}
