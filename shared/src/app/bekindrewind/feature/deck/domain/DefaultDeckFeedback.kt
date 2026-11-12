package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckFeedback
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.core.platform.haptics.HapticPattern
import app.bekindrewind.core.platform.haptics.Haptics
import app.bekindrewind.core.platform.sound.DeckLoop
import app.bekindrewind.core.platform.sound.DeckSound
import app.bekindrewind.core.platform.sound.SoundEffects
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

  @Volatile private var quieted = false

  /** The stop an edge caused is silent: on Android a new vibration replaces the double tick. */
  override fun onEvent(event: DeckEvent) {
    if (quieted) return
    val silent = afterEdge && event == DeckEvent.Stopped
    afterEdge = event == DeckEvent.TapeEnd || event == DeckEvent.TapeStart
    if (silent) return
    event.hapticPattern()?.let(::play)
    if (settings.settings.value.deckSounds) sound(event.soundCue())
  }

  override fun onPress() {
    quieted = false
    play(HapticPattern.Tick)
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
