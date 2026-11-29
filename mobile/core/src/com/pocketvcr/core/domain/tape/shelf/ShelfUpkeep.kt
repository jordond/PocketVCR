package com.pocketvcr.core.domain.tape.shelf

internal interface ShelfUpkeep {
  /**
   * Only the first call in a run of the app has an effect.
   */
  fun start()
}
