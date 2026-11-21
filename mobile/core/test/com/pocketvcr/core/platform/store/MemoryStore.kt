package com.pocketvcr.core.platform.store

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.serialization.KSerializer

/** A store that forgets when the test ends. */
internal class MemoryStore<T>(
  default: T,
) : Store<T> {
  private val value = MutableStateFlow(default)

  override val data: Flow<T> = value

  override suspend fun update(block: (T) -> T): T = value.updateAndGet(block)
}

internal class MemoryStoreFactory : StoreFactory {
  private val stores = mutableMapOf<String, Store<*>>()

  @Suppress("UNCHECKED_CAST")
  override fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Store<T> = stores.getOrPut(name) { MemoryStore(default) } as Store<T>
}
