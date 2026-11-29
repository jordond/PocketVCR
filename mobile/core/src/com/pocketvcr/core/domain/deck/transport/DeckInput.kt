package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.platform.media.TapePlayerEvent

internal sealed interface DeckInput {
  class Do(
    val commands: List<DeckCommand>,
  ) : DeckInput

  class Player(
    val event: TapePlayerEvent,
  ) : DeckInput

  data object Tick : DeckInput
}
