package com.pocketvcr.core.domain.store

import com.pocketvcr.core.domain.membership.Standing

/*
 * The store's offer rules, in one place for its own screens and for what the display config may
 * promote: a config can never make the app offer what the store would not.
 */

/** The packs of [kinds] that are sold and listed, in the order the catalog has them. */
fun Set<Pack>.sold(vararg kinds: PackKind): List<Pack> =
  Pack.entries.filter {
    it in this && !it.included &&
      it.kind in kinds
  }

/** Own the Store is offered once enough packs are listed for it to be a deal. */
fun Set<Pack>.offersTheStore(): Boolean = count { !it.included } >= Pack.FewestForOwnTheStore

/** A kind's bundle is offered while there is more than one pack of it to have and the customer lacks one of them. */
fun Set<Pack>.offersBundle(
  kind: PackKind,
  standing: Standing,
): Boolean = sold(kind).let { it.size >= Pack.FewestForBundle && !it.all(standing::owns) }

/** Whether a pack of [kind] is on sale that the customer lacks. */
fun Set<Pack>.sellsAny(
  kind: PackKind,
  standing: Standing,
): Boolean = sold(kind).any { !standing.owns(it) }
