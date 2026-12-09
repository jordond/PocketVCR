package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Puts a picked video on the shelf as a tape of one, as [AddTape] does, and starts making it ready at once in the queue
 * that makes the videos of a tape of several ready: its 1080p copy, and on iOS its download from iCloud. The tape is on
 * the shelf while that runs, and its first play does not wait for it once it is done.
 */
internal interface ShelveVideo {
  /**
   * Returns once the tape is stored and its preparing is queued, not when the video is ready.
   */
  suspend operator fun invoke(
    video: VideoRef,
    reuse: TapeReuse = TapeReuse.Reuse,
    label: NewLabel? = null,
  ): AddTapeOutcome
}
