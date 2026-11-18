package com.pocketvcr.core.domain.export

import kotlinx.coroutines.flow.StateFlow

/**
 * Whether an export is writing its file now, which holds a video being made ready back, since both
 * would be using the same encoder. The export session writes it and the queue that makes videos
 * ready reads it, so the queue does not depend on the session, which depends on the queue.
 * An export that is waiting for videos to be made ready is not writing.
 */
interface ExportActivity {
  val writing: StateFlow<Boolean>

  fun setWriting(writing: Boolean)
}
