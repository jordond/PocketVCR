package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.trim.TrimDraft
import com.pocketvcr.ui.trim.TrimTab
import kotlin.time.Duration

/**
 * Holds the trim being made on the strip: the [draft] of [part], the [baseline] Undo goes back to, the end last
 * [held], and the [frame] of the video at that end, once it is read.
 */
@Immutable
internal data class TrimLane(
  val part: PartId,
  val draft: TrimDraft,
  val baseline: TrimDraft,
  val held: TrimTab = TrimTab.Start,
  val frame: ImageBitmap? = null,
) {
  val changed: Boolean
    get() = draft != baseline

  /**
   * The place in the video the picture shows: the frame at the held end.
   */
  val place: Duration
    get() = draft.at(held)
}

/**
 * Holds the trim [part] had before the one on offer, for Undo to put back.
 */
@Immutable
internal data class TrimmedPart(
  val part: PartId,
  val from: Duration?,
  val to: Duration?,
)
