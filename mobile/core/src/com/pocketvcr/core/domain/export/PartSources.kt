package com.pocketvcr.core.domain.export

import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.copyRule

/** A copy of a tape of several, or of a trimmed one, is made from the prepared copies. */
fun Tape.exportSource(): PartSource =
  if (parts.copyRule(parts.first()) == CopyRule.Always) PartSource.Copies else PartSource.Originals
