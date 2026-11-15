package com.pocketvcr.core.platform.store

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioSerializer
import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.BufferedSource
import okio.IOException

/** A field that a later version removed is skipped, so the rest of the stored value is kept. */
private val StoredJson = Json { ignoreUnknownKeys = true }

internal class DataStoreStore<T>(
  private val dataStore: DataStore<T>,
  default: T,
) : Store<T> {
  override val data: Flow<T> = dataStore.data.catch { if (it is IOException) emit(default) else throw it }

  override suspend fun update(block: (T) -> T) {
    dataStore.updateData { block(it) }
  }
}

/** Reports JSON that no longer fits [serializer] as corruption, which DataStore answers with the default. */
internal class JsonOkioSerializer<T>(
  private val serializer: KSerializer<T>,
  override val defaultValue: T,
) : OkioSerializer<T> {
  override suspend fun readFrom(source: BufferedSource): T =
    try {
      StoredJson.decodeFromString(serializer, source.readUtf8())
    } catch (e: SerializationException) {
      throw CorruptionException("Stored value does not match ${serializer.descriptor.serialName}", e)
    }

  override suspend fun writeTo(
    t: T,
    sink: BufferedSink,
  ) {
    sink.writeUtf8(StoredJson.encodeToString(serializer, t))
  }
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DataStoreStoreFactory(
  private val storage: StoreStorage,
  private val scope: CoroutineScope,
) : StoreFactory {
  // DataStore allows one instance per file, so a name is only ever opened once.
  private val stores = mutableMapOf<String, Store<*>>()

  @Suppress("UNCHECKED_CAST")
  override fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Store<T> =
    stores.getOrPut(name) {
      val dataStore =
        DataStoreFactory.create(
          storage = storage.create(name, JsonOkioSerializer(serializer, default)),
          corruptionHandler = ReplaceFileCorruptionHandler { default },
          scope = scope,
        )
      DataStoreStore(dataStore, default)
    } as Store<T>
}
