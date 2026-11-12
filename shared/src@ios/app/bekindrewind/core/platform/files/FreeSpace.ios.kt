package app.bekindrewind.core.platform.files

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.path
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLVolumeAvailableCapacityForImportantUsageKey

internal actual fun platformFreeSpace(): FreeSpace = FreeSpace { cacheVolumeCapacity() }

@OptIn(ExperimentalForeignApi::class)
private fun cacheVolumeCapacity(): Long? {
  val key = NSURLVolumeAvailableCapacityForImportantUsageKey ?: return null
  val values = NSURL.fileURLWithPath(FileKit.cacheDir.path).resourceValuesForKeys(listOf(key), error = null)
  return (values?.get(key) as? NSNumber)?.longLongValue
}
