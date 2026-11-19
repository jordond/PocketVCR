package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.StoreItem
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate

/**
 * A development build's switch for what is owned without a store, which is also how desktop is
 * used past the gates. It does nothing in a release build.
 */
interface StandingOverride {
  val available: Boolean

  /** The standing to use in place of the stored one, or null to use the stored one. */
  val standing: StateFlow<Standing?>

  fun set(standing: Standing?)
}

/** A whole standing to start an override from. */
enum class StandingPreset {
  Guest,
  Member,
  Owner,
  ;

  fun standing(today: LocalDate): Standing =
    when (this) {
      Guest -> Standing()
      Member -> Standing(hasCard = true, memberSince = today)
      Owner -> Standing(memberSince = today, ownership = Ownership(ownsTheStore = true))
    }
}

/** How the customer stands with one item of the store. */
enum class ItemHolding {
  NotOwned,
  OnHold,
  Owned,
}

fun Standing.holdingOf(item: StoreItem): ItemHolding =
  when (item) {
    in items -> ItemHolding.Owned
    in holds -> ItemHolding.OnHold
    else -> ItemHolding.NotOwned
  }

/** This standing with [item] held as [holding]. A membership that begins here is dated [today]. */
fun Standing.with(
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
