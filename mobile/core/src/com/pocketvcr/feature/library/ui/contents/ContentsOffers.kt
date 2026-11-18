package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.RemovedPart

/** Why the label's picture is offered again, which is what the message says. */
internal enum class LabelOffer {
  /** The first video is the one on the label, and its start was cut. */
  OldStart,

  /** Another video is first now: the order changed, or the one on the label was taken off. */
  OldFirst,
}

/**
 * What the list's messages offer. They are the Model's state and not the screen's, so a
 * screen that is made anew, as by a rotation, shows them again, and each still ends on the Model's
 * clock.
 */
@Immutable
internal data class ContentsOffers(
  /** The order before the first of the moves that one undo is offered for, or null. */
  val moved: List<PartId>? = null,
  /** The videos taken off that one undo is offered for, the newest last. */
  val takenOff: List<RemovedPart> = emptyList(),
  val label: LabelOffer? = null,
)
