package com.pocketvcr.core.domain.deck.feedback

import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.platform.haptics.HapticPattern

/**
 * Null for the moments that stay quiet.
 */
internal fun DeckEvent.hapticPattern(): HapticPattern? =
  when (this) {
    DeckEvent.PlayEngaged,
    DeckEvent.Paused,
    DeckEvent.Stopped,
    is DeckEvent.Index,
    is DeckEvent.SearchStarted,
    is DeckEvent.WindStarted,
    DeckEvent.EjectStarted,
    -> HapticPattern.Clunk
    DeckEvent.Landed -> HapticPattern.Thud
    DeckEvent.TapeEnd, DeckEvent.TapeStart -> HapticPattern.DoubleTick
    DeckEvent.Inserted,
    DeckEvent.Seated,
    DeckEvent.Threaded,
    DeckEvent.SearchEnded,
    DeckEvent.WindEnded,
    DeckEvent.Ejected,
    is DeckEvent.Failed,
    -> null
  }
