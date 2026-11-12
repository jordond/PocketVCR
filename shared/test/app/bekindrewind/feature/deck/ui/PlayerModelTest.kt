package app.bekindrewind.feature.deck.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSession
import app.bekindrewind.core.domain.deck.FakeDeck
import app.bekindrewind.core.domain.deck.FakeDeck.Call
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.export.FakeExportSession
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.settings.AppSettings
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.FakeTapePlayer
import app.bekindrewind.core.platform.media.FakeVideoProber
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.ui.components.TransportButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Video = VideoRef.File("tape.mp4")
private val TapeLength = 10.minutes
private val Playable =
  ProbeOutcome.Playable(VideoInfo(duration = TapeLength, displaySize = IntSize(1920, 1080), frameRate = 30f))
private val Tick = 1.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val deck = FakeDeck()
  private val player = FakeTapePlayer(duration = TapeLength)
  private val prober = FakeVideoProber(Playable)
  private val settings = FakeSettingsRepository()
  private val repository = FakeTapeRepository()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private val exports = FakeExportSession()
  private var seed = 1984

  private fun TestScope.newModel(): PlayerModel =
    PlayerModel(prober, { DeckSession(deck, player) }, settings, repository, this, { seed }, exports)

  /** The tape has [look] unless it is null, which is a tape never played. */
  private suspend fun TestScope.model(look: VhsLook? = VhsLook()): PlayerModel {
    val id = repository.add(Video, TapeLength).id
    if (look != null) repository.setLook(id, look)
    return newModel().also {
      it.insert(id)
      runCurrent()
    }
  }

  private val stored: Tape
    get() = repository.current.single()

  private fun TestScope.become(
    transport: Transport,
    pending: DeckButton? = null,
  ) {
    deck.become(transport, pending)
    runCurrent()
  }

  private val pressed: List<DeckButton>
    get() = deck.calls.filterIsInstance<Call.Pressed>().map { it.button }

  @Test
  fun deckSearchingAndSettling_isShownInTheState() =
    test {
      val model = model()

      deck.update { it.copy(transport = Transport.Review, searchRate = -7f, settling = true) }
      runCurrent()

      assertEquals(-7f, model.state.value.searchRate)
      assertTrue(model.state.value.settling)
    }

  @Test
  fun setWear_whilePlaying_changesTheLookOnTheDeck() =
    test {
      val model = model()

      model.setWear(0.9f)

      assertEquals(0.9f, model.state.value.look.wear)
      assertEquals(VhsLook(wear = 0.9f), deck.look)
    }

  @Test
  fun setWear_outsideItsRange_isHeldToTheRange() =
    test {
      val model = model()

      model.setWear(1.5f)

      assertEquals(1f, model.state.value.look.wear)
    }

  @Test
  fun setTapeSpeed_afterTheDisplayCleared_showsItAgainWithTheNewSpeed() =
    test {
      val model = model()
      become(Transport.Playing)
      advanceTimeBy(PlayerModel.OsdHold + Tick)
      assertFalse(model.state.value.osdVisible)

      model.setTapeSpeed(TapeSpeed.EP)

      assertTrue(model.state.value.osdVisible)
      assertEquals(TapeSpeed.EP, model.state.value.look.tapeSpeed)
      assertEquals(TapeSpeed.EP, deck.look?.tapeSpeed)

      advanceTimeBy(PlayerModel.OsdHold + Tick)
      assertFalse(model.state.value.osdVisible)
    }

  @Test
  fun setTracking_offCentre_changesTheLookAndShowsItOnTheDisplayForAWhile() =
    test {
      val model = model()

      model.setTracking(0.6f)

      assertEquals(0.6f, deck.look?.tracking)
      assertTrue(model.state.value.trackingShown)

      advanceTimeBy(PlayerModel.TrackingHold + Tick)
      assertFalse(model.state.value.trackingShown)
    }

  @Test
  fun setTracking_closeToCentre_settlesOnCentre() =
    test {
      val model = model()
      model.setTracking(0.6f)

      model.setTracking(-0.03f)

      assertEquals(0f, model.state.value.look.tracking)
      assertEquals(0f, deck.look?.tracking)
    }

  @Test
  fun setShape_fourByThree_showsThePictureAtTheTelevisionsShape() =
    test {
      val model = model()
      assertEquals(16f / 9f, model.state.value.shownAspect)

      model.setShape(PictureShape.FourByThree)

      assertEquals(PictureShape.FourByThree, deck.look?.shape)
      assertEquals(PlayerModel.TelevisionAspect, model.state.value.shownAspect)
    }

  @Test
  fun trackingGraph_acrossTheControl_movesTheMarker() {
    assertEquals("- |.......... +", trackingGraph(-1f))
    assertEquals("- .....|..... +", trackingGraph(0f))
    assertEquals("- ..........| +", trackingGraph(1f))
  }

  @Test
  fun setSound_mono_changesTheLookOnTheDeck() =
    test {
      val model = model()

      model.setSound(TapeSound.Mono)

      assertEquals(TapeSound.Mono, deck.look?.sound)
      assertEquals(TapeSound.Mono, model.state.value.look.sound)
    }

  @Test
  fun resetLook_afterMono_returnsToStereo() =
    test {
      val model = model()
      model.setSound(TapeSound.Mono)

      model.resetLook()

      assertEquals(TapeSound.Stereo, model.state.value.look.sound)
      assertEquals(TapeSound.Stereo, deck.look?.sound)
    }

  @Test
  fun setTvGlass_off_changesTheLookOnTheDeck() =
    test {
      val model = model()

      model.setTvGlass(false)

      assertFalse(model.state.value.look.tvGlass)
      assertEquals(false, deck.look?.tvGlass)
    }

  @Test
  fun resetLook_withDefaultsInSettings_returnsToThoseAndKeepsCentredTracking() =
    test {
      settings.settings.value = AppSettings(tapeSpeed = TapeSpeed.LP, wear = 0.7f)
      val model = model()
      model.setWear(0.1f)
      model.setTracking(0.6f)
      model.setShape(PictureShape.FourByThree)

      model.resetLook()

      assertEquals(VhsLook(wear = 0.7f, tapeSpeed = TapeSpeed.LP), model.state.value.look)
    }

  @Test
  fun resetLook_afterChanges_returnsToTheDefaultLook() =
    test {
      val model = model()
      model.setWear(0.1f)
      model.setTapeSpeed(TapeSpeed.LP)
      model.setTvGlass(false)

      model.resetLook()

      assertEquals(VhsLook(), model.state.value.look)
      assertEquals(VhsLook(), deck.look)
    }

  @Test
  fun pictureControls_enteringFullscreen_closes() =
    test {
      val model = model()
      model.pictureControls(true)
      assertTrue(model.state.value.pictureControls)

      model.fullscreen(true)
      assertFalse(model.state.value.pictureControls)

      model.pictureControls(true)
      assertFalse(model.state.value.pictureControls)
    }

  @Test
  fun init_playableVideo_insertsItIntoTheDeck() =
    test {
      val model = model()

      assertEquals(listOf<VideoRef>(Video), deck.inserted)
      assertEquals(Transport.Stopped, model.state.value.transport)
      assertFalse(model.state.value.failed)
    }

  @Test
  fun init_unplayableVideo_failsWithoutInserting() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unsupported)

      val model = model()

      assertTrue(deck.inserted.isEmpty())
      assertTrue(model.state.value.failed)
    }

  @Test
  fun init_deckCannotLoad_fails() =
    test {
      deck.insertError = MediaError.Unreadable

      val model = model()

      assertTrue(model.state.value.failed)
      assertEquals(Transport.Empty, model.state.value.transport)
    }

  @Test
  fun retry_afterFailedLoad_insertsAgain() =
    test {
      deck.insertError = MediaError.Unreadable
      val model = model()
      deck.insertError = null

      model.retry()
      runCurrent()

      assertEquals(listOf<VideoRef>(Video), deck.inserted)
      assertFalse(model.state.value.failed)
    }

  @Test
  fun playbackFails_showsFailureAndRetryPlays() =
    test {
      val model = model()

      deck.emit(DeckEvent.Failed(MediaError.Unreadable))
      runCurrent()
      assertTrue(model.state.value.failed)

      model.retry()
      assertFalse(model.state.value.failed)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun transportChanges_showsOsdThenClearsItAfterFourSeconds() =
    test {
      val model = model()

      become(Transport.Playing)
      assertTrue(model.state.value.osdVisible)

      advanceTimeBy(PlayerModel.OsdHold - Tick)
      assertTrue(model.state.value.osdVisible)
      advanceTimeBy(Tick)
      runCurrent()
      assertFalse(model.state.value.osdVisible)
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

      assertTrue(model.state.value.osdVisible)
    }

  @Test
  fun winding_keepsOsdForTheRacingCounter() =
    test {
      val model = model()

      become(Transport.Rewind)
      advanceTimeBy(1.minutes)
      runCurrent()

      assertTrue(model.state.value.osdVisible)
    }

  @Test
  fun counter_withinOneSecond_staysOnTheWholeSecond() =
    test {
      val model = model()

      deck.update { it.copy(counter = 12.seconds + 900.milliseconds) }
      runCurrent()

      assertEquals(12.seconds, model.state.value.counter)
    }

  @Test
  fun press_eachTransportButton_reachesTheDeck() =
    test {
      val model = model()

      TransportButton.entries.forEach(model::press)

      assertEquals(
        listOf(DeckButton.Rewind, DeckButton.Stop, DeckButton.Play, DeckButton.Pause, DeckButton.FastForward),
        pressed,
      )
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
  fun background_whilePlaying_pauses() =
    test {
      val model = model()
      become(Transport.Playing)

      model.background()
      advanceTimeBy(PlayerModel.BackgroundGrace + Tick)

      assertEquals(listOf(DeckButton.Pause), pressed)
    }

  @Test
  fun background_thenForegroundAtOnce_keepsPlaying() =
    test {
      val model = model()
      become(Transport.Playing)

      model.background()
      model.foreground()
      advanceTimeBy(1.minutes)

      assertTrue(deck.calls.isEmpty())
    }

  @Test
  fun background_whileStopped_leavesTheDeckAlone() =
    test {
      val model = model()

      model.background()
      advanceTimeBy(PlayerModel.BackgroundGrace + Tick)

      assertTrue(deck.calls.isEmpty())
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
  fun tapeEnd_withAutoRewindOff_remindsToRewind() =
    test {
      settings.settings.value = AppSettings(autoRewind = false)
      val model = model()

      deck.update { it.copy(transport = Transport.Stopped, counter = TapeLength, duration = TapeLength) }
      runCurrent()

      assertTrue(model.state.value.rewindReminder)
    }

  @Test
  fun tapeEnd_withAutoRewindOn_doesNotRemind() =
    test {
      val model = model()

      deck.update { it.copy(transport = Transport.Stopped, counter = TapeLength, duration = TapeLength) }
      runCurrent()

      assertFalse(model.state.value.rewindReminder)
    }

  @Test
  fun init_playableVideo_takesThePictureShapeFromTheVideo() =
    test {
      val model = model()

      assertEquals(1920f / 1080f, model.state.value.pictureAspect)
    }

  @Test
  fun fullscreen_withNoInput_hidesTheControlsAfterThreeSeconds() =
    test {
      val model = model()

      model.fullscreen(true)
      assertTrue(model.state.value.fullscreen)
      advanceTimeBy(PlayerModel.ControlsHold - Tick)
      assertTrue(model.state.value.controlsVisible)
      advanceTimeBy(Tick)
      runCurrent()

      assertFalse(model.state.value.controlsVisible)
    }

  @Test
  fun showControls_afterTheyHid_bringsThemBackAndHidesThemAgain() =
    test {
      val model = model()
      model.fullscreen(true)
      advanceTimeBy(PlayerModel.ControlsHold + Tick)

      model.showControls()
      assertTrue(model.state.value.controlsVisible)
      advanceTimeBy(PlayerModel.ControlsHold + Tick)

      assertFalse(model.state.value.controlsVisible)
    }

  @Test
  fun press_inFullscreen_keepsTheControlsForThreeMoreSeconds() =
    test {
      val model = model()
      model.fullscreen(true)
      advanceTimeBy(2.seconds)

      model.press(TransportButton.Pause)
      advanceTimeBy(2.seconds)

      assertTrue(model.state.value.controlsVisible)
    }

  @Test
  fun hold_inFullscreen_keepsTheControlsWhileHeld() =
    test {
      val model = model()
      become(Transport.Playing)
      model.fullscreen(true)

      model.hold(TransportButton.FastForward, held = true)
      advanceTimeBy(1.minutes)

      assertTrue(model.state.value.controlsVisible)
    }

  @Test
  fun controls_outsideFullscreen_neverHide() =
    test {
      val model = model()

      model.showControls()
      advanceTimeBy(1.minutes)

      assertTrue(model.state.value.controlsVisible)
    }

  @Test
  fun back_inFullscreen_leavesFullscreenAndKeepsTheTape() =
    test {
      val model = model()
      model.fullscreen(true)

      model.back()
      runCurrent()

      assertFalse(model.state.value.fullscreen)
      assertTrue(model.state.value.controlsVisible)
      assertTrue(deck.calls.isEmpty())
    }

  @Test
  fun back_onTheTelevision_ejects() =
    test {
      val model = model()

      model.back()
      runCurrent()

      assertEquals(listOf(DeckButton.Eject), pressed)
    }

  @Test
  fun insert_newTape_takesTheSettingsDefaultsAndSavesThem() =
    test {
      settings.update { it.copy(tvGlass = false) }
      val model = model(look = null)

      val look = model.state.value.look
      assertEquals(settings.settings.value.defaultLook(seed = look.seed), look)
      assertEquals(look, stored.look)
      assertEquals(look, deck.look)
    }

  @Test
  fun insert_tapeWithALook_usesItOverTheSettings() =
    test {
      val own = VhsLook(wear = 0.8f, seed = 7)
      val model = model(own)

      assertEquals(own, model.state.value.look)
      assertEquals(own, deck.look)
    }

  @Test
  fun changeLook_isSavedToTheTape() =
    test {
      val model = model()

      model.setWear(0.9f)
      assertNotEquals(0.9f, stored.look?.wear)
      advanceTimeBy(PlayerModel.SaveDelay + Tick)
      runCurrent()

      assertEquals(model.state.value.look, stored.look)
      assertEquals(0.9f, stored.look?.wear)
    }

  @Test
  fun eject_withAnUnsavedLook_savesItFirst() =
    test {
      val model = model()

      model.setWear(0.9f)
      model.eject()
      runCurrent()

      assertEquals(0.9f, stored.look?.wear)
    }

  @Test
  fun play_marksTheTapePlayed_once() =
    test {
      val model = model()
      assertNull(stored.lastPlayedAt)

      become(Transport.Playing)
      assertNotNull(stored.lastPlayedAt)
      repository.now = repository.now + 1.minutes
      become(Transport.Paused)
      become(Transport.Playing)

      assertEquals(Instant.fromEpochMilliseconds(1_700_000_000_000), stored.lastPlayedAt)
      model.eject()
    }

  @Test
  fun eject_atCounterZero_marksTheTapeRewound() =
    test {
      val model = model()
      become(Transport.Playing)

      model.eject()
      runCurrent()

      assertTrue(stored.ejectedRewound)
    }

  @Test
  fun eject_midTape_marksItNotRewound() =
    test {
      val model = model()
      become(Transport.Playing)
      deck.update { it.copy(counter = 90.seconds) }
      runCurrent()

      model.eject()
      runCurrent()

      assertFalse(stored.ejectedRewound)
    }

  @Test
  fun insert_tapeThatIsGone_leavesThePlayer() =
    test {
      val model = newModel()

      model.insert(TapeId("gone"))
      runCurrent()

      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun insert_newTape_takesItsSeedFromTheSource() =
    test {
      seed = 4242

      val model = model(look = null)

      assertEquals(4242, model.state.value.look.seed)
      assertEquals(4242, stored.look?.seed)
    }

  @Test
  fun rename_whilePlaying_pausesTheDeckAndOpensTheLabelMaker() =
    test {
      val model = model()
      become(Transport.Playing)

      model.rename()
      runCurrent()

      assertEquals(listOf(DeckButton.Pause), pressed)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenLabelMaker(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun export_whileSearching_pausesTheDeck() =
    test {
      val model = model()
      become(Transport.Cue)

      model.export()
      runCurrent()

      assertEquals(listOf(DeckButton.Pause), pressed)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenExport(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun export_whileStopped_leavesTheDeckAlone() =
    test {
      val model = model()

      model.export()
      runCurrent()

      assertTrue(pressed.isEmpty())
    }

  @Test
  fun export_withAnUnsavedLook_savesItBeforeOpeningTheExport() =
    test {
      val model = model()
      model.setWear(0.9f)
      assertNotEquals(0.9f, stored.look?.wear)

      model.export()
      assertTrue(
        model.events.value
          .toList()
          .isEmpty(),
      )
      runCurrent()

      assertEquals(0.9f, stored.look?.wear)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenExport(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun exportProgress_ofAnotherTape_opensThatTapesExport() =
    test {
      val model = model()
      val other = TapeId("other")
      exports.current.value = ExportState.Running(other, fraction = 0.3f, remaining = null)
      runCurrent()

      model.exportProgress()
      runCurrent()

      assertEquals(
        0.3f,
        model.state.value.export
          ?.fraction,
      )
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenExport(other)),
        model.events.value.toList(),
      )
    }
}
