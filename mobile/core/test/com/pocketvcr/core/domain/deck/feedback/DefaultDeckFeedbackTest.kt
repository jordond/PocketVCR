package com.pocketvcr.core.domain.deck.feedback

import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.model.deck.DeckDirection
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.platform.haptics.FakeHaptics
import com.pocketvcr.core.platform.haptics.HapticPattern
import com.pocketvcr.core.platform.sound.DeckLoop
import com.pocketvcr.core.platform.sound.DeckSound
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.core.platform.sound.SoundCall
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class DefaultDeckFeedbackTest {
  private val haptics = FakeHaptics()
  private val sounds = FakeSoundEffects()
  private val settings = FakeSettingsRepository()
  private val feedback = DefaultDeckFeedback(haptics, sounds, settings)

  private fun send(vararg events: DeckEvent) = events.forEach(feedback::onEvent)

  @Test
  fun onEvent_indexThatEndsInStop_playsTheClunkOnce() {
    send(DeckEvent.Index(2, thenPlay = false))

    assertEquals(listOf(HapticPattern.Clunk), haptics.played)
    assertEquals(listOf<SoundCall>(SoundCall.Played(DeckSound.StopClunk)), sounds.calls)
  }

  @Test
  fun onEvent_playAfterIndex_isSilent() {
    send(DeckEvent.Index(2, thenPlay = true), DeckEvent.PlayEngaged)

    assertEquals(listOf(HapticPattern.Clunk), haptics.played)
    assertEquals(listOf<SoundCall>(SoundCall.Played(DeckSound.StopClunk)), sounds.calls)
  }

  @Test
  fun onEvent_playMuchLaterAfterAnIndexThatStopped_isHeard() {
    send(DeckEvent.Index(2, thenPlay = false), DeckEvent.PlayEngaged)

    assertEquals(listOf(HapticPattern.Clunk, HapticPattern.Clunk), haptics.played)
    assertEquals(
      listOf<SoundCall>(SoundCall.Played(DeckSound.StopClunk), SoundCall.Played(DeckSound.PlayEngage)),
      sounds.calls,
    )
  }

  @Test
  fun onEvent_laterPlay_isHeardAgain() {
    send(DeckEvent.Index(2, thenPlay = true), DeckEvent.PlayEngaged, DeckEvent.Paused, DeckEvent.PlayEngaged)

    assertEquals(listOf(HapticPattern.Clunk, HapticPattern.Clunk, HapticPattern.Clunk), haptics.played)
  }

  @Test
  fun onEvent_stopAfterTapeEnd_onlyTheDoubleTickIsPlayed() {
    send(DeckEvent.TapeEnd, DeckEvent.Stopped)

    assertEquals(listOf(HapticPattern.DoubleTick), haptics.played)
  }

  @Test
  fun onEvent_stopAfterTapeStart_onlyTheDoubleTickIsPlayed() {
    send(DeckEvent.WindEnded, DeckEvent.TapeStart, DeckEvent.Stopped)

    assertEquals(listOf(HapticPattern.DoubleTick), haptics.played)
  }

  @Test
  fun onEvent_autoRewindAfterTapeEnd_windStartStillClunks() {
    send(DeckEvent.TapeEnd, DeckEvent.Stopped, DeckEvent.WindStarted(DeckDirection.Backward))

    assertEquals(listOf(HapticPattern.DoubleTick, HapticPattern.Clunk), haptics.played)
  }

  @Test
  fun onEvent_stopNotFollowingAnEdge_clunks() {
    send(DeckEvent.TapeEnd, DeckEvent.WindStarted(DeckDirection.Backward), DeckEvent.Stopped)

    assertEquals(listOf(HapticPattern.DoubleTick, HapticPattern.Clunk, HapticPattern.Clunk), haptics.played)
  }

  @Test
  fun onEvent_secondStopAfterAnEdgeStop_clunks() {
    send(DeckEvent.TapeEnd, DeckEvent.Stopped, DeckEvent.Stopped)

    assertEquals(listOf(HapticPattern.DoubleTick, HapticPattern.Clunk), haptics.played)
  }

  @Test
  fun onEvent_stopAfterTapeEnd_onlyTheEndClunkSounds() {
    send(DeckEvent.WindEnded, DeckEvent.TapeEnd, DeckEvent.Stopped)

    assertEquals(
      listOf(
        SoundCall.LoopStopped(DeckLoop.WindWhine, cut = false),
        SoundCall.LoopStopped(DeckLoop.SearchMotor, cut = true),
        SoundCall.LoopStopped(DeckLoop.WindWhine, cut = true),
        SoundCall.Played(DeckSound.TapeEndClunk),
      ),
      sounds.calls,
    )
  }

  @Test
  fun onEvent_searchStartedTwice_startsOneLoopCallEach() {
    send(DeckEvent.SearchStarted(DeckDirection.Forward), DeckEvent.SearchStarted(DeckDirection.Forward))

    assertEquals<List<SoundCall>>(List(2) { SoundCall.LoopStarted(DeckLoop.SearchMotor) }, sounds.calls)
  }

  @Test
  fun onEvent_tapeEndWhileWinding_cutsTheWhine() {
    send(DeckEvent.WindStarted(DeckDirection.Forward), DeckEvent.TapeEnd)

    assertContains(sounds.calls, SoundCall.LoopStopped(DeckLoop.WindWhine, cut = true))
  }

  @Test
  fun onEvent_deckSoundsOff_playsNothing() {
    settings.settings.value = AppSettings(deckSounds = false)

    send(DeckEvent.Seated, DeckEvent.PlayEngaged, DeckEvent.TapeEnd, DeckEvent.Failed(MediaError.Unreadable))

    assertEquals(emptyList(), sounds.calls)
  }

  @Test
  fun onEvent_vibrationOffSoundsOn_soundsStillPlay() {
    settings.settings.value = AppSettings(vibration = false)

    send(DeckEvent.PlayEngaged)

    assertEquals<List<SoundCall>>(listOf(SoundCall.Played(DeckSound.PlayEngage)), sounds.calls)
    assertEquals(emptyList(), haptics.played)
  }

  @Test
  fun onTube_onThenOff_playsTheSwitchEachWayAndNoHaptic() {
    feedback.onTube(on = true)
    feedback.onTube(on = false)

    assertEquals<List<SoundCall>>(
      listOf(SoundCall.Played(DeckSound.TubeOn), SoundCall.Played(DeckSound.TubeOff)),
      sounds.calls,
    )
    assertEquals(emptyList(), haptics.played)
  }

  @Test
  fun onTube_deckSoundsOff_playsNothing() {
    settings.settings.value = AppSettings(deckSounds = false)

    feedback.onTube(on = true)

    assertEquals(emptyList(), sounds.calls)
  }

  @Test
  fun onTube_whileQuiet_playsNothing() {
    feedback.quiet()
    sounds.calls.clear()

    feedback.onTube(on = false)

    assertEquals(emptyList(), sounds.calls)
  }

  @Test
  fun onPress_always_makesNoSound() {
    feedback.onPress()

    assertEquals(emptyList(), sounds.calls)
  }

  @Test
  fun quiet_always_silencesSounds() {
    settings.settings.value = AppSettings(deckSounds = false)

    feedback.quiet()

    assertEquals<List<SoundCall>>(listOf(SoundCall.Silenced), sounds.calls)
  }

  @Test
  fun onEvent_afterQuiet_makesNoSoundOrHaptic() {
    feedback.quiet()
    sounds.calls.clear()

    send(DeckEvent.Paused, DeckEvent.SearchEnded, DeckEvent.WindEnded)

    assertEquals(emptyList(), sounds.calls)
    assertEquals(emptyList(), haptics.played)
  }

  @Test
  fun onEvent_afterQuietThenResume_soundsAgain() {
    feedback.quiet()
    feedback.resume()

    send(DeckEvent.PlayEngaged)

    assertEquals(listOf(HapticPattern.Clunk), haptics.played)
    assertContains(sounds.calls, SoundCall.Played(DeckSound.PlayEngage))
  }

  @Test
  fun onPress_afterQuiet_unmutes() {
    feedback.quiet()

    feedback.onPress()
    send(DeckEvent.PlayEngaged)

    assertContains(sounds.calls, SoundCall.Played(DeckSound.PlayEngage))
  }
}
