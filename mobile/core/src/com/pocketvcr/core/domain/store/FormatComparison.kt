package com.pocketvcr.core.domain.store

import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.store.ComparedFrames
import com.pocketvcr.core.model.tape.Tape

internal interface FormatComparison {
  /**
   * Null when either half cannot be drawn, so a page never shows half a comparison.
   */
  suspend fun compare(
    tape: Tape,
    format: TapeFormat,
  ): ComparedFrames?
}
