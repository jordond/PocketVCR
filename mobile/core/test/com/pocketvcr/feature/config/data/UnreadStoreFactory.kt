package com.pocketvcr.feature.config.data

import com.pocketvcr.core.platform.store.Store
import com.pocketvcr.core.platform.store.StoreFactory
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer

/** Stores whose value is never read, as at launch before the disk has answered. */
internal object UnreadStoreFactory : StoreFactory {
  override fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Store<T> =
    object : Store<T> {
      override val data: Flow<T> = flow { awaitCancellation() }

      override suspend fun update(block: (T) -> T): T = block(default)
    }
}

/** Stores read from [stores] whose every write fails, as on a full disk. */
internal class UnwritableStoreFactory(
  private val stores: StoreFactory,
) : StoreFactory {
  override fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Store<T> {
    val read = stores.create(name, serializer, default)
    return object : Store<T> {
      override val data: Flow<T> = read.data

      override suspend fun update(block: (T) -> T): T = throw IllegalStateException("disk full")
    }
  }
}
