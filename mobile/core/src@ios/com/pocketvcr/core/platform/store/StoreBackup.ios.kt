package com.pocketvcr.core.platform.store

import co.touchlab.kermit.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey

private val Log = Logger.withTag("StoreBackup")

/**
 * Marks the store's file itself. A store is rewritten by replacing its file, which drops the mark,
 * so a caller marks it again after each write; a store written once, as the install id is, keeps it.
 */
private object FileStoreBackup : StoreBackup {
  override fun exclude(name: String) {
    if (!excludeFromBackup(storeFile(name).toString())) Log.w { "Could not leave the store $name out of backups" }
  }
}

/** Marks the file at [path] as left out of iCloud and computer backups. False when it could not, as when there is no file. */
@OptIn(ExperimentalForeignApi::class)
internal fun excludeFromBackup(path: String): Boolean =
  NSURL.fileURLWithPath(path).setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)

internal actual fun platformStoreBackup(): StoreBackup = FileStoreBackup
