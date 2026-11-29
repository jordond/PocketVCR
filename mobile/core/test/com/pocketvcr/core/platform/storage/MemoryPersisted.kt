package com.pocketvcr.core.platform.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.serialization.KSerializer

internal class MemoryPersisted<T>(
  default: T,
) : Persisted<T> {
  private val value = MutableStateFlow(default)

  override val data: Flow<T> = value

  override suspend fun update(block: (T) -> T): T = value.updateAndGet(block)
}

internal class MemoryPersistedFactory : PersistedFactory {
  private val persisted = mutableMapOf<String, Persisted<*>>()

  @Suppress("UNCHECKED_CAST")
  override fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Persisted<T> = persisted.getOrPut(name) { MemoryPersisted(default) } as Persisted<T>
}
