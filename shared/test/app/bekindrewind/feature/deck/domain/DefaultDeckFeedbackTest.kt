package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.platform.haptics.FakeHaptics
import app.bekindrewind.core.platform.haptics.HapticPattern
import kotlin.test.Test
import kotlin.test.assertEquals

class DefaultDeckFeedbackTest {
  private val haptics = FakeHaptics()
  private val feedback = DefaultDeckFeedback(haptics, FakeSettingsRepository())

  private fun send(vararg events: DeckEvent) = events.forEach(feedback::onEvent)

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
    send(DeckEvent.TapeEnd, DeckEvent.Stopped, DeckEvent.WindStarted(Direction.Backward))

    assertEquals(listOf(HapticPattern.DoubleTick, HapticPattern.Clunk), haptics.played)
  }

  @Test
  fun onEvent_stopNotFollowingAnEdge_clunks() {
    send(DeckEvent.TapeEnd, DeckEvent.WindStarted(Direction.Backward), DeckEvent.Stopped)

    assertEquals(listOf(HapticPattern.DoubleTick, HapticPattern.Clunk, HapticPattern.Clunk), haptics.played)
  }

  @Test
  fun onEvent_secondStopAfterAnEdgeStop_clunks() {
    send(DeckEvent.TapeEnd, DeckEvent.Stopped, DeckEvent.Stopped)

    assertEquals(listOf(HapticPattern.DoubleTick, HapticPattern.Clunk), haptics.played)
  }
}
