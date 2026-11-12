package app.bekindrewind.feature.deck.navigation

import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.ui.navigation.PlayerEntry
import kotlinx.serialization.Serializable

@Serializable
internal data class PlayerRoute(
  val tape: TapeId,
  val entry: PlayerEntry = PlayerEntry.FromShelf,
) : NavKey
