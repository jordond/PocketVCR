package app.bekindrewind.feature.library.navigation

import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.TapeId
import kotlinx.serialization.Serializable

@Serializable
internal data object ShelfRoute : NavKey

@Serializable
internal data class LabelMakerRoute(
  val tape: TapeId,
) : NavKey

@Serializable
internal data object VideoGridRoute : NavKey
