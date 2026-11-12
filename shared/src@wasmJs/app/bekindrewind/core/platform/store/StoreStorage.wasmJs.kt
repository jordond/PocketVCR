package app.bekindrewind.core.platform.store

import androidx.datastore.core.Storage
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.WebLocalStorage

/** One `localStorage` entry per store, keyed by its name. */
private object LocalStoreStorage : StoreStorage {
  override fun <T> create(
    name: String,
    serializer: OkioSerializer<T>,
  ): Storage<T> = WebLocalStorage(serializer, name)
}

internal actual fun platformStoreStorage(): StoreStorage = LocalStoreStorage
