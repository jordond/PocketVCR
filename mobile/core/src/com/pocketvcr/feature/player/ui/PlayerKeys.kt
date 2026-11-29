package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.ui.hardware.deck.TransportButton

/**
 * Every press calls [showControls] first, so the fullscreen controls stay up while a key is used.
 */
internal class PlayerKeys(
  private val deck: Deck,
  private val feedback: DeckFeedback,
  private val ident: PlayerIdent,
  private val showControls: () -> Unit,
) {
  private var hold: SearchHold? = null

  val held: Boolean
    get() = hold != null

  fun press(button: TransportButton) {
    // A key ends the logo, and does what it would with the tape stopped at its start.
    ident.end()
    showControls()
    feedback.onPress()
    when (button) {
      TransportButton.PlayPause -> if (deck.state.value.transport == Transport.Playing) deck.pause() else deck.play()
      TransportButton.FastForward -> deck.fastForward()
      TransportButton.Rewind -> deck.rewind()
    }
  }

  fun index(forward: Boolean) {
    showControls()
    feedback.onPress()
    if (forward) deck.indexForward() else deck.indexBack()
  }

  /**
   * A held rewind or fast forward searches at the faster speed. A hold that began the search ends
   * it when let go, and a hold on a search that was already running drops back to its speed. The
   * deck keeps a hold or a release that follows a press, so both are sent at once.
   */
  fun hold(
    button: TransportButton,
    held: Boolean,
  ) {
    showControls()
    if (held) {
      val searching = deck.state.value.transport == button.search
      hold = SearchHold(beganSearch = !searching)
      if (!searching) press(button) else feedback.onPress()
      deck.holdSearch(true)
      return
    }
    val ended = hold ?: return
    hold = null
    if (ended.beganSearch) deck.releaseSearch() else deck.holdSearch(false)
  }
}
