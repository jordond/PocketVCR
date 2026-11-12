package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckFeedback
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.core.platform.haptics.HapticPattern
import app.bekindrewind.core.platform.haptics.Haptics
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultDeckFeedback(
  private val haptics: Haptics,
  private val settings: SettingsRepository,
) : DeckFeedback {
  private var afterEdge = false

  /** The stop an edge caused is silent: on Android a new vibration replaces the double tick. */
  override fun onEvent(event: DeckEvent) {
    val silent = afterEdge && event == DeckEvent.Stopped
    afterEdge = event == DeckEvent.TapeEnd || event == DeckEvent.TapeStart
    if (!silent) event.hapticPattern()?.let(::play)
  }

  override fun onPress() = play(HapticPattern.Tick)

  private fun play(pattern: HapticPattern) {
    if (settings.settings.value.vibration) haptics.play(pattern)
  }
}
