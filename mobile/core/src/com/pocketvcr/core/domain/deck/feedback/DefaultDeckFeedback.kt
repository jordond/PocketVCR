package com.pocketvcr.core.domain.deck.feedback

import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.platform.haptics.HapticPattern
import com.pocketvcr.core.platform.haptics.Haptics
import com.pocketvcr.core.platform.sound.DeckLoop
import com.pocketvcr.core.platform.sound.DeckSound
import com.pocketvcr.core.platform.sound.SoundEffects
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.concurrent.Volatile

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultDeckFeedback(
  private val haptics: Haptics,
  private val sounds: SoundEffects,
  private val settings: SettingsRepository,
) : DeckFeedback {
  private var afterEdge = false
  private var afterIndex = false

  @Volatile private var quieted = false

  /**
   * Keeps the stop an edge caused silent, since on Android a new vibration replaces the double tick. Keeps silent too
   * the play an index wind ends in, which the wind's own clunk has already made.
   */
  override fun onEvent(event: DeckEvent) {
    if (quieted) return
    val silent = (afterEdge && event == DeckEvent.Stopped) || (afterIndex && event == DeckEvent.PlayEngaged)
    afterEdge = event == DeckEvent.TapeEnd || event == DeckEvent.TapeStart
    afterIndex = event is DeckEvent.Index && event.thenPlay
    if (silent) return
    event.hapticPattern()?.let(::play)
    if (settings.settings.value.deckSounds) sound(event.soundCue())
  }

  override fun onPress() {
    quieted = false
    play(HapticPattern.Tick)
  }

  override fun onTube(on: Boolean) {
    if (quieted || !settings.settings.value.deckSounds) return
    sounds.play(if (on) DeckSound.TubeOn else DeckSound.TubeOff)
  }

  override fun quiet() {
    quieted = true
    sounds.silence()
  }

  override fun resume() {
    quieted = false
  }

  private fun sound(cue: SoundCue) {
    when (cue) {
      SoundCue.None -> Unit
      is SoundCue.Play -> cue.sounds.forEach(sounds::play)
      is SoundCue.StartLoop -> sounds.startLoop(cue.loop)
      is SoundCue.StopLoop -> sounds.stopLoop(cue.loop)
      SoundCue.CutLoopsThenTapeEnd -> cutLoopsThenClunk()
      SoundCue.Silence -> sounds.silence()
    }
  }

  private fun play(pattern: HapticPattern) {
    if (settings.settings.value.vibration) haptics.play(pattern)
  }

  private fun cutLoopsThenClunk() {
    DeckLoop.entries.forEach { sounds.stopLoop(it, cut = true) }
    sounds.play(DeckSound.TapeEndClunk)
  }
}
