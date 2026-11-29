package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.storage.fileStamp
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal actual fun platformVideoSourceStamp(io: CoroutineDispatcher): VideoSourceStamp =
  VideoSourceStamp { video ->
    when (video) {
      is VideoRef.File -> withContext(io) { fileStamp(PlatformFile(video.path)) }
      else -> Unstamped
    }
  }
