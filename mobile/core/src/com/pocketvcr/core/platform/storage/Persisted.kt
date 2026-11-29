package com.pocketvcr.core.platform.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.KSerializer

/**
 * The bound [PersistedFactory] picks what holds the value, and nothing above this package knows which.
 */
internal interface Persisted<T> {
  /**
   * The default while nothing has been stored.
   */
  val data: Flow<T>

  /**
   * Applies changes one at a time and gives the new value.
   */
  suspend fun update(block: (T) -> T): T
}

internal interface PersistedFactory {
  /**
   * A value written in a shape that has since changed reads as [default].
   */
  fun <T> create(
    name: String,
    serializer: KSerializer<T>,
    default: T,
  ): Persisted<T>
}
