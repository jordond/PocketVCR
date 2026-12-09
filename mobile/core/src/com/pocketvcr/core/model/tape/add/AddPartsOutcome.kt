package com.pocketvcr.core.model.tape.add

import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef

internal sealed interface AddPartsOutcome {
  /**
   * Lists every video that could be read.
   */
  val added: List<TapePart>

  data object TapeGone : AddPartsOutcome {
    override val added: List<TapePart> = emptyList()
  }

  /**
   * Every video was put on the tape, or was on it already.
   */
  data class Added(
    override val added: List<TapePart>,
  ) : AddPartsOutcome

  data class Unreadable(
    override val added: List<TapePart>,
    val which: List<VideoRef>,
  ) : AddPartsOutcome
}
