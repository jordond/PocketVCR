package com.pocketvcr.core.platform.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.KSerializer

/**
 * Every write fails, as on a full disk.
 */
internal class UnwritablePersistedFactory(
  private val persisted: PersistedFactory,
) : PersistedFactory {
  override fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Persisted<T> {
    val read = persisted.create(name, serializer, default)
    return object : Persisted<T> {
      override val data: Flow<T> = read.data

      override suspend fun update(block: (T) -> T): T = throw IllegalStateException("disk full")
    }
  }
}
