package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.StoreDisplayState
import kotlinx.coroutines.flow.StateFlow

internal interface StoreDisplayRepository {
  /**
   * Gives null until the stored state has been read, so a promo put away is not drawn for a frame at
   * launch.
   */
  val state: StateFlow<StoreDisplayState?>

  /**
   * Call it when [promo] was put away or followed: it does not show again.
   */
  suspend fun dismiss(promo: PromoId)

  /**
   * Call it when the store was opened while [promos] were on the shelf button: their tag goes.
   */
  suspend fun see(promos: Collection<PromoId>)

  suspend fun forget()
}
