package com.pocketvcr.core.model.export

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.copyRule

internal enum class ExportFrom {
  // Each video itself: a tape of one whole video.
  Originals,

  // The prepared copies, so the cut and the joins are the ones that were seen: a tape of several, or a trimmed one.
  Copies,
}

internal fun Tape.exportFrom(): ExportFrom =
  if (parts.copyRule(parts.first()) == CopyRule.Always) ExportFrom.Copies else ExportFrom.Originals
