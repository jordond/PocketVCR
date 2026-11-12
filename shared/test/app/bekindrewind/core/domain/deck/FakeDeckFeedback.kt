package app.bekindrewind.core.domain.deck

class FakeDeckFeedback : DeckFeedback {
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

  override fun quiet() {
    quiets++
  }

  override fun resume() {
    resumes++
  }
}
