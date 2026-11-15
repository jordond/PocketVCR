package com.pocketvcr.core.domain.store

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.platform.billing.DisplayPrice

/** Something from a pack as a chooser lists it: a sleeve style, a format, a deck, a set of sounds. */
@Immutable
data class PackChoice<T>(
  val value: T,
  /** False for one that is sold and not owned, which carries its [price] and opens its pack's page. */
  val usable: Boolean,
  val price: DisplayPrice? = null,
)

/** The packs on sale here: none where nothing is sold, so a chooser lists only what is owned. */
val MembershipRepository.selling: Set<Pack>
  get() = if (storeOpen) stocked.filterNotTo(mutableSetOf()) { it.included } else emptySet()

/**
 * What a chooser lists of [values]: what is owned, what is [inUse] though no longer owned,
 * and what is in [selling], which is not usable.
 */
fun <T> packChoices(
  values: List<T>,
  packOf: (T) -> Pack,
  inUse: T?,
  standing: Standing,
  selling: Set<Pack>,
  prices: StorePrices?,
): List<PackChoice<T>> =
  values.mapNotNull { value ->
    val pack = packOf(value)
    when {
      standing.owns(pack) || value == inUse -> PackChoice(value, usable = true)
      pack in selling -> PackChoice(value, usable = false, price = pack.item?.let { prices?.get(it) })
      else -> null
    }
  }
