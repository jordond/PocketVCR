package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Keeps ids only, so a promo run again under a new id shows again.
 */
@Immutable
@Serializable
internal data class StoreDisplayState(
  // Put away, or followed when they do not `keepAfterTap`.
  val dismissed: Set<PromoId> = emptySet(),
  // Their "New" tag on the shelf button was cleared by opening the store.
  val seen: Set<PromoId> = emptySet(),
)
