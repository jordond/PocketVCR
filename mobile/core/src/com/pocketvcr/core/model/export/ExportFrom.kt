package com.pocketvcr.core.model.export

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.copyRule

internal enum class ExportFrom {
  // Each video itself: a tape of one whole video.
  Originals,

  // The prepared copies, so the cut and the joins are the ones that were seen: a tape of several, or a trimmed one.
  Copies,
}

/**
 * Exports from the copies also when any of [copyOnly], the parts whose video is gone and whose copy is held, is on
 * the tape: its copy is all there is to read, as for a tape of one 4K video, or a tape cut down to one.
 */
internal fun Tape.exportFrom(copyOnly: Set<PartId> = emptySet()): ExportFrom =
  if (parts.copyRule(parts.first()) == CopyRule.Always || parts.any { it.id in copyOnly }) {
    ExportFrom.Copies
  } else {
    ExportFrom.Originals
  }
