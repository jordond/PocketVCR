package com.pocketvcr.core.platform.video

import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.photoLibraryLimited
import com.pocketvcr.core.platform.storage.keptVideosDirectory
import com.pocketvcr.core.platform.storage.sweep
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import platform.Photos.PHAsset

private val Log = Logger.withTag("KeptVideos")

internal actual fun platformVideoAccess(io: CoroutineDispatcher): VideoAccess = KeptVideos(io)

private class KeptVideos(
  private val io: CoroutineDispatcher,
) : VideoAccess {
  override fun keep(video: VideoRef) = Unit

  override suspend fun forget(video: VideoRef) {
    if (video !is VideoRef.Kept) return
    withContext(io) {
      val copy = PlatformFile(keptVideosDirectory(), video.name)
      copy.delete(mustExist = false)
    }
  }

  override suspend fun forgetAllExcept(videos: List<VideoRef>) {
    val names = videos.filterIsInstance<VideoRef.Kept>().map { it.name }.toSet()
    withContext(io) { keptVideosDirectory().sweep(Log) { it !in names } }
  }

  override fun libraryLimited(): Boolean = photoLibraryLimited()

  override fun mayBeOutsideSelection(video: VideoRef): Boolean = video is VideoRef.Asset

  @OptIn(ExperimentalForeignApi::class)
  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> =
    withContext(io) {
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
