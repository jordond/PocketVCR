package com.pocketvcr.core.platform.store

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.KSerializer

/**
 * One value that outlives the app, read and written whole. What holds it is chosen by the
 * [StoreFactory] that is bound, and nothing above this package knows which.
 */
interface Store<T> {
  /** The stored value, or the default while nothing has been stored, and every change to it. */
  val data: Flow<T>

  /** Replaces the value with what [block] makes of it, and gives it. Changes are applied one at a time. */
  suspend fun update(block: (T) -> T): T
}

interface StoreFactory {
  /**
   * The store called [name]. A value that cannot be read back, because it was written by a
   * version whose shape has since changed, reads as [default].
   */
  fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Store<T>
}
