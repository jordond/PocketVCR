package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.deck.transport.DefaultDeck
import com.pocketvcr.core.model.deck.DeckSettings
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.tape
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
import dev.jordond.filmstrip.player.PlaybackStatus
import dev.jordond.filmstrip.player.SetCompositionResult
import dev.jordond.filmstrip.testing.FakeFilmstrip
import dev.jordond.filmstrip.testing.FakeVideoPlayer
import dev.jordond.filmstrip.testing.PlayerCall
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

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
  fun decoderFailure_asTheAppIsHidden_loadsAgainOnlyOnceShown() =
    rigged { rig ->
      val loads = rig.fake.compositions.size
      rig.foreground.hide()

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

      val loads = rig.fake.compositions.size

      assertNull(rig.player.loadClip(VideoRef.File("b"), startAt = 5.seconds))
      runCurrent()

      assertEquals(loads + 2, rig.fake.compositions.size)
      assertEquals(5.seconds, rig.lastLoad.startAt)
      assertEquals(emptyList(), rig.failures)
    }

  @Test
  fun firstLoad_whenTheDecoderFailsOnce_loadsAgain() =
    rigged(firstFailure = decoderFailed()) { rig ->
      assertEquals(2, rig.fake.compositions.size)
      assertEquals(TapePlayerPhase.Ready, rig.player.state.value.phase)
      assertEquals(emptyList(), rig.failures)
    }

  @Test
  fun decoderFailure_partWayThrough_loadsAgainAtTheSamePlace() =
    rigged { rig ->
      rig.player.seekTo(4.seconds)
      runCurrent()

      rig.report(decoderFailed())

      assertEquals(4.seconds, rig.lastLoad.startAt)
      assertEquals(4.seconds, rig.player.currentPosition())
    }

  @Test
  fun seekTo_whileTheTapeLoadsAgain_isKept() =
    rigged { rig ->
      rig.fake.onSetComposition = {
        rig.player.seekTo(7.seconds)
        // A real player drops a held seek while it prepares.
        rig.fake.setStatus(PlaybackStatus.Preparing)
        SetCompositionResult.Success(2.minutes)
      }

      rig.report(decoderFailed())

      assertEquals(7.seconds, rig.player.currentPosition())
    }

  @Test
  fun decoderFailure_duringASearch_isReportedWithoutAReload() =
    rigged { rig ->
      rig.player.play()
      rig.player.beginShuttle(3f)
      runCurrent()
      val loads = rig.fake.compositions.size

      rig.report(decoderFailed())

      assertEquals(loads, rig.fake.compositions.size)
      assertEquals(listOf<MediaError>(MediaError.Unsupported), rig.failures)
    }

  @Test
  fun beginShuttle_whileWaitingToBeShown_searchesOnceTheTapeIsBack() =
    rigged { rig ->
      rig.player.play()
      runCurrent()
      rig.foreground.leave()
      rig.report(decoderFailed())

      rig.player.beginShuttle(3f)
      rig.foreground.arrive()
      runCurrent()

      assertEquals(3f, rig.player.state.value.shuttleRate)
      assertEquals(1, rig.plays)
    }

  @Test
  fun setLook_whenThePlayerFailsOnce_loadsAgainWithoutReporting() =
    rigged { rig ->
      loadTape(rig)
      var refusals = 1
      rig.fake.onSetComposition = {
        if (refusals-- > 0) {
          val error = PlaybackError.Underlying(7001, "Error processing video frames")
          rig.fake.emit(PlaybackEvent.Failed(error))
          SetCompositionResult.Failure(error)
        } else {
          SetCompositionResult.Success(2.minutes)
        }
      }
      val loads = rig.fake.compositions.size

      assertNull(rig.player.setLook(VhsLook(wear = 0.9f)))
      runCurrent()

      assertEquals(loads + 2, rig.fake.compositions.size)
      assertEquals(emptyList(), rig.failures)
    }

  @Test
  fun setLook_whenThePlayerKeepsFailing_givesTheError() =
    rigged { rig ->
      loadTape(rig)
      rig.fake.onSetComposition = {
        val error = decoderFailed()
        rig.fake.emit(PlaybackEvent.Failed(error))
        SetCompositionResult.Failure(error)
      }
      val loads = rig.fake.compositions.size

      assertEquals(MediaError.Unsupported, rig.player.setLook(VhsLook(wear = 0.9f)))
      runCurrent()

      assertEquals(loads + 2, rig.fake.compositions.size)
      assertEquals(listOf<MediaError>(MediaError.Unsupported), rig.failures)
    }

  @Test
  fun loadClip_whenTheDecoderKeepsFailing_givesTheError() =
    rigged { rig ->
      rig.fake.onSetComposition = {
        val error = decoderFailed()
        rig.fake.emit(PlaybackEvent.Failed(error))
        SetCompositionResult.Failure(error)
      }
      val loads = rig.fake.compositions.size

      assertEquals(MediaError.Unsupported, rig.player.loadClip(VideoRef.File("b")))
      runCurrent()

      assertEquals(loads + 2, rig.fake.compositions.size)
      assertEquals(listOf<MediaError>(MediaError.Unsupported), rig.failures)
    }

  @Test
  fun unreadableVideo_isReportedWithoutAReload() =
    rigged { rig ->
      val loads = rig.fake.compositions.size

      rig.report(PlaybackError.SourceUnreadable("gone"))

      assertEquals(loads, rig.fake.compositions.size)
      assertEquals(listOf<MediaError>(MediaError.Unreadable), rig.failures)
    }

  @Test
  fun release_letsGoOfThePlayerAndKeepsThePlace() =
    rigged { rig ->
      val old = rig.fake
      rig.player.play()
      rig.player.seekTo(4.seconds)
      runCurrent()

      rig.player.release()
      runCurrent()

      assertTrue(old.isClosed)
      assertTrue(rig.player.released)
      assertNull(rig.player.player.value)
      assertEquals(4.seconds, rig.player.currentPosition())
      assertFalse(rig.player.state.value.playing)
    }

  @Test
  fun restore_afterARelease_loadsTheTapeAgainPausedAtThePlace() =
    rigged { rig ->
      val composition = rig.fake.compositions.last()
      rig.player.play()
      rig.player.seekTo(4.seconds)
      runCurrent()
      rig.player.release()
      rig.player.pause()

      assertNull(rig.player.restore())
      runCurrent()

      val restored = rig.filmstrip.players.last()
      assertEquals(2, rig.filmstrip.players.size)
      assertSame(restored, rig.player.player.value)
      assertEquals(composition, restored.compositions.first())
      assertEquals(4.seconds, rig.player.currentPosition())
      assertFalse(rig.player.released)
      assertEquals(0, restored.calls.count { it == PlayerCall.Play })
    }

  @Test
  fun restore_whenTheDecksStandByWasWithdrawn_playsAsTheDeckSays() =
    rigged { rig ->
      val deck = DefaultDeck(rig.player, backgroundScope, testScheduler.timeSource) { DeckSettings(autoPlay = false) }
      val made = tape(VideoRef.File("a"), length = 2.minutes)
      val inserting = async { deck.insert(made.parts.map(PartToPlay::original), made.frame, VhsLook()) }
      advanceTimeBy(8.seconds)
      assertNull(inserting.await())
      deck.play()
      runCurrent()

      deck.standBy()
      rig.player.release()
      deck.endStandBy()
      assertNull(rig.player.restore())
      advanceTimeBy(1.seconds)

      assertEquals(Transport.Playing, deck.state.value.transport)
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun restore_withNothingReleased_makesNoPlayer() =
    rigged { rig ->
      assertNull(rig.player.restore())
      runCurrent()

      assertEquals(1, rig.filmstrip.players.size)
    }

  @Test
  fun release_afterARecoveredFirstLoad_keepsThePlaceItWasAt() =
    rigged(firstFailure = decoderFailed()) { rig ->
      rig.player.seekTo(4.seconds)
      runCurrent()

      rig.player.release()
      assertEquals(4.seconds, rig.player.currentPosition())
      assertNull(rig.player.restore())
      runCurrent()

      assertEquals(4.seconds, rig.player.currentPosition())
    }

  @Test
  fun restore_whenTheNewDecoderFailsOnce_loadsAgainAtThePlaceWithoutReporting() =
    rigged { rig ->
      rig.player.seekTo(4.seconds)
      runCurrent()
      rig.player.release()
      rig.filmstrip.onPreview =
        { composition, _ -> FakeVideoPlayer(this, composition).also { it.fail(decoderFailed()) } }

      assertNull(rig.player.restore())
      runCurrent()

      assertEquals(emptyList(), rig.failures)
      assertEquals(TapePlayerPhase.Ready, rig.player.state.value.phase)
      assertEquals(4.seconds, rig.player.currentPosition())
    }

  @Test
  fun restore_whenTheVideoCannotBeRead_givesTheError() =
    rigged { rig ->
      rig.player.release()
      rig.filmstrip.onPreview = { composition, _ ->
        FakeVideoPlayer(this, composition).also { it.fail(PlaybackError.SourceUnreadable("gone")) }
      }

      assertEquals(MediaError.Unreadable, rig.player.restore())
    }

  @Test
  fun restore_afterALookWasSetWhileReleased_loadsTheNewLook() =
    rigged { rig ->
      loadTape(rig)
      val before = rig.fake.compositions.last()
      rig.player.release()

      assertNull(rig.player.setLook(VhsLook(wear = 0.9f)))
      assertNull(rig.player.restore())
      runCurrent()

      val restored = rig.filmstrip.players.last()
      assertNotEquals(before, restored.compositions.last())
    }

  @Test
  fun release_duringALoad_letsGoOnceTheLoadIsDone() =
    rigged { rig ->
      rig.player.unload()
      rig.filmstrip.onPreview = { composition, _ ->
        FakeVideoPlayer(this, composition).also { it.setStatus(PlaybackStatus.Preparing) }
      }
      val loading = async { rig.player.loadClip(VideoRef.File("b")) }
      runCurrent()
      val loaded = rig.filmstrip.players.last()

      rig.player.release()
      assertFalse(loaded.isClosed)
      loaded.setStatus(PlaybackStatus.Ready)
      runCurrent()

      assertNull(loading.await())
      assertTrue(loaded.isClosed)
      assertTrue(rig.player.released)
      assertNull(rig.player.player.value)
    }

  @Test
  fun restore_twiceAtOnce_makesOnePlayer() =
    rigged { rig ->
      rig.player.release()
      rig.filmstrip.onPreview = { composition, _ ->
        FakeVideoPlayer(this, composition).also { it.setStatus(PlaybackStatus.Preparing) }
      }

      val first = async { rig.player.restore() }
      val second = async { rig.player.restore() }
      runCurrent()
      rig.filmstrip.players
        .last()
        .setStatus(PlaybackStatus.Ready)
      runCurrent()

      assertNull(first.await())
      assertNull(second.await())
      assertEquals(2, rig.filmstrip.players.size)
      assertSame(rig.filmstrip.players.last(), rig.player.player.value)
    }

  @Test
  fun play_whileRestoring_playsOnceThePlayerIsBack() =
    rigged { rig ->
      rig.player.release()
      rig.filmstrip.onPreview = { composition, _ ->
        FakeVideoPlayer(this, composition).also { it.setStatus(PlaybackStatus.Preparing) }
      }
      val restoring = async { rig.player.restore() }
      runCurrent()

      rig.player.play()
      rig.filmstrip.players
        .last()
        .setStatus(PlaybackStatus.Ready)
      runCurrent()

      assertNull(restoring.await())
      assertEquals(
        1,
        rig.filmstrip.players
          .last()
          .calls
          .count { it == PlayerCall.Play },
      )
    }

  @Test
  fun release_whileRestoring_closesTheNewPlayer() =
    rigged { rig ->
      rig.player.release()
      rig.filmstrip.onPreview = { composition, _ ->
        FakeVideoPlayer(this, composition).also { it.setStatus(PlaybackStatus.Preparing) }
      }
      val restoring = async { rig.player.restore() }
      runCurrent()
      val opened = rig.filmstrip.players.last()

      rig.player.release()
      runCurrent()

      assertNull(restoring.await())
      assertTrue(opened.isClosed)
      assertTrue(rig.player.released)
      assertNull(rig.player.player.value)
    }

  @Test
  fun load_whileRestoring_takesThePlaceOfWhatWasKept() =
    rigged { rig ->
      rig.player.release()
      rig.filmstrip.onPreview = { composition, _ ->
        FakeVideoPlayer(this, composition).also { it.setStatus(PlaybackStatus.Preparing) }
      }
      val restoring = async { rig.player.restore() }
      runCurrent()
      val opened = rig.filmstrip.players.last()

      val loading = async { rig.player.loadClip(VideoRef.File("b")) }
      runCurrent()
      val loaded = rig.filmstrip.players.last()
      loaded.setStatus(PlaybackStatus.Ready)
      runCurrent()

      assertNull(loading.await())
      assertNull(restoring.await())
      assertTrue(opened.isClosed)
      assertFalse(rig.player.released)
      assertSame(loaded, rig.player.player.value)
    }

  private suspend fun TestScope.loadTape(rig: Rig) {
    val made = tape(VideoRef.File("a"), length = 2.minutes)
    assertNull(rig.player.load(made.parts.map(PartToPlay::original), made.frame, VhsLook()))
    runCurrent()
  }

  private fun rigged(
    firstFailure: PlaybackError? = null,
    body: suspend TestScope.(Rig) -> Unit,
  ) = runTest {
    val rig = Rig(this, firstFailure)
    try {
      body(rig)
    } finally {
      rig.player.close()
    }
  }

  private class Rig private constructor(
    private val scope: TestScope,
    val filmstrip: FakeFilmstrip,
    val player: FilmstripTapePlayer,
    val foreground: FakeAppForeground,
  ) {
    val failures = mutableListOf<MediaError>()
    val fake get() = filmstrip.players.single()
    val lastLoad get() = fake.calls.last { it is PlayerCall.SetComposition } as PlayerCall.SetComposition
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
      suspend operator fun invoke(
        scope: TestScope,
        firstFailure: PlaybackError?,
      ): Rig {
        val filmstrip = FakeFilmstrip(scope)
        if (firstFailure != null) {
          filmstrip.onPreview = { composition, _ ->
            FakeVideoPlayer(scope, composition).also { it.fail(firstFailure) }
          }
        }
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
