package app.bekindrewind.core.platform.files

import io.github.vinceglb.filekit.PlatformFile

internal const val CopiesDirectory = "copies"

/**
 * The directory of the copies the deck plays in place of larger videos. It is not in the
 * cache, because a copy takes minutes to make again, and it is left out of backups where the
 * platform has them, because it can be.
 */
internal expect fun copiesDirectory(): PlatformFile
