package com.pocketvcr.core.model.tape

import com.pocketvcr.core.model.store.Pack

/**
 * What a tape comes in on the shelf, apart from what its sleeve prints. A clamshell's insert prints the tape's
 * style and stickers as a slip sleeve does. A name is stored with the tape: never change one.
 */
internal enum class TapeCase(
  // Null for the one every tape can wear.
  val pack: Pack?,
) {
  Sleeve(null),
  Clamshell(Pack.MembersCase),
}
