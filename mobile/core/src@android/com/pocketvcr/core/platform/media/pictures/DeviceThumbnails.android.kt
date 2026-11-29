package com.pocketvcr.core.platform.media.pictures

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.platform.app.AppContext
import com.pocketvcr.core.platform.library.videoCollection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val CacheBudgetBytes = 24 * 1024 * 1024
private const val Concurrency = 4
private const val ApiLoadThumbnail = 29
private const val CacheInitialCapacity = 64
private const val CacheLoadFactor = 0.75f
private val Log = Logger.withTag("DeviceThumbnails")

private class CachedThumbnail(
  val image: ImageBitmap,
  val bytes: Int,
)

internal actual fun platformDeviceThumbnails(io: CoroutineDispatcher): DeviceThumbnails =
  MediaStoreDeviceThumbnails(AppContext.context, io)

internal class MediaStoreDeviceThumbnails(
  context: Context,
  private val dispatcher: CoroutineDispatcher,
  private val sdk: Int = Build.VERSION.SDK_INT,
) : DeviceThumbnails {
  private val resolver: ContentResolver = context.contentResolver
  private val limit = Semaphore(Concurrency)
  private val lock = Mutex()
  private val cache = LinkedHashMap<ThumbnailKey, CachedThumbnail>(CacheInitialCapacity, CacheLoadFactor, true)
  private var cachedBytes = 0

  override suspend fun thumbnail(
    id: DeviceVideoId,
    sizePx: Int,
  ): ImageBitmap? {
    val key = ThumbnailKey(id, sizePx)
    lock.withLock { cache[key] }?.let { return it.image }
    val bitmap =
      try {
        limit.withPermit { withContext(dispatcher) { load(id, sizePx) } }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: OperationCanceledException) {
        currentCoroutineContext().ensureActive()
        null
      } catch (failure: Exception) {
        Log.w(failure) { "No thumbnail for video ${id.value}" }
        null
      } ?: return null
    val image = bitmap.asImageBitmap()
    lock.withLock { remember(key, CachedThumbnail(image, bitmap.allocationByteCount)) }
    return image
  }

  // Drops the least recently used first, but keeps the newest even when it alone is over the budget.
  private fun remember(
    key: ThumbnailKey,
    entry: CachedThumbnail,
  ) {
    cache.put(key, entry)?.let { cachedBytes -= it.bytes }
    cachedBytes += entry.bytes
    val oldest = cache.entries.iterator()
    while (cachedBytes > CacheBudgetBytes && cache.size > 1 && oldest.hasNext()) {
      cachedBytes -= oldest.next().value.bytes
      oldest.remove()
    }
  }

  private suspend fun load(
    id: DeviceVideoId,
    sizePx: Int,
  ): Bitmap? {
    val rowId = id.value.toLongOrNull() ?: return null
    return loadUnscaled(rowId, sizePx)?.scaledToShortSide(sizePx)
  }

  // Before API 29 the size is not asked for, and the mini kind is 512 by 384 whatever [sizePx] is.
  private suspend fun loadUnscaled(
    rowId: Long,
    sizePx: Int,
  ): Bitmap? =
    if (sdk >= ApiLoadThumbnail) {
      val uri = ContentUris.withAppendedId(videoCollection(), rowId)
      val signal = CancellationSignal()
      coroutineScope {
        val watcher =
          launch {
            try {
              awaitCancellation()
            } finally {
              signal.cancel()
            }
          }
        try {
          resolver.loadThumbnail(uri, Size(sizePx, sizePx), signal)
        } finally {
          watcher.cancel()
        }
      }
    } else {
      @Suppress("DEPRECATION")
      MediaStore.Video.Thumbnails.getThumbnail(resolver, rowId, MediaStore.Video.Thumbnails.MINI_KIND, null)
    }
}

private fun Bitmap.scaledToShortSide(sizePx: Int): Bitmap {
  val shortSide = minOf(width, height)
  if (shortSide <= sizePx) return this
  val factor = sizePx.toFloat() / shortSide
  return Bitmap.createScaledBitmap(
    this,
    maxOf(1, (width * factor).roundToInt()),
    maxOf(1, (height * factor).roundToInt()),
    true,
  )
}
