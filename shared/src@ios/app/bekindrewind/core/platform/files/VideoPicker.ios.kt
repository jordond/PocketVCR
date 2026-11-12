package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import app.bekindrewind.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.path
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSItemProvider
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Photos.PHAccessLevelReadWrite
import platform.Photos.PHPhotoLibrary
import platform.PhotosUI.PHPickerConfiguration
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
 * FileKit's picker drops the asset identifier and returns a temporary copy, which the system
 * clears, so a tape made from it stops playing. This one keeps the identifier.
 */
@Composable
actual fun rememberVideoPicker(onPicked: (VideoRef) -> Unit): VideoPicker {
  val picked by rememberUpdatedState(onPicked)
  val host = LocalUIViewController.current
  val delegate = remember { PickedVideoDelegate { picked(it) } }
  return remember(host, delegate) { VideoPicker { presentPicker(host, delegate) } }
}

/**
 * Asks to read the library first, because an asset identifier can be opened later only with that
 * access. The picker is shown whatever the answer is.
 */
private fun presentPicker(
  host: UIViewController,
  delegate: PickedVideoDelegate,
) {
  PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelReadWrite) {
    dispatch_async(dispatch_get_main_queue()) {
      val configuration = PHPickerConfiguration(PHPhotoLibrary.sharedPhotoLibrary())
      configuration.filter = PHPickerFilter.videosFilter
      val picker = PHPickerViewController(configuration)
      picker.delegate = delegate
      host.presentViewController(picker, animated = true, completion = null)
    }
  }
}

private class PickedVideoDelegate(
  private val onPicked: (VideoRef) -> Unit,
) : NSObject(),
  PHPickerViewControllerDelegateProtocol {
  override fun picker(
    picker: PHPickerViewController,
    didFinishPicking: List<*>,
  ) {
    picker.dismissViewControllerAnimated(true, completion = null)
    val result = didFinishPicking.firstOrNull() as? PHPickerResult ?: return
    val asset = result.assetIdentifier?.takeIf { photoLibraryAsset(it) != null }
    if (asset != null) {
      onPicked(VideoRef.Asset(asset))
    } else {
      result.itemProvider.keepMovie(onPicked)
    }
  }
}

/**
 * The way in when the library may not be read: the picker's copy of the video, kept in the app's
 * own storage so the tape goes on playing.
 */
private fun NSItemProvider.keepMovie(onKept: (VideoRef) -> Unit) {
  loadFileRepresentationForTypeIdentifier(MovieType) { url, _ ->
    val kept = url?.moveToKeptVideos()
    if (kept != null) dispatch_async(dispatch_get_main_queue()) { onKept(kept) }
  }
}

/** The provider's file is deleted when its callback returns, so it is taken inside it. */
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
