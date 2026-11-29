package com.pocketvcr.core.platform.export

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Instant

internal interface ExportFiles {
  /**
   * Replaces an earlier export of that name.
   */
  fun newOutput(name: String): VideoRef

  /**
   * A gallery files a video by this date. A file that cannot be dated is left as written: the copy is still whole.
   */
  suspend fun date(
    output: VideoRef,
    at: Instant,
  )

  suspend fun delete(output: VideoRef)

  suspend fun size(output: VideoRef): Long?

  /**
   * For the start of a session, when no export can still be using one.
   */
  suspend fun sweep()
}
