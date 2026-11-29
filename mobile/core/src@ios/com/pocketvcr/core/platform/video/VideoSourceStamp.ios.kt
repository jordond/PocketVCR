package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.IntervalMillisPerSecond
import com.pocketvcr.core.platform.library.photoLibraryAsset
import com.pocketvcr.core.platform.storage.fileStamp
import com.pocketvcr.core.platform.storage.keptVideosDirectory
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal actual fun platformVideoSourceStamp(io: CoroutineDispatcher): VideoSourceStamp =
  VideoSourceStamp { video ->
    withContext(io) {
      when (video) {
        is VideoRef.File -> fileStamp(PlatformFile(video.path))
        is VideoRef.Kept -> fileStamp(PlatformFile(keptVideosDirectory(), video.name))
        is VideoRef.Asset -> modificationStamp(video.id)
        is VideoRef.Uri -> Unstamped
      }
    }
  }

/**
 * Stamps by PhotoKit's modification date, which changes when the user edits the video in Photos. A limited
 * library returns no asset outside the selection, as for one gone, so neither has a stamp and a copy made
 * while it could be reached is not taken for stale.
 */
@OptIn(ExperimentalForeignApi::class)
private fun modificationStamp(id: String): String? {
  val asset = photoLibraryAsset(id) ?: return null
  return asset.modificationDate?.timeIntervalSinceReferenceDate?.let {
    (it * IntervalMillisPerSecond).toLong().toString()
  }
    ?: Unstamped
}
