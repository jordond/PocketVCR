package app.bekindrewind.core.platform.files

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.databasesDir
import io.github.vinceglb.filekit.path

/** Where the database called [name] is kept in the app's own storage. */
fun databasePath(name: String): String = PlatformFile(FileKit.databasesDir, name).path

private const val LabelsDirectory = "labels"

/**
 * The directory of the tapes' label pictures. It is in the cache, which is not backed up and which
 * the system may empty, because a label picture can be made again from its video.
 */
fun labelsDirectory(): PlatformFile = PlatformFile(FileKit.cacheDir, LabelsDirectory)

private const val ExportsDirectory = "exports"

/**
 * The directory the exports are written to. It is in the cache because an export is saved or
 * shared straight away and is not wanted after that.
 */
fun exportsDirectory(): PlatformFile = PlatformFile(FileKit.cacheDir, ExportsDirectory)
