package com.pocketvcr.core.domain.config

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** What the device remembers of the promos it showed. Ids only, so a promo run again under a new id shows again. */
@Immutable
@Serializable
data class StoreDisplayState(
  /** Promos put away, or followed when they do not [Promo.keepAfterTap]. */
  val dismissed: Set<PromoId> = emptySet(),
  /** Promos whose "New" tag on the shelf button was cleared by opening the store. */
  val seen: Set<PromoId> = emptySet(),
)

interface StoreDisplayRepository {
  /** Null until the stored state has been read, so a promo put away is not drawn for a frame at launch. */
  val state: StateFlow<StoreDisplayState?>

  /** [promo] was put away, or followed, and does not show again. */
  suspend fun dismiss(promo: PromoId)

  /** The store was opened while [promos] were on the shelf button, so their tag goes. */
  suspend fun see(promos: Collection<PromoId>)

  /** Forgets every promo put away and seen, so they all show again. */
  suspend fun forget()
}
