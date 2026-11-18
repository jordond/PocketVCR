package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.time.Instant

/** The places an export is written to before it is saved anywhere. They are not kept. */
interface ExportFiles {
  /** Where an export called [name] is to be written, replacing an earlier one of that name. */
  fun newOutput(name: String): VideoRef

  /**
   * Dates a finished [output] [at] the tape's date, which a gallery files it by, as its name does
   *. A file that cannot be dated is left as the encoder wrote it: the copy is still whole.
   */
  suspend fun date(
    output: VideoRef,
    at: Instant,
  )

  suspend fun delete(output: VideoRef)

  /** How many bytes the finished [output] holds, or null when that cannot be read. */
  suspend fun size(output: VideoRef): Long?

  /** Deletes every output, for the start of a session, when no export can still be using one. */
  suspend fun sweep()
}
