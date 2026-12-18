package com.pocketvcr.core.model.tape.play

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId

@Immutable
internal data class PartLoss(
  // Neither the video nor a whole copy of it is held, so the tape skips these.
  val gone: Set<PartId> = emptySet(),
  // The user may have left these out of a limited selection, so choosing more could bring them back. Takes in
  // parts of [gone] and of [copyOnly].
  val outside: Set<PartId> = emptySet(),
  // The video is gone and the tape's own copy of the whole video is held, so these play, trim and export from it.
  val copyOnly: Set<PartId> = emptySet(),
) {
  val none: Boolean
    get() = gone.isEmpty()

  companion object {
    val None = PartLoss()
  }
}
