package com.pocketvcr.core.domain.tape.add

/**
 * Takes back the tape an add made, or the videos it put on a tape that was there.
 */
internal fun interface AddUndo {
  suspend operator fun invoke()
}
