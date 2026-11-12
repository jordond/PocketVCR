package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.name
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

internal actual fun platformVideoAccess(): VideoAccess = KeptVideos

private object KeptVideos : VideoAccess {
  override fun keep(video: VideoRef) = Unit

  override suspend fun forget(video: VideoRef) {
    if (video !is VideoRef.Kept) return
    withContext(Dispatchers.IO) {
      val copy = PlatformFile(keptVideosDirectory(), video.name)
      if (copy.exists()) copy.delete()
    }
  }

  override suspend fun forgetAllExcept(videos: List<VideoRef>) {
    val names = videos.filterIsInstance<VideoRef.Kept>().map { it.name }.toSet()
    withContext(Dispatchers.IO) {
      val directory = keptVideosDirectory()
      if (directory.exists()) directory.list().filter { it.name !in names }.forEach { it.delete() }
    }
  }
}
