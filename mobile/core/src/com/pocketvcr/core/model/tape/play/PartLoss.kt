package com.pocketvcr.core.model.tape.play

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId

@Immutable
internal data class PartLoss(
  val gone: Set<PartId> = emptySet(),
  // The user may have left these out of a limited selection, so choosing more could bring them back.
  val outside: Set<PartId> = emptySet(),
) {
  val none: Boolean
    get() = gone.isEmpty()

  companion object {
    val None = PartLoss()
  }
}
