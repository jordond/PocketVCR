package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.model.deck.DeckEvent

internal class FakeDeckFeedback : DeckFeedback {
  val events = mutableListOf<DeckEvent>()
  var presses = 0
    private set
  var quiets = 0
    private set
  var resumes = 0
    private set

  override fun onEvent(event: DeckEvent) {
    events += event
  }

  override fun onPress() {
    presses++
  }

  val tube = mutableListOf<Boolean>()

  override fun onTube(on: Boolean) {
    tube += on
  }

  override fun quiet() {
    quiets++
  }

  override fun resume() {
    resumes++
  }
}
