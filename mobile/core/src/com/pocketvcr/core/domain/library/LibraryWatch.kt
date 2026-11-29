package com.pocketvcr.core.domain.library

import kotlinx.coroutines.flow.Flow

internal interface LibraryWatch : LibraryGrant {
  /**
   * Emits a change to the library once it has settled. A library that has not been asked about reports none, so this
   * is collected again once access is answered.
   */
  fun changes(): Flow<Unit>
}
