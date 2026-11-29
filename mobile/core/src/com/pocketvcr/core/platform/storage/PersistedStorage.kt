package com.pocketvcr.core.platform.storage

import androidx.datastore.core.Storage
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import okio.FileSystem
import okio.Path

/**
 * A file where there is a file system, the browser's storage on web.
 */
internal interface PersistedStorage {
  fun <T> create(
    name: String,
    serializer: OkioSerializer<T>,
  ): Storage<T>
}

/**
 * `<name>.json` in [directory].
 */
internal class FilePersistedStorage(
  private val fileSystem: FileSystem,
  private val directory: () -> Path,
) : PersistedStorage {
  override fun <T> create(
    name: String,
    serializer: OkioSerializer<T>,
  ): Storage<T> = OkioStorage(fileSystem, serializer) { directory() / "$name.json" }
}

internal expect fun platformPersistedStorage(): PersistedStorage

@BindingContainer
@ContributesTo(AppScope::class)
internal object PersistedStorageBindings {
  @Provides
  fun providePersistedStorage(): PersistedStorage = platformPersistedStorage()
}
