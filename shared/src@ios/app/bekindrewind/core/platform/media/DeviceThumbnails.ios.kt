package app.bekindrewind.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import app.bekindrewind.core.domain.library.DeviceVideoId
import app.bekindrewind.core.platform.files.photoLibraryAsset
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSNumber
import platform.Photos.PHAsset
import platform.Photos.PHCachingImageManager
import platform.Photos.PHImageCancelledKey
import platform.Photos.PHImageContentModeAspectFill
import platform.Photos.PHImageErrorKey
import platform.Photos.PHImageRequestOptions
import platform.Photos.PHImageRequestOptionsDeliveryModeHighQualityFormat
import platform.Photos.PHImageRequestOptionsResizeModeFast
import platform.Photos.PHImageResultIsDegradedKey
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.posix.memcpy
import kotlin.coroutines.resume

private const val CacheCapacity = 100
private const val JpegQuality = 0.9

internal actual fun platformDeviceThumbnails(): DeviceThumbnails = PhotoKitDeviceThumbnails()

private data class ThumbnailKey(
  val id: DeviceVideoId,
  val sizePx: Int,
)

internal class PhotoKitDeviceThumbnails(
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : DeviceThumbnails {
  private val manager = PHCachingImageManager()
  private val cache = LinkedHashMap<ThumbnailKey, ImageBitmap>()
  private val lock = Mutex()

  override suspend fun thumbnail(
    id: DeviceVideoId,
    sizePx: Int,
  ): ImageBitmap? {
    val key = ThumbnailKey(id, sizePx)
    lock.withLock { cache.remove(key)?.also { cache[key] = it } }?.let { return it }
    val bitmap =
      try {
        withContext(dispatcher) {
          val asset = photoLibraryAsset(id.value) ?: return@withContext null
          requestImage(asset, sizePx)?.toImageBitmap()
        }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        null
      } ?: return null
    lock.withLock {
      cache[key] = bitmap
      if (cache.size > CacheCapacity) cache.remove(cache.keys.first())
    }
    return bitmap
  }

  @OptIn(ExperimentalForeignApi::class)
  private suspend fun requestImage(
    asset: PHAsset,
    sizePx: Int,
  ): UIImage? {
    val options =
      PHImageRequestOptions().apply {
        deliveryMode = PHImageRequestOptionsDeliveryModeHighQualityFormat
        resizeMode = PHImageRequestOptionsResizeModeFast
        networkAccessAllowed = false
      }
    return suspendCancellableCoroutine { continuation ->
      val request =
        manager.requestImageForAsset(
          asset,
          targetSize = CGSizeMake(sizePx.toDouble(), sizePx.toDouble()),
          contentMode = PHImageContentModeAspectFill,
          options = options,
        ) { image, info ->
          if (!info.flagged(PHImageResultIsDegradedKey) && continuation.isActive) {
            val failed = info.flagged(PHImageCancelledKey) || info?.get(PHImageErrorKey) != null
            continuation.resume(if (failed) null else image)
          }
        }
      continuation.invokeOnCancellation { manager.cancelImageRequest(request) }
    }
  }
}

internal fun Map<Any?, *>?.flagged(key: String?): Boolean =
  when (val value = this?.get(key)) {
    is Boolean -> value
    is NSNumber -> value.boolValue
    else -> false
  }

private fun UIImage.toImageBitmap(): ImageBitmap? =
  UIImageJPEGRepresentation(this, JpegQuality)?.toByteArray()?.decodeToImageBitmap()

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
  val copy = ByteArray(length.toInt())
  if (copy.isNotEmpty()) copy.usePinned { memcpy(it.addressOf(0), bytes, length) }
  return copy
}
