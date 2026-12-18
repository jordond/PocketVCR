package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class PlayerModelTapeTest : PlayerModelTestBase() {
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
      advanceTimeBy(SaveDelay + OneTick)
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
  fun play_whenTheShelfCannotBeRead_isReportedAndTheTapeKeepsPlaying() =
    test {
      val model = model()
      repository.failure = IllegalStateException("The shelf cannot be read")

      become(Transport.Playing)

      assertNull(stored.lastPlayedAt)
      assertTrue(analytics.all<AnalyticsEvent.TapePlayed>().isEmpty())
      assertEquals(Transport.Playing, model.state.value.deck.transport)
      assertFalse(model.state.value.load.failed)
    }

  @Test
  fun insert_tapeThatIsGone_leavesThePlayer() =
    test {
      val model = newModel(TapeId("gone"))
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
  fun rename_whilePlaying_standsTheDeckByAndOpensTheLabelMaker() =
    test {
      val model = model()
      become(Transport.Playing)

      model.rename()
      runCurrent()

      assertEquals(listOf<Call>(Call.StoodBy), deck.calls)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenLabelMaker(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun export_whileSearching_standsTheDeckBy() =
    test {
      val model = model()
      become(Transport.Cue)

      model.export()
      runCurrent()

      assertEquals(listOf<Call>(Call.StoodBy), deck.calls)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenExport(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun export_whileStopped_pressesNoButton() =
    test {
      val model = model()

      model.export()
      runCurrent()

      assertTrue(pressed.isEmpty())
    }

  @Test
  fun export_duringAWindWithAPlayWaitingOnIt_standsTheDeckBy() =
    test {
      val model = model()
      become(Transport.FastForward)

      model.export()
      runCurrent()

      assertEquals(listOf<Call>(Call.StoodBy), deck.calls)
    }

  @Test
  fun rename_duringAWindWithAPlayWaitingOnIt_standsTheDeckBy() =
    test {
      val model = model()
      become(Transport.Rewind)

      model.rename()
      runCurrent()

      assertEquals(listOf<Call>(Call.StoodBy), deck.calls)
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
  fun hidden_standsTheDeckByAndLetsGoOfThePicturesVideos() =
    test {
      val model = model()
      player.loadClip(TapeVideo)

      model.hidden()
      runCurrent()

      assertTrue(player.released)
      assertEquals(listOf<Call>(Call.StoodBy), deck.calls)
    }

  @Test
  fun shown_afterHidden_readsTheVideosAgainAndCoversTheTubeUntilTheFirstFrame() =
    test {
      val model = model()
      player.loadClip(TapeVideo)
      model.hidden()

      model.shown()
      runCurrent()

      assertEquals(1, player.restores)
      assertFalse(player.released)
      assertTrue(model.state.value.deck.pictureAway)
      assertTrue(pressed.isEmpty())
      player.emit(TapePlayerEvent.FirstFrameShown)
      runCurrent()
      assertFalse(model.state.value.deck.pictureAway)
    }

  @Test
  fun shown_whenTheVideosCannotBeReadAgain_fails() =
    test {
      val model = model()
      player.loadClip(TapeVideo)
      player.restoreError = MediaError.Unreadable
      model.hidden()

      model.shown()
      runCurrent()

      assertTrue(model.state.value.load.failed)
      assertFalse(model.state.value.deck.pictureAway)
    }

  @Test
  fun shown_withNothingLetGoOf_leavesThePictureUp() =
    test {
      val model = model()
      player.loadClip(TapeVideo)

      model.shown()
      runCurrent()

      assertFalse(model.state.value.deck.pictureAway)
    }

  @Test
  fun shown_afterHiddenDuringALoad_keepsTheVideosOnceLoaded() =
    test {
      val model = model()
      player.loadTime = 1.seconds
      val loading = launch { player.loadClip(TapeVideo) }
      runCurrent()
      model.hidden()

      model.shown()
      loading.join()

      assertFalse(player.released)
      assertFalse(model.state.value.deck.pictureAway)
    }

  @Test
  fun hidden_afterAnEject_keepsTheVideos() =
    test {
      val model = model()
      player.loadClip(TapeVideo)
      model.eject()
      runCurrent()

      model.hidden()

      assertFalse(player.released)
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
