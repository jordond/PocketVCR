package com.pocketvcr.core.model.store

import androidx.compose.runtime.Immutable

/**
 * Gives no price for an item the store does not offer.
 */
@Immutable
internal data class StorePrices(
  private val byItem: Map<StoreItem, DisplayPrice> = emptyMap(),
) {
  operator fun get(item: StoreItem): DisplayPrice? = byItem[item]
}
