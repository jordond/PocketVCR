package com.pocketvcr.core.platform.library

import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.VideoPage
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import platform.Foundation.NSSortDescriptor
import platform.Photos.PHAsset
import platform.Photos.PHAssetMediaTypeVideo
import platform.Photos.PHChange
import platform.Photos.PHFetchOptions
import platform.Photos.PHFetchResult
import platform.Photos.PHPhotoLibrary
import platform.Photos.PHPhotoLibraryChangeObserverProtocol
import platform.darwin.NSObject
import kotlin.concurrent.AtomicReference
import kotlin.time.Duration.Companion.seconds

private const val CreationDateKey = "creationDate"

internal actual fun platformVideoLibrary(io: CoroutineDispatcher): VideoLibrary = PhotoKitVideoLibrary(io)

internal class PhotoKitVideoLibrary(
  private val dispatcher: CoroutineDispatcher,
) : VideoLibrary {
  private val fetched = AtomicReference<PHFetchResult?>(null)

  override fun access(): LibraryAccess = libraryAccessOf(photoLibraryStatus())

  // Registering an observer makes the system ask for access, so nothing is observed until the user has been asked.
  override val changes: Flow<Unit> =
    callbackFlow {
      if (access() == LibraryAccess.PickerOnly) {
        awaitClose { }
        return@callbackFlow
      }
      val observer =
        LibraryObserver { change ->
          val current = fetched.value
          if (current == null || change.changeDetailsForFetchResult(current) != null) trySend(Unit)
        }
      val library = PHPhotoLibrary.sharedPhotoLibrary()
      library.registerChangeObserver(observer)
      awaitClose { library.unregisterChangeObserver(observer) }
    }

  @OptIn(ExperimentalForeignApi::class)
  override suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage =
    withContext(dispatcher) {
      val result = resultFor(offset)
      val total = result.count.toInt()
      val videos =
        pageRange(offset, size, total).mapNotNull { index ->
          (result.objectAtIndex(index.toULong()) as? PHAsset)?.toDeviceVideo()
        }
      VideoPage(videos, total)
    }

  /**
   * Reads later pages from the first page's snapshot, so paging never mixes two states of the library. The
   * first page takes a fresh one, so a change missed while nothing collected [changes] cannot go stale.
   */
  private fun resultFor(offset: Int): PHFetchResult {
    fetched.value?.takeIf { offset > 0 }?.let { return it }
    val options =
      PHFetchOptions().apply {
        sortDescriptors = listOf(NSSortDescriptor(key = CreationDateKey, ascending = false))
      }
    return PHAsset.fetchAssetsWithMediaType(PHAssetMediaTypeVideo, options).also { fetched.value = it }
  }
}

private fun PHAsset.toDeviceVideo(): DeviceVideo =
  DeviceVideo(
    id = DeviceVideoId(localIdentifier),
    video = VideoRef.Asset(localIdentifier),
    duration = duration.seconds,
    recordedAt = creationDate?.toInstant(),
  )

private class LibraryObserver(
  private val onChanged: (PHChange) -> Unit,
) : NSObject(),
  PHPhotoLibraryChangeObserverProtocol {
  override fun photoLibraryDidChange(changeInstance: PHChange) = onChanged(changeInstance)
}
