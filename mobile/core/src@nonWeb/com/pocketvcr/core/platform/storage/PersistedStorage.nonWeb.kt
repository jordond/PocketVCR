package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.filesDir
import io.github.vinceglb.filekit.path
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

private const val PersistedDirectory = "store"

private fun persistedDirectory(): Path = FileKit.filesDir.path.toPath() / PersistedDirectory

/**
 * Named as [FilePersistedStorage] names it.
 */
internal fun persistedFile(name: String): Path = persistedDirectory() / "$name.json"

internal actual fun platformPersistedStorage(): PersistedStorage =
  FilePersistedStorage(FileSystem.SYSTEM, ::persistedDirectory)
