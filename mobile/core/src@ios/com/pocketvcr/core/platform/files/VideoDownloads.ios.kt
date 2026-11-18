package com.pocketvcr.core.platform.files

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.VideoRef
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Photos.PHAsset
import platform.Photos.PHImageManager
import platform.Photos.PHImageResultIsInCloudKey
import platform.Photos.PHVideoRequestOptions
import platform.Photos.PHVideoRequestOptionsDeliveryModeHighQualityFormat
import platform.Photos.PHVideoRequestOptionsVersionCurrent
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

internal actual fun platformVideoDownloads(): VideoDownloads = PhotoLibraryDownloads

/** The videos of the photo library that iCloud holds and the device does not. */
private object PhotoLibraryDownloads : VideoDownloads {
  override suspend fun pending(video: VideoRef): PendingVideo? {
    val asset = (video as? VideoRef.Asset)?.let { photoLibraryAsset(it.id) } ?: return null
    return if (onlyInCloud(asset)) PendingVideo(asset.duration.seconds, asset.displaySize()) else null
  }

  /** PhotoKit gives an asset's pixel size as it is shown, with its rotation applied. */
  private fun PHAsset.displaySize(): IntSize? =
    IntSize(pixelWidth.toInt(), pixelHeight.toInt()).takeIf { it.width > 0 && it.height > 0 }

  @OptIn(ExperimentalForeignApi::class)
  override fun download(video: VideoRef): Flow<DownloadProgress> {
    val asset = (video as? VideoRef.Asset)?.let { photoLibraryAsset(it.id) } ?: return flowOf(DownloadProgress.Failed)
    return callbackFlow {
      val options =
        videoOptions(network = true).apply {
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

  /** PhotoKit says a video is in iCloud only by refusing to hand it over when it may not use the network. */
  private suspend fun onlyInCloud(asset: PHAsset): Boolean =
    suspendCancellableCoroutine { continuation ->
      val request =
        PHImageManager.defaultManager().requestAVAssetForVideo(asset, videoOptions(network = false)) { local, _, info ->
          continuation.resume(local == null && info?.get(PHImageResultIsInCloudKey).isTrue())
        }
      continuation.invokeOnCancellation { PHImageManager.defaultManager().cancelImageRequest(request) }
    }

  private fun videoOptions(network: Boolean) =
    PHVideoRequestOptions().apply {
      networkAccessAllowed = network
      version = PHVideoRequestOptionsVersionCurrent
      deliveryMode = PHVideoRequestOptionsDeliveryModeHighQualityFormat
    }

  private fun Any?.isTrue(): Boolean =
    when (this) {
      is Boolean -> this
      is Number -> toInt() != 0
      else -> false
    }
}
