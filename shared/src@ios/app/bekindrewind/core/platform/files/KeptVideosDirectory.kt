package app.bekindrewind.core.platform.files

import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

private const val KeptVideosDirectory = "videos"

/**
 * The directory of the videos the app keeps its own copy of. It is in Application Support
 * and not in Documents, and is left out of backups: a kept video can be as large as the original,
 * which the user's photo library already holds.
 */
internal fun keptVideosDirectory(): PlatformFile = unsavedSupportDirectory(KeptVideosDirectory)

/** In Application Support for the same reasons: a copy is large and can be made again. */
internal actual fun copiesDirectory(): PlatformFile = unsavedSupportDirectory(CopiesDirectory)

@OptIn(ExperimentalForeignApi::class)
private fun unsavedSupportDirectory(name: String): PlatformFile {
  val support = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first()
  val path = "$support/$name"
  NSFileManager.defaultManager.createDirectoryAtPath(
    path,
    withIntermediateDirectories = true,
    attributes = null,
    error = null,
  )
  NSURL
    .fileURLWithPath(
      path,
      isDirectory = true,
    ).setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
  return PlatformFile(path)
}
