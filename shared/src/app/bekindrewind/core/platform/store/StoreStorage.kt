package app.bekindrewind.core.platform.store

import androidx.datastore.core.Storage
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import okio.FileSystem
import okio.Path

/** Where a store's bytes are kept: a file where there is a file system, the browser's storage on web. */
internal interface StoreStorage {
  fun <T> create(
    name: String,
    serializer: OkioSerializer<T>,
  ): Storage<T>
}

/** One file per store, `<name>.json`, in [directory]. */
internal class FileStoreStorage(
  private val fileSystem: FileSystem,
  private val directory: () -> Path,
) : StoreStorage {
  override fun <T> create(
    name: String,
    serializer: OkioSerializer<T>,
  ): Storage<T> = OkioStorage(fileSystem, serializer) { directory() / "$name.json" }
}

internal expect fun platformStoreStorage(): StoreStorage

@BindingContainer
@ContributesTo(AppScope::class)
internal object StoreBindings {
  @Provides
  fun provideStoreStorage(): StoreStorage = platformStoreStorage()
}
