package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoRef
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
