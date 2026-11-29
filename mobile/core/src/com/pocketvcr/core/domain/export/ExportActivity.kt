package com.pocketvcr.core.domain.export

import kotlinx.coroutines.flow.StateFlow

/**
 * Says whether an export is writing its file now, which holds back a video being made ready, since both would use the
 * same encoder. The export session writes it and the prepare queue reads it, so the queue does not depend on the
 * session, which depends on the queue. An export waiting for videos to be made ready is not writing.
 */
internal interface ExportActivity {
  val writing: StateFlow<Boolean>

  fun setWriting(writing: Boolean)
}
