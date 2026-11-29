package com.pocketvcr.core.domain.config

import com.pocketvcr.core.model.config.DisplayReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

internal interface ReadDisplay {
  /**
   * Null until the document, what the device kept and the stored standing have all been read, so nothing is drawn at
   * launch that then moves what is under it. The clock is read again on every value of [again], so a promo whose window
   * has opened or closed since is followed.
   */
  operator fun invoke(again: Flow<Unit> = flowOf(Unit)): Flow<DisplayReading?>
}
