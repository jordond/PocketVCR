package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.platform.sound.DeckLoop
import com.pocketvcr.core.platform.sound.DeckSound

/** What a deck event does to the sound, beside the haptic pattern it plays. */
internal sealed interface SoundCue {
  data object None : SoundCue

  data class Play(
    val sounds: List<DeckSound>,
  ) : SoundCue

  data class StartLoop(
    val loop: DeckLoop,
  ) : SoundCue

  data class StopLoop(
    val loop: DeckLoop,
  ) : SoundCue

  data object CutLoopsThenTapeEnd : SoundCue

  data object Silence : SoundCue
}

internal fun DeckEvent.soundCue(): SoundCue =
  when (this) {
    DeckEvent.Inserted -> SoundCue.Play(listOf(DeckSound.CassetteInsert))
    DeckEvent.Seated -> SoundCue.Play(listOf(DeckSound.LoadingMotor, DeckSound.DrumSpinUp))
    DeckEvent.PlayEngaged -> SoundCue.Play(listOf(DeckSound.PlayEngage))
    DeckEvent.Paused, DeckEvent.FrameStepped -> SoundCue.Play(listOf(DeckSound.PauseClick))
    is DeckEvent.SearchStarted -> SoundCue.StartLoop(DeckLoop.SearchMotor)
    DeckEvent.SearchEnded -> SoundCue.StopLoop(DeckLoop.SearchMotor)
    is DeckEvent.WindStarted -> SoundCue.StartLoop(DeckLoop.WindWhine)
    DeckEvent.WindEnded -> SoundCue.StopLoop(DeckLoop.WindWhine)
    DeckEvent.Stopped, is DeckEvent.Index -> SoundCue.Play(listOf(DeckSound.StopClunk))
    DeckEvent.TapeEnd, DeckEvent.TapeStart -> SoundCue.CutLoopsThenTapeEnd
    DeckEvent.EjectStarted -> SoundCue.Play(listOf(DeckSound.Eject))
    DeckEvent.Landed, DeckEvent.Threaded, DeckEvent.Ejected -> SoundCue.None
    is DeckEvent.Failed -> SoundCue.Silence
  }
