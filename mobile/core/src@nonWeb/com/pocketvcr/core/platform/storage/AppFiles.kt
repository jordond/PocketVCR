package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.databasesDir
import io.github.vinceglb.filekit.path

internal fun databasePath(name: String): String = PlatformFile(FileKit.databasesDir, name).path

private const val LabelsDirectory = "labels"

/**
 * In the cache, which is not backed up and the system may empty, since a label picture can be made again.
 */
internal fun labelsDirectory(): PlatformFile = PlatformFile(FileKit.cacheDir, LabelsDirectory)

private const val ExportsDirectory = "exports"

/**
 * In the cache, since an export is saved or shared straight away.
 */
internal fun exportsDirectory(): PlatformFile = PlatformFile(FileKit.cacheDir, ExportsDirectory)
