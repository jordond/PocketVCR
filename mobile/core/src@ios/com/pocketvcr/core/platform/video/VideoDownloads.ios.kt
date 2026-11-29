package com.pocketvcr.core.platform.video

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.photoKitVideoOptions
import com.pocketvcr.core.platform.library.photoLibraryAsset
import com.pocketvcr.core.platform.library.requestVideo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import platform.Photos.PHAsset
import platform.Photos.PHImageManager
import platform.Photos.PHImageResultIsInCloudKey
import kotlin.time.Duration.Companion.seconds

internal actual fun platformVideoDownloads(): VideoDownloads = PhotoLibraryDownloads

// Videos iCloud holds and the device does not.
private object PhotoLibraryDownloads : VideoDownloads {
  override suspend fun pending(video: VideoRef): PendingVideo? {
    val asset = (video as? VideoRef.Asset)?.let { photoLibraryAsset(it.id) } ?: return null
    return if (onlyInCloud(asset)) PendingVideo(asset.duration.seconds, asset.displaySize()) else null
  }

  // Rotation applied.
  private fun PHAsset.displaySize(): IntSize? =
    IntSize(pixelWidth.toInt(), pixelHeight.toInt()).takeIf { it.width > 0 && it.height > 0 }

  @OptIn(ExperimentalForeignApi::class)
  override fun download(video: VideoRef): Flow<DownloadProgress> {
    val asset = (video as? VideoRef.Asset)?.let { photoLibraryAsset(it.id) } ?: return flowOf(DownloadProgress.Failed)
    return callbackFlow {
      val options =
        photoKitVideoOptions(network = true).apply {
          progressHandler = { fraction, _, _, _ -> trySend(DownloadProgress.Running(fraction.toFloat())) }
        }
      val request =
        PHImageManager.defaultManager().requestAVAssetForVideo(asset, options) { downloaded, _, _ ->
          trySend(if (downloaded != null) DownloadProgress.Finished else DownloadProgress.Failed)
          close()
        }
      awaitClose { PHImageManager.defaultManager().cancelImageRequest(request) }
    }
  }

  // PhotoKit tells a video is in iCloud only by refusing it when it may not use the network.
  private suspend fun onlyInCloud(asset: PHAsset): Boolean =
    asset.requestVideo(
      network = false,
    ) { local, info -> local == null && info?.get(PHImageResultIsInCloudKey).isTrue() }

  private fun Any?.isTrue(): Boolean =
    when (this) {
      is Boolean -> this
      is Number -> toInt() != 0
      else -> false
    }
}
