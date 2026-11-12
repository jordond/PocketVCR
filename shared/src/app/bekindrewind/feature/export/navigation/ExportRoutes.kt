package app.bekindrewind.feature.export.navigation

import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.TapeId
import kotlinx.serialization.Serializable

@Serializable
internal data class ExportRoute(
  val tape: TapeId,
) : NavKey
