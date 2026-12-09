package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.add.AddPartsOutcome
import com.pocketvcr.core.model.tape.video.VideoRef

internal interface AddParts {
  /**
   * Adds [videos] in the order given, after the ones on [tape]. A video the tape holds already is left out, and one
   * that cannot be read is named in the outcome and not added.
   */
  suspend operator fun invoke(
    tape: Tape,
    videos: List<VideoRef>,
  ): AddPartsOutcome
}
