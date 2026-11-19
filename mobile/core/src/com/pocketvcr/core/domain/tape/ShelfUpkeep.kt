package com.pocketvcr.core.domain.tape

/** The care the stored shelf gets once each time the app starts. */
interface ShelfUpkeep {
  /** Starts it. Only the first call in a run of the app has an effect. */
  fun start()
}
