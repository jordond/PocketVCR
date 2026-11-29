package com.pocketvcr.core.model.store

import androidx.compose.runtime.Immutable

@Immutable
internal data class PackChoice<T>(
  val value: T,
  // False for one that is sold and not owned, which carries its `price` and opens its pack's page.
  val usable: Boolean,
  val price: DisplayPrice? = null,
)

/**
 * Lists what is owned of [values], what is [inUse] though no longer owned, and what is in [selling], which is
 * not usable.
 */
internal fun <T> packChoices(
  values: List<T>,
  packOf: (T) -> Pack,
  inUse: T?,
  ownership: Ownership,
  selling: Set<Pack>,
  prices: StorePrices?,
): List<PackChoice<T>> =
  values.mapNotNull { value ->
    val pack = packOf(value)
    when {
      ownership.owns(pack) || value == inUse -> PackChoice(value, usable = true)
      pack in selling -> PackChoice(value, usable = false, price = pack.item?.let { prices?.get(it) })
      else -> null
    }
  }
