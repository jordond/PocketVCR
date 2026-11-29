package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay

@Immutable
internal sealed interface ExportInputsOutcome {
  data class Ready(
    val parts: List<PartToPlay>,
  ) : ExportInputsOutcome

  data class Failed(
    val error: MediaError,
  ) : ExportInputsOutcome
}
