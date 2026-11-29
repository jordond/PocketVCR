package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.model.deck.DeckEvent

internal interface DeckFeedback {
  fun onEvent(event: DeckEvent)

  /**
   * A transport button went down. The release gives nothing.
   */
  fun onPress()

  /**
   * Heard, not felt.
   */
  fun onTube(on: Boolean)

  /**
   * Stops every deck sound at once and mutes feedback until [resume] or the next press, for when the app leaves the
   * foreground or the player closes.
   */
  fun quiet()

  fun resume()
}
