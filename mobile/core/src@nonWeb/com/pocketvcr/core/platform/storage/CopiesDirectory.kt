package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile

internal const val CopiesDirectory = "copies"

/**
 * Not in the cache, since a copy takes minutes to make again, and out of cloud backups. A move to a new
 * phone takes it along on Android 12 and later.
 */
internal expect fun copiesDirectory(): PlatformFile
