package app.bekindrewind.feature.deck.ui

import androidx.compose.runtime.Immutable
import app.bekindrewind.ui.components.TransportButton

@Immutable
internal sealed interface PlayerAction {
  data class Press(
    val button: TransportButton,
  ) : PlayerAction

  data class Hold(
    val button: TransportButton,
    val held: Boolean,
  ) : PlayerAction

  data object Eject : PlayerAction

  data object Retry : PlayerAction
}
