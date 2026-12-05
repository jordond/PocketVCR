package com.pocketvcr.core.model.store

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.membership.Standing

@Immutable
internal data class PackChoice<T>(
  val value: T,
  // False for one that is sold and not owned, which carries its `price` and opens its pack's page, and for a
  // members' one a guest lacks, which opens the members' gate.
  val usable: Boolean,
  val price: DisplayPrice? = null,
  val membersOnly: Boolean = false,
) {
  init {
    require(!(usable && membersOnly)) { "$value is usable and members only" }
  }
}

/**
 * Lists what is owned of [values], what is [inUse] though no longer owned, what is in [selling], and the
 * members' ones while [storeOpen]. Only the owned and the one in use are usable.
 */
internal fun <T> packChoices(
  values: List<T>,
  packOf: (T) -> Pack,
  inUse: T?,
  standing: Standing,
  storeOpen: Boolean,
  selling: Set<Pack>,
  prices: StorePrices?,
): List<PackChoice<T>> =
  values.mapNotNull { value ->
    val pack = packOf(value)
    when {
      standing.owns(pack) || value == inUse -> PackChoice(value, usable = true)
      pack.members && storeOpen -> PackChoice(value, usable = false, membersOnly = true)
      pack in selling -> PackChoice(value, usable = false, price = pack.item?.let { prices?.get(it) })
      else -> null
    }
  }
