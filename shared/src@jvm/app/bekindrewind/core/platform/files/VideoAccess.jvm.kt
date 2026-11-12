package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import java.io.File

internal actual fun platformVideoAccess(): VideoAccess = FileVideos

internal object FileVideos : VideoAccess {
  override fun keep(video: VideoRef) = Unit

  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> =
    withContext(Dispatchers.IO) {
      videos.filterTo(mutableSetOf()) { it is VideoRef.File && !File(it.path).exists() }
    }
}
