package com.pocketvcr.core.platform.library

import com.pocketvcr.core.model.library.LibraryAccess
import platform.Photos.PHAccessLevelReadWrite
import platform.Photos.PHAsset
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHAuthorizationStatusNotDetermined
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationState
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

/**
 * Null when the asset is gone or the app may not read it, which PhotoKit does not tell apart.
 */
internal fun photoLibraryAsset(id: String): PHAsset? =
  PHAsset.fetchAssetsWithLocalIdentifiers(listOf(id), null).firstObject as? PHAsset

internal fun photoLibraryLimited(): Boolean = photoLibraryStatus() == PHAuthorizationStatusLimited

internal fun photoLibraryStatus(): Long = PHPhotoLibrary.authorizationStatusForAccessLevel(PHAccessLevelReadWrite)

internal fun libraryAccessOf(status: Long): LibraryAccess =
  when (status) {
    PHAuthorizationStatusAuthorized -> LibraryAccess.Full
    PHAuthorizationStatusLimited -> LibraryAccess.Limited
    PHAuthorizationStatusNotDetermined -> LibraryAccess.PickerOnly
    else -> LibraryAccess.None
  }

internal fun pageRange(
  offset: Int,
  size: Int,
  total: Int,
): IntRange = offset.coerceAtLeast(0) until (offset.coerceAtLeast(0) + size).coerceAtMost(total)

/**
 * Prompts only when the answer is not yet known. After "Limit Access" the selection sheet is still up
 * when PhotoKit answers and the app is not active, so a screen change then is lost. [onAnswered] waits
 * for both and runs on the main queue.
 */
internal fun askPhotoLibraryAccess(onAnswered: () -> Unit) {
  if (photoLibraryStatus() != PHAuthorizationStatusNotDetermined) {
    onAnswered()
    return
  }
  PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelReadWrite) {
    dispatch_async(dispatch_get_main_queue()) { whenSettled(SettleAttempts, onAnswered) }
  }
}

private fun whenSettled(
  attemptsLeft: Int,
  action: () -> Unit,
) {
  if (attemptsLeft <= 0 || appSettled()) {
    action()
    return
  }
  val retryAt = dispatch_time(DISPATCH_TIME_NOW, SettlePollNanos)
  dispatch_after(retryAt, dispatch_get_main_queue()) { whenSettled(attemptsLeft - 1, action) }
}

@Suppress("DEPRECATION")
private fun appSettled(): Boolean {
  val application = UIApplication.sharedApplication
  val presenting = application.keyWindow?.rootViewController?.presentedViewController != null
  return application.applicationState == UIApplicationState.UIApplicationStateActive && !presenting
}

private const val SettleAttempts = 50
private const val SettlePollNanos = 100_000_000L
