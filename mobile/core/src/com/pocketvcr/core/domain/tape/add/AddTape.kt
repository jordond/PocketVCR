package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef

internal interface AddTape {
  /**
   * With [TapeReuse.Never] the outcome is always a new tape, never [AddTapeOutcome.Existing]. A new
   * tape takes the [label]'s name and sleeve.
   */
  suspend operator fun invoke(
    video: VideoRef,
    reuse: TapeReuse = TapeReuse.Reuse,
    label: NewLabel? = null,
  ): AddTapeOutcome
}
