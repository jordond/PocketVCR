package app.bekindrewind.core.platform.store

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.filesDir
import io.github.vinceglb.filekit.path
import okio.FileSystem
import okio.Path.Companion.toPath

private const val StoreDirectory = "store"

internal actual fun platformStoreStorage(): StoreStorage =
  FileStoreStorage(FileSystem.SYSTEM) { FileKit.filesDir.path.toPath() / StoreDirectory }
