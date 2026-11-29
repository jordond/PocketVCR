package com.pocketvcr.core.platform.storage

import co.touchlab.kermit.Logger
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

private const val KeptVideosDirectory = "videos"
private val Log = Logger.withTag("Directories")

/**
 * In Application Support and out of backups: a kept video can be as large as the original the library already holds.
 */
internal fun keptVideosDirectory(): PlatformFile = unsavedSupportDirectory(KeptVideosDirectory)

/**
 * Out of backups too: a copy is large and can be made again.
 */
internal actual fun copiesDirectory(): PlatformFile = unsavedSupportDirectory(CopiesDirectory)

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun unsavedSupportDirectory(name: String): PlatformFile {
  val support = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first()
  val path = "$support/$name"
  memScoped {
    val error = alloc<ObjCObjectVar<NSError?>>()
    val made =
      NSFileManager.defaultManager.createDirectoryAtPath(
        path,
        withIntermediateDirectories = true,
        attributes = null,
        error = error.ptr,
      )
    if (!made) Log.w { "Could not make the $name directory: ${error.value?.localizedDescription}" }
    val excluded =
      NSURL
        .fileURLWithPath(
          path,
          isDirectory = true,
        ).setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = error.ptr)
    if (!excluded) Log.w { "Could not leave the $name directory out of backups: ${error.value?.localizedDescription}" }
  }
  return PlatformFile(path)
}
