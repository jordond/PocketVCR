package com.pocketvcr.core.platform.storage

import co.touchlab.kermit.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey

private val Log = Logger.withTag("BackupExclusion")

// Replacing a store's file drops the mark, so a caller marks it again after each write.
private object FileBackupExclusion : BackupExclusion {
  override fun exclude(name: String) {
    if (!excludeFromBackup(persistedFile(name).toString())) {
      Log.w {
        "Could not leave the persisted value $name out of backups"
      }
    }
  }
}

/**
 * Leaves the file out of iCloud and computer backups. False when it could not, as when there is no file.
 */
@OptIn(ExperimentalForeignApi::class)
internal fun excludeFromBackup(path: String): Boolean =
  NSURL.fileURLWithPath(path).setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)

internal actual fun platformBackupExclusion(): BackupExclusion = FileBackupExclusion
