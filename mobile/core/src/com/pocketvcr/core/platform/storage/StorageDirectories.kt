package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile

internal fun interface StorageDirectories {
  /**
   * Safe for many callers at once. Throws when it cannot be made, as when a file has its name.
   */
  fun ensure(directory: PlatformFile)
}
