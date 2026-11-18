package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import platform.Photos.PHAsset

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
 * PhotoKit's modification date changes when the user edits the video in Photos. Under a limited
 * library an asset outside the selection is not returned, as one that is gone is not: neither can
 * be reached now, so neither has a stamp, and a copy made while it could be is not taken for stale.
 */
@OptIn(ExperimentalForeignApi::class)
private fun modificationStamp(id: String): String? {
  val asset = PHAsset.fetchAssetsWithLocalIdentifiers(listOf(id), null).firstObject as? PHAsset ?: return null
  return asset.modificationDate?.timeIntervalSinceReferenceDate?.let {
    (it * MillisecondsPerSecond).toLong().toString()
  }
    ?: Unstamped
}

private const val MillisecondsPerSecond = 1000
