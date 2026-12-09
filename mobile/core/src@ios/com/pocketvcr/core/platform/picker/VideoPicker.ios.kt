package com.pocketvcr.core.platform.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.askPhotoLibraryAccess
import com.pocketvcr.core.platform.library.photoLibraryAsset
import com.pocketvcr.core.platform.storage.keptVideosDirectory
import io.github.vinceglb.filekit.path
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSItemProvider
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Photos.PHPhotoLibrary
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerConfigurationSelectionOrdered
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private const val MovieType = "public.movie"

/**
 * Replaces FileKit's picker, which drops the asset identifier and returns a temporary copy the system
 * clears, so its tape stops playing. Keeps the identifier and numbers
 * it so the videos come back in the order picked.
 */
@Composable
internal actual fun rememberVideoPicker(onPicked: (List<VideoRef>) -> Unit): VideoPicker {
  val picked by rememberUpdatedState(onPicked)
  val host = LocalUIViewController.current
  val delegate = remember { PickedVideoDelegate { picked(it) } }
  return remember(host, delegate) { VideoPicker { several -> presentPicker(host, delegate, several) } }
}

// An asset identifier opens later only with library access, so ask first. The picker shows whatever the answer.
private fun presentPicker(
  host: UIViewController,
  delegate: PickedVideoDelegate,
  several: Boolean,
) {
  askPhotoLibraryAccess {
    val configuration = PHPickerConfiguration(PHPhotoLibrary.sharedPhotoLibrary())
    configuration.filter = PHPickerFilter.videosFilter
    // Zero is no limit.
    configuration.selectionLimit = if (several) 0 else 1
    configuration.selection = PHPickerConfigurationSelectionOrdered
    val picker = PHPickerViewController(configuration)
    picker.delegate = delegate
    host.presentViewController(picker, animated = true, completion = null)
  }
}

private class PickedVideoDelegate(
  private val onPicked: (List<VideoRef>) -> Unit,
) : NSObject(),
  PHPickerViewControllerDelegateProtocol {
  override fun picker(
    picker: PHPickerViewController,
    didFinishPicking: List<*>,
  ) {
    picker.dismissViewControllerAnimated(true, completion = null)
    val results = didFinishPicking.filterIsInstance<PHPickerResult>()
    if (results.isEmpty()) return
    val refs = arrayOfNulls<VideoRef>(results.size)
    var pending = results.size
    val settle = { index: Int, ref: VideoRef? ->
      refs[index] = ref
      pending--
      if (pending == 0) refs.filterNotNull().takeIf { it.isNotEmpty() }?.let(onPicked)
    }
    results.forEachIndexed { index, result ->
      val asset = result.assetIdentifier?.takeIf { photoLibraryAsset(it) != null }
      if (asset != null) {
        settle(index, VideoRef.Asset(asset))
      } else {
        result.itemProvider.keepMovie { settle(index, it) }
      }
    }
  }
}

// Without library access, keeps the picker's copy in app storage so the tape goes on playing.
private fun NSItemProvider.keepMovie(onKept: (VideoRef?) -> Unit) {
  loadFileRepresentationForTypeIdentifier(MovieType) { url, _ ->
    val kept = url?.moveToKeptVideos()
    dispatch_async(dispatch_get_main_queue()) { onKept(kept) }
  }
}

// The provider deletes its file when the callback returns, so it is taken inside it.
@OptIn(ExperimentalForeignApi::class)
private fun NSURL.moveToKeptVideos(): VideoRef.Kept? {
  val source = path ?: return null
  val files = NSFileManager.defaultManager
  val directory = keptVideosDirectory().path
  val name = listOfNotNull(NSUUID().UUIDString, pathExtension?.takeIf(String::isNotEmpty)).joinToString(".")
  val destination = "$directory/$name"
  val taken =
    files.moveItemAtPath(source, toPath = destination, error = null) ||
      files.copyItemAtPath(source, toPath = destination, error = null)
  return VideoRef.Kept(name).takeIf { taken }
}
