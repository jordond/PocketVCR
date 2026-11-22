package com.pocketvcr.core.platform.store

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.filesDir
import io.github.vinceglb.filekit.path
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

private const val StoreDirectory = "store"

private fun storeDirectory(): Path = FileKit.filesDir.path.toPath() / StoreDirectory

/** The file of the store called [name], as [FileStoreStorage] names it. */
internal fun storeFile(name: String): Path = storeDirectory() / "$name.json"

internal actual fun platformStoreStorage(): StoreStorage = FileStoreStorage(FileSystem.SYSTEM, ::storeDirectory)
