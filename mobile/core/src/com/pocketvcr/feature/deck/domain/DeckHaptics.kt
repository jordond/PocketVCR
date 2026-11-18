package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.platform.haptics.HapticPattern

/** The pattern a deck event plays, or null for the moments that stay quiet. */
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
    DeckEvent.FrameStepped,
    -> null
  }
