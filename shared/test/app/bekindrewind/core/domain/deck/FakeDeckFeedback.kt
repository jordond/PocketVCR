package app.bekindrewind.core.domain.deck

class FakeDeckFeedback : DeckFeedback {
  val events = mutableListOf<DeckEvent>()
  var presses = 0
    private set

  override fun onEvent(event: DeckEvent) {
    events += event
  }

  override fun onPress() {
    presses++
  }
}
