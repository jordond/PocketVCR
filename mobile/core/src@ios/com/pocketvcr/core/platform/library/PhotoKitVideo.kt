package com.pocketvcr.core.platform.library

import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAsset
import platform.Photos.PHAsset
import platform.Photos.PHImageManager
import platform.Photos.PHVideoRequestOptions
import platform.Photos.PHVideoRequestOptionsDeliveryModeHighQualityFormat
import platform.Photos.PHVideoRequestOptionsVersionCurrent
import kotlin.coroutines.resume

/**
 * The current version at full quality, fetched from iCloud only when [network] allows it.
 */
internal fun photoKitVideoOptions(network: Boolean): PHVideoRequestOptions =
  PHVideoRequestOptions().apply {
    networkAccessAllowed = network
    version = PHVideoRequestOptionsVersionCurrent
    deliveryMode = PHVideoRequestOptionsDeliveryModeHighQualityFormat
  }

/**
 * Gives what [answer] makes of the video, or null, with the request's info. A cancelled caller cancels the request.
 */
internal suspend fun <T> PHAsset.requestVideo(
  network: Boolean,
  answer: (video: AVAsset?, info: Map<Any?, *>?) -> T,
): T =
  suspendCancellableCoroutine { continuation ->
    val request =
      PHImageManager.defaultManager().requestAVAssetForVideo(this, photoKitVideoOptions(network)) { video, _, info ->
        continuation.resume(answer(video, info))
      }
    continuation.invokeOnCancellation { PHImageManager.defaultManager().cancelImageRequest(request) }
  }
