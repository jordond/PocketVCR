package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId

/** The picture on a tape's sleeve: one frame of its video, kept in the app's cache. */
interface LabelPictures {
  /** The stored picture of [tape], made first when there is none. Null when it cannot be made. */
  suspend fun picture(tape: Tape): ImageBitmap?

  suspend fun delete(tape: TapeId)

  /** Deletes every stored picture that is not of one of [tapes]. */
  suspend fun deleteAllExcept(tapes: Set<TapeId>)
}
