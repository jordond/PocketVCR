package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.EntitlementId
import kotlin.time.Instant

/**
 * Each comes with the date the store reports for its first purchase, when the store reports one.
 */
internal data class Entitlements(
  val purchasedAt: Map<EntitlementId, Instant?> = emptyMap(),
) {
  operator fun contains(id: EntitlementId): Boolean = id in purchasedAt

  companion object {
    val None = Entitlements()
  }
}
