package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.EntitlementId
import kotlin.time.Instant

/**
 * Each with when the store says it was first bought, where it says.
 */
internal data class Entitlements(
  val purchasedAt: Map<EntitlementId, Instant?> = emptyMap(),
) {
  operator fun contains(id: EntitlementId): Boolean = id in purchasedAt

  companion object {
    val None = Entitlements()
  }
}
