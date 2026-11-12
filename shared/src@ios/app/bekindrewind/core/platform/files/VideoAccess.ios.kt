package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.name
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Photos.PHAsset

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

  override fun libraryLimited(): Boolean = photoLibraryLimited()

  override fun mayBeOutsideSelection(video: VideoRef): Boolean = video is VideoRef.Asset

  @OptIn(ExperimentalForeignApi::class)
  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> =
    withContext(Dispatchers.IO) {
      val ids = videos.filterIsInstance<VideoRef.Asset>().map { it.id }
      val found = mutableSetOf<String>()
      if (ids.isNotEmpty()) {
        PHAsset.fetchAssetsWithLocalIdentifiers(ids, null).enumerateObjectsUsingBlock { asset, _, _ ->
          (asset as? PHAsset)?.let { found += it.localIdentifier }
        }
      }
      val directory = keptVideosDirectory()
      videos.filterTo(mutableSetOf()) { video ->
        when (video) {
          is VideoRef.Asset -> video.id !in found
          is VideoRef.Kept -> !PlatformFile(directory, video.name).exists()
          is VideoRef.File -> !PlatformFile(video.path).exists()
          is VideoRef.Uri -> false
        }
      }
    }
}
