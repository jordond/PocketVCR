package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.keptVideosDirectory
import app.bekindrewind.core.platform.files.photoLibraryAsset
import dev.jordond.filmstrip.media.MediaSource
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVURLAsset
import platform.Photos.PHImageManager
import platform.Photos.PHVideoRequestOptions
import platform.Photos.PHVideoRequestOptionsDeliveryModeHighQualityFormat
import platform.Photos.PHVideoRequestOptionsVersionCurrent
import kotlin.coroutines.resume

internal actual fun platformVideoSourceResolver(): VideoSourceResolver =
  VideoSourceResolver { video ->
    when (video) {
      is VideoRef.Asset -> assetUrl(video.id)?.let(MediaSource::ofUri)
      is VideoRef.Kept -> MediaSource.of(PlatformFile(keptVideosDirectory(), video.name).path)
      is VideoRef.File, is VideoRef.Uri -> video.toMediaSource()
    }
  }

/**
 * The URL of the asset's video file, downloaded from iCloud first when it is not on the device.
 * Null when the asset is gone, may not be read, or is not one file: a slow-motion video comes back
 * as a composition, which has no URL.
 */
private suspend fun assetUrl(id: String): String? {
  val asset = photoLibraryAsset(id) ?: return null
  val options =
    PHVideoRequestOptions().apply {
      networkAccessAllowed = true
      version = PHVideoRequestOptionsVersionCurrent
      deliveryMode = PHVideoRequestOptionsDeliveryModeHighQualityFormat
    }
  return suspendCancellableCoroutine { continuation ->
    val request =
      PHImageManager.defaultManager().requestAVAssetForVideo(asset, options) { video, _, _ ->
        continuation.resume((video as? AVURLAsset)?.URL?.absoluteString)
      }
    continuation.invokeOnCancellation { PHImageManager.defaultManager().cancelImageRequest(request) }
  }
}
