package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.media.MediaError

internal sealed interface BatchOutcome {
  data object Made : BatchOutcome

  data class Failed(
    val reason: MediaError,
  ) : BatchOutcome
}
