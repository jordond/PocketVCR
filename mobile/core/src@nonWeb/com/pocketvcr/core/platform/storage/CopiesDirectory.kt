package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile

internal const val CopiesDirectory = "copies"

/**
 * Not in the cache, since a copy takes minutes to make again, and out of backups where the platform has them.
 */
internal expect fun copiesDirectory(): PlatformFile
