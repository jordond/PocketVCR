package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StorePrices
import kotlin.time.Instant

/**
 * Holds what the device knows that a document cannot, so a config can never make the app offer what it cannot
 * sell, nor what the store has no price for once it has answered.
 */
@Immutable
internal data class DisplayFacts(
  val storeOpen: Boolean,
  val standing: Standing,
  val stocked: Set<Pack>,
  val now: Instant,
  val dismissed: Set<PromoId>,
  // Null until the store has answered once.
  val prices: StorePrices? = null,
)
