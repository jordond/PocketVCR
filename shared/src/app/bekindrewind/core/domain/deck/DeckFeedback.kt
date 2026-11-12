package app.bekindrewind.core.domain.deck

/** What the player feels from the deck: a pattern for each mechanical moment and for a button press. */
interface DeckFeedback {
  fun onEvent(event: DeckEvent)

  /** A transport button went down. The release gives nothing. */
  fun onPress()

  /** Stops every deck sound at once and mutes feedback until [resume] or the next press, for when the app leaves the foreground or the player closes. */
  fun quiet()

  /** Lifts [quiet], so that events sound and vibrate again. */
  fun resume()
}
