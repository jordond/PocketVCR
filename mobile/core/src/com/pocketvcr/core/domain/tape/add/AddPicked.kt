package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Puts videos picked together on one tape: a new one, or [onto] a tape on the shelf. The add is registered with
 * [PrepareParts] before it is stored, so the copies are made as one batch.
 */
internal interface AddPicked {
  /**
   * Names a new tape with [label]. A tape [onto] keeps its own name and sleeve.
   */
  suspend operator fun invoke(
    videos: List<VideoRef>,
    onto: Tape?,
    label: NewLabel? = null,
  ): AddPickedOutcome
}
