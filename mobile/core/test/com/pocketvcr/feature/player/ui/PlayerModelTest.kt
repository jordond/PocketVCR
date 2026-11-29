package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.ServoSettle
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.BackgroundGrace
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.ui.hardware.deck.TransportButton
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PlayerModelTest : PlayerModelTestBase() {
  @Test
  fun deckSearchingAndSettling_isShownInTheState() =
    test {
      val model = model()

      deck.update { it.copy(transport = Transport.Review, searchRate = -7f, settle = ServoSettle.Search) }
      runCurrent()

      assertEquals(-7f, model.state.value.deck.searchRate)
      assertEquals(ServoSettle.Search, model.state.value.deck.settle)
    }

  @Test
  fun init_playableVideo_insertsItIntoTheDeck() =
    test {
      val model = model()

      assertEquals(listOf<VideoRef>(TapeVideo), deck.inserted)
      assertEquals(Transport.Stopped, model.state.value.deck.transport)
      assertFalse(model.state.value.load.failed)
    }

  @Test
  fun init_unplayableVideo_failsWithoutInserting() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unsupported)

      val model = model()

      assertTrue(deck.inserted.isEmpty())
      assertTrue(model.state.value.load.failed)
    }

  @Test
  fun init_deckCannotLoad_fails() =
    test {
      deck.insertError = MediaError.Unreadable

      val model = model()

      assertTrue(model.state.value.load.failed)
      assertEquals(Transport.Empty, model.state.value.deck.transport)
    }

  @Test
  fun retry_afterFailedLoad_insertsAgain() =
    test {
      deck.insertError = MediaError.Unreadable
      val model = model()
      deck.insertError = null

      model.retry()
      runCurrent()

      assertEquals(listOf<VideoRef>(TapeVideo), deck.inserted)
      assertFalse(model.state.value.load.failed)
    }

  @Test
  fun playbackFails_isReported() =
    test {
      model()

      deck.emit(DeckEvent.Failed(MediaError.Unreadable))
      runCurrent()

      assertEquals(listOf(MediaFailure(MediaError.Unreadable, FailureTrigger.Playback)), crashReporter.failures)
    }

  @Test
  fun playbackFails_showsFailureAndRetryPlays() =
    test {
      val model = model()

      deck.emit(DeckEvent.Failed(MediaError.Unreadable))
      runCurrent()
      assertTrue(model.state.value.load.failed)

      model.retry()
      assertFalse(model.state.value.load.failed)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun transportChanges_showsOsdThenClearsItAfterFourSeconds() =
    test {
      val model = model()

      become(Transport.Playing)
      assertTrue(model.state.value.osd.visible)

      advanceTimeBy(OsdHold - OneTick)
      assertTrue(model.state.value.osd.visible)
      advanceTimeBy(OneTick)
      runCurrent()
      assertFalse(model.state.value.osd.visible)
    }

  @Test
  fun transportChangesAgain_restartsTheOsdTimer() =
    test {
      val model = model()
      become(Transport.Playing)
      advanceTimeBy(3.seconds)

      become(Transport.Paused)
      advanceTimeBy(3.seconds)
      runCurrent()

      assertTrue(model.state.value.osd.visible)
    }

  @Test
  fun winding_keepsOsdForTheRacingCounter() =
    test {
      val model = model()

      become(Transport.Rewind)
      advanceTimeBy(1.minutes)
      runCurrent()

      assertTrue(model.state.value.osd.visible)
    }

  @Test
  fun searching_keepsOsdForTheWholeSearch() =
    test {
      val model = model()

      become(Transport.Cue)
      advanceTimeBy(1.minutes)
      runCurrent()
      assertTrue(model.state.value.osd.visible)

      become(Transport.Playing)
      advanceTimeBy(OsdHold + OneTick)
      assertFalse(model.state.value.osd.visible)
    }

  @Test
  fun toggleDisplay_turnsOn_keepsOsdUpAndIsSaved() =
    test {
      val model = model()
      become(Transport.Playing)

      model.toggleDisplay()
      runCurrent()
      advanceTimeBy(OsdHold + OneTick)

      assertTrue(settings.settings.value.osdAlwaysOn)
      assertTrue(model.state.value.osd.always)
      assertTrue(model.state.value.osdShown)
    }

  @Test
  fun toggleDisplay_turnedBackOff_letsOsdHideAfterFourSeconds() =
    test {
      settings.settings.value = AppSettings(osdAlwaysOn = true)
      val model = model()
      become(Transport.Playing)

      model.toggleDisplay()
      runCurrent()
      assertFalse(settings.settings.value.osdAlwaysOn)
      advanceTimeBy(OsdHold + OneTick)

      assertFalse(model.state.value.osdShown)
    }

  @Test
  fun display_withNoTape_isNotShownEvenWhenAlwaysOn() =
    test {
      settings.settings.value = AppSettings(osdAlwaysOn = true)
      val model = newModel(NoTape)

      assertFalse(model.state.value.osdShown)
    }

  @Test
  fun flashOsd_afterItCleared_showsItAgainForTheUsualTime() =
    test {
      val model = model()
      become(Transport.Playing)
      advanceTimeBy(OsdHold + OneTick)
      assertFalse(model.state.value.osd.visible)

      model.flashOsd()
      assertTrue(model.state.value.osd.visible)
      advanceTimeBy(OsdHold + OneTick)
      assertFalse(model.state.value.osd.visible)
    }

  @Test
  fun firstFrame_whenTheDeckShowsIt_letsAStoppedTapeShowItsFrame() =
    test {
      val model = model()
      become(Transport.Stopped)
      assertFalse(model.state.value.deck.frameShown)

      player.emit(TapePlayerEvent.FirstFrameShown)
      runCurrent()

      assertTrue(model.state.value.deck.frameShown)
    }

  @Test
  fun counter_withinOneSecond_staysOnTheWholeSecond() =
    test {
      val model = model()

      deck.update { it.copy(counter = 12.seconds + 900.milliseconds) }
      runCurrent()

      assertEquals(12.seconds, model.state.value.deck.counter)
    }

  @Test
  fun press_rewindAndFastForward_reachTheDeck() =
    test {
      val model = model()

      model.press(TransportButton.Rewind)
      model.press(TransportButton.FastForward)

      assertEquals(listOf(DeckButton.Rewind, DeckButton.FastForward), pressed)
    }

  @Test
  fun pressPlayPause_whileStopped_plays() =
    test {
      val model = model()
      become(Transport.Stopped)

      model.press(TransportButton.PlayPause)

      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun pressPlayPause_whilePlaying_pauses() =
    test {
      val model = model()
      become(Transport.Playing)

      model.press(TransportButton.PlayPause)

      assertEquals(listOf(DeckButton.Pause), pressed)
    }

  @Test
  fun pressPlayPause_whilePaused_plays() =
    test {
      val model = model()
      become(Transport.Paused)

      model.press(TransportButton.PlayPause)

      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun pressPlayPause_duringSearchOrAWind_plays() =
    test {
      val model = model()

      listOf(Transport.Cue, Transport.Review, Transport.FastForward, Transport.Rewind).forEach { transport ->
        become(transport)
        model.press(TransportButton.PlayPause)
      }

      assertEquals(List(4) { DeckButton.Play }, pressed)
    }

  @Test
  fun hold_duringPlay_sendsThePressWithTheHoldAndLeavesSearchWhenLetGo() =
    test {
      val model = model()
      become(Transport.Playing)

      model.hold(TransportButton.FastForward, held = true)
      assertEquals(listOf(Call.Pressed(DeckButton.FastForward), Call.HeldSearch(true)), deck.calls)

      become(Transport.Cue)
      model.hold(TransportButton.FastForward, held = false)

      assertEquals(
        listOf(Call.Pressed(DeckButton.FastForward), Call.HeldSearch(true), Call.ReleasedSearch),
        deck.calls,
      )
    }

  @Test
  fun hold_duringLatchedSearch_runsFasterAndDropsBackWhenLetGo() =
    test {
      val model = model()
      become(Transport.Review)

      model.hold(TransportButton.Rewind, held = true)
      model.hold(TransportButton.Rewind, held = false)

      assertEquals(listOf<Call>(Call.HeldSearch(true), Call.HeldSearch(false)), deck.calls)
    }

  @Test
  fun hold_letGoBeforeSearchBegins_releasesTheSearchWithoutWaitingForIt() =
    test {
      val model = model()
      become(Transport.Playing)

      model.hold(TransportButton.Rewind, held = true)
      become(Transport.Playing, pending = DeckButton.Rewind)
      model.hold(TransportButton.Rewind, held = false)

      assertEquals(
        listOf(Call.Pressed(DeckButton.Rewind), Call.HeldSearch(true), Call.ReleasedSearch),
        deck.calls,
      )
    }

  @Test
  fun hold_whilePaused_pressesOnceAndLeavesTheRestToTheDeck() =
    test {
      val model = model()
      become(Transport.Paused)

      model.hold(TransportButton.FastForward, held = true)
      model.hold(TransportButton.FastForward, held = false)

      assertEquals(
        listOf(Call.Pressed(DeckButton.FastForward), Call.HeldSearch(true), Call.ReleasedSearch),
        deck.calls,
      )
    }

  @Test
  fun background_whilePlaying_standsTheDeckBy() =
    test {
      val model = model()
      become(Transport.Playing)

      model.background()
      advanceTimeBy(BackgroundGrace + OneTick)

      assertEquals(listOf<Call>(Call.StoodBy), deck.calls)
    }

  @Test
  fun background_duringAWindWithAPlayWaitingOnIt_standsTheDeckBy() =
    test {
      val model = model()
      become(Transport.FastForward)

      model.background()
      advanceTimeBy(BackgroundGrace + OneTick)

      assertEquals(listOf<Call>(Call.StoodBy), deck.calls)
    }

  @Test
  fun background_thenForegroundAtOnce_keepsPlaying() =
    test {
      val model = model()
      become(Transport.Playing)

      model.background()
      model.foreground()
      advanceTimeBy(1.minutes)

      assertEquals(listOf<Call>(Call.EndedStandBy), deck.calls)
    }

  @Test
  fun foreground_afterTheDeckStoodBy_endsTheStandBy() =
    test {
      val model = model()
      become(Transport.Playing)
      model.background()
      advanceTimeBy(1.minutes)

      model.foreground()

      assertEquals(listOf(Call.StoodBy, Call.EndedStandBy), deck.calls)
    }

  @Test
  fun background_whileStopped_pressesNoButton() =
    test {
      val model = model()

      model.background()
      advanceTimeBy(BackgroundGrace + OneTick)

      assertTrue(pressed.isEmpty())
    }

  @Test
  fun background_graceExpiresWhileWinding_quietsFeedback() =
    test {
      val model = model()
      become(Transport.FastForward)

      model.background()
      advanceTimeBy(BackgroundGrace + OneTick)

      assertEquals(1, feedback.quiets)
    }

  @Test
  fun background_returnsWithinGrace_doesNotQuiet() =
    test {
      val model = model()
      become(Transport.Playing)

      model.background()
      model.foreground()
      advanceTimeBy(1.minutes)

      assertEquals(0, feedback.quiets)
    }

  @Test
  fun close_withoutEject_quietsFeedback() =
    test {
      newModel(NoTape)
      runCurrent()

      assertEquals(1, feedback.quiets)
    }

  @Test
  fun eject_normal_doesNotQuietFeedback() =
    test {
      val model = model()

      model.eject()
      runCurrent()

      assertEquals(0, feedback.quiets)
      assertTrue(player.closed)
    }

  @Test
  fun foreground_afterBackgroundGrace_resumesFeedback() =
    test {
      val model = model()
      become(Transport.Playing)
      val before = feedback.resumes

      model.background()
      advanceTimeBy(BackgroundGrace + OneTick)
      model.foreground()

      assertEquals(before + 1, feedback.resumes)
    }

  @Test
  fun load_afterAQuietClose_resumesFeedback() =
    test {
      feedback.quiet()

      model()

      assertEquals(1, feedback.resumes)
    }

  @Test
  fun eject_ejectsThenClosesThePlayerAndReports() =
    test {
      val model = model()

      model.eject()
      model.eject()
      runCurrent()

      assertEquals(listOf(DeckButton.Eject), pressed)
      assertTrue(player.closed)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
    }

  @Test
  fun init_playableVideo_takesThePictureShapeFromTheVideo() =
    test {
      val model = model()

      assertEquals(1920f / 1080f, model.state.value.tape.pictureAspect)
    }
}
