package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.photoLibraryAsset
import com.pocketvcr.core.platform.library.requestVideo
import com.pocketvcr.core.platform.storage.keptVideosDirectory
import dev.jordond.filmstrip.media.MediaSource
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import platform.AVFoundation.AVURLAsset

internal actual fun platformVideoSourceResolver(): VideoSourceResolver =
  VideoSourceResolver { video ->
    when (video) {
      is VideoRef.Asset -> assetUrl(video.id)?.let(MediaSource::ofUri)
      is VideoRef.Kept -> MediaSource.ofPath(PlatformFile(keptVideosDirectory(), video.name).path)
      is VideoRef.File, is VideoRef.Uri -> video.toMediaSource()
    }
  }

/**
 * Downloads the asset from iCloud first when it is not on the device. Null when the asset is gone, may
 * not be read, or is not one file: a slow-motion video comes back as a composition, which has no URL.
 */
private suspend fun assetUrl(id: String): String? {
  val asset = photoLibraryAsset(id) ?: return null
  return asset.requestVideo(network = true) { video, _ -> (video as? AVURLAsset)?.URL?.absoluteString }
}
