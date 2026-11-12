package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.platform.haptics.HapticPattern

/** The pattern a deck event plays, or null for the moments that stay quiet. */
internal fun DeckEvent.hapticPattern(): HapticPattern? =
  when (this) {
    DeckEvent.PlayEngaged,
    DeckEvent.Paused,
    DeckEvent.Stopped,
    is DeckEvent.SearchStarted,
    is DeckEvent.WindStarted,
    DeckEvent.EjectStarted,
    -> HapticPattern.Clunk
    DeckEvent.Seated -> HapticPattern.Thud
    DeckEvent.TapeEnd, DeckEvent.TapeStart -> HapticPattern.DoubleTick
    DeckEvent.Inserted,
    DeckEvent.Threaded,
    DeckEvent.SearchEnded,
    DeckEvent.WindEnded,
    DeckEvent.Ejected,
    is DeckEvent.Failed,
    DeckEvent.FrameStepped,
    -> null
  }
