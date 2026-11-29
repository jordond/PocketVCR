package com.pocketvcr.core.platform.storage

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer

/**
 * The value is never read, as at launch before the disk has answered.
 */
internal object UnreadablePersistedFactory : PersistedFactory {
  override fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Persisted<T> =
    object : Persisted<T> {
      override val data: Flow<T> = flow { awaitCancellation() }

      override suspend fun update(block: (T) -> T): T = block(default)
    }
}
