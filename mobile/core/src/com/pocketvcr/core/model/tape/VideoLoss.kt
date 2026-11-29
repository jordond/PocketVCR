package com.pocketvcr.core.model.tape

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface VideoLoss {
  data object None : VideoLoss

  /**
   * The tape still opens and plays.
   */
  data class Some(
    val gone: Int,
    val of: Int,
  ) : VideoLoss

  /**
   * The tape is missing.
   */
  data object All : VideoLoss
}

internal fun Tape.lossOf(missing: Set<PartId>): VideoLoss {
  val gone = parts.count { it.id in missing }
  return when (gone) {
    0 -> VideoLoss.None
    parts.size -> VideoLoss.All
    else -> VideoLoss.Some(gone, parts.size)
  }
}
