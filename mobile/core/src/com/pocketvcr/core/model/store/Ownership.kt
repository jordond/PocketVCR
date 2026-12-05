package com.pocketvcr.core.model.store

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
internal data class Ownership(
  val packs: Set<Pack> = emptySet(),
  val ownsTheStore: Boolean = false,
  val bundles: Set<PackKind> = emptySet(),
) {
  /**
   * Lists what was bought, item by item. Own the Store is one item, not the packs it stands for, and a pack
   * that is not sold is no item at all.
   */
  val items: Set<StoreItem>
    get() =
      buildSet {
        if (ownsTheStore) add(StoreItem.OwnTheStore)
        bundles.forEach { add(StoreItem.Bundle(it)) }
        packs.filter { it.sold }.forEach { add(StoreItem.OfPack(it)) }
      }

  companion object {
    /**
     * Leaves the card out: it is not a pack, and the standing holds it.
     */
    fun of(items: Set<StoreItem>): Ownership =
      Ownership(
        packs = items.filterIsInstance<StoreItem.OfPack>().mapTo(mutableSetOf()) { it.pack },
        ownsTheStore = StoreItem.OwnTheStore in items,
        bundles = items.filterIsInstance<StoreItem.Bundle>().mapTo(mutableSetOf()) { it.kind },
      )
  }
}

/**
 * Owns a sound pack with its deck as well. Never owns a members' pack, which comes with the card alone: ask
 * [com.pocketvcr.core.model.membership.Standing.owns] for one.
 */
internal fun Ownership.owns(pack: Pack): Boolean =
  !pack.members &&
    (pack.included || ownsTheStore || pack in packs || pack.kind in bundles || pack.deck?.let(::owns) == true)
