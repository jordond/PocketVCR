package app.bekindrewind.core.domain.deck

/** What the player feels from the deck: a pattern for each mechanical moment and for a button press. */
interface DeckFeedback {
  fun onEvent(event: DeckEvent)

  /** A transport button went down. The release gives nothing. */
  fun onPress()
}
