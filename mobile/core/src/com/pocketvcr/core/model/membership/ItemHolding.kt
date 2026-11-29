package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.store.StoreItem
import kotlinx.datetime.LocalDate

internal enum class ItemHolding {
  NotOwned,
  OnHold,
  Owned,
}

internal fun Standing.holdingOf(item: StoreItem): ItemHolding =
  when (item) {
    in items -> ItemHolding.Owned
    in holds -> ItemHolding.OnHold
    else -> ItemHolding.NotOwned
  }

/**
 * Dates a membership that begins here [today].
 */
internal fun Standing.with(
  item: StoreItem,
  holding: ItemHolding,
  today: LocalDate,
): Standing {
  val owned = holding == ItemHolding.Owned
  val held = copy(holds = if (holding == ItemHolding.OnHold) holds + item else holds - item)
  val next =
    when (item) {
      StoreItem.Card -> {
        held.copy(hasCard = owned)
      }
      StoreItem.OwnTheStore -> {
        held.copy(ownership = ownership.copy(ownsTheStore = owned))
      }
      is StoreItem.Bundle -> {
        val bundles = if (owned) ownership.bundles + item.kind else ownership.bundles - item.kind
        held.copy(ownership = ownership.copy(bundles = bundles))
      }
      is StoreItem.OfPack -> {
        val packs = if (owned) ownership.packs + item.pack else ownership.packs - item.pack
        held.copy(ownership = ownership.copy(packs = packs))
      }
    }
  return if (next.isMember) next.copy(memberSince = next.memberSince ?: today) else next
}
