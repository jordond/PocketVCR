package com.pocketvcr.core.domain.library

import kotlinx.coroutines.flow.Flow

/** How far the device's videos can be listed, and word when they change. */
interface LibraryWatch {
  fun access(): LibraryAccess

  /**
   * A change to the library, once it has settled. A library that has not been asked about reports
   * none, so this is collected again once access is answered.
   */
  fun changes(): Flow<Unit>
}
