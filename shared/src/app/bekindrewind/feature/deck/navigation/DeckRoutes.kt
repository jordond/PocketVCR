package app.bekindrewind.feature.deck.navigation

import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.TapeId
import kotlinx.serialization.Serializable

@Serializable
internal data class PlayerRoute(
  val tape: TapeId,
) : NavKey
