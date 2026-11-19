package com.pocketvcr.core.domain.store

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.tape.Tape

/** One frame of a tape as VHS and as another format, side by side on a format pack's page. */
class ComparedFrames(
  val house: ImageBitmap,
  val format: ImageBitmap,
  private val release: () -> Unit,
) {
  /** Lets go of both pictures. */
  fun close() = release()
}

/** Draws the comparison a format pack is sold with. */
interface FormatComparison {
  /** Null when either half cannot be drawn, so a page never shows half a comparison. */
  suspend fun compare(
    tape: Tape,
    format: TapeFormat,
  ): ComparedFrames?
}
