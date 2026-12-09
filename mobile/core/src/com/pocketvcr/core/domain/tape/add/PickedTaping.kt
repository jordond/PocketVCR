package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Puts picked videos on a tape and follows the copies, for the grid. One per holder, and each add is a run of its own,
 * so one that was released cannot write into the next.
 */
internal interface PickedTaping {
  /**
   * Adds [videos], reporting the copies to [onProgress] while they are made, and the videos that did not fit to
   * [onLeftOff] as soon as they are known, while the copies carry on. Returns when the tape is done, or the user
   * cancelled or released it. A new tape takes the [label]'s name and sleeve.
   */
  suspend fun run(
    videos: List<VideoRef>,
    onto: Tape?,
    onProgress: (TapingProgress) -> Unit,
    onLeftOff: (AddPickedOutcome.Started) -> Unit,
    label: NewLabel? = null,
  ): TapingOutcome

  /**
   * The card's own Cancel, while the card is up: the tape is left as it was.
   */
  fun cancel()

  /**
   * Goes on with the work without the card. What it reports from now on is not heard, and nothing undoes the add any
   * more: the videos stay on the tape whatever stops their copies.
   */
  fun release()
}
