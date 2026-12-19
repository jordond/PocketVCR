package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.ReplacedVideo

internal enum class LabelOffer {
  // The first video is the one on the label, and its start was cut.
  OldStart,

  // The order changed, or the video on the label was taken off.
  OldFirst,

  // The first video is the one on the label, and it was turned or mirrored since.
  OldPicture,
}

/**
 * Lives in the Model's state and not the screen's, so a screen made anew, as by a rotation, shows the
 * offers again, and each still ends on the Model's clock.
 */
@Immutable
internal data class ContentsOffers(
  // The order before the first of the moves on offer.
  val moved: List<PartId>? = null,
  // Newest last.
  val takenOff: List<RemovedPart> = emptyList(),
  // The trim before the first of the trims on offer of one video.
  val trimmed: TrimmedPart? = null,
  // The last video found for a gone one.
  val found: ReplacedVideo? = null,
  val label: LabelOffer? = null,
  // Videos in [takenOff] whose own video is gone, so the tape's copy of each is the last and goes with the offer.
  val lastCopies: Set<PartId> = emptySet(),
  /**
   * Counts the Undo offers made again after a write failed. The offer can be back before the screen
   * saw it go, so the screen pins its message again when this changes.
   */
  val again: Int = 0,
) {
  val takenOffLastCopy: Boolean
    get() = takenOff.any { it.part.id in lastCopies }

  // Drops the marks of videos no longer on offer, as ones put back.
  fun lastCopiesStill(): Set<PartId> = lastCopies.filterTo(mutableSetOf()) { id -> takenOff.any { it.part.id == id } }
}
