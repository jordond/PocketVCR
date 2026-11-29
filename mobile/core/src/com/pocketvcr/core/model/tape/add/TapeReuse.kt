package com.pocketvcr.core.model.tape.add

/**
 * Whether a tape already on the shelf for a video stands in for a new one.
 */
internal enum class TapeReuse {
  Reuse,

  // A video can be on any number of tapes.
  Never,
}
