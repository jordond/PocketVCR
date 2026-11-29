package com.pocketvcr.core.model.store

/*
 * Keeps the offer rules in one place for the store's own screens and for what the display config may
 * promote, so a config can never make the app offer what the store would not.
 */

/**
 * Keeps the order the catalog has them in.
 */
internal fun Set<Pack>.sold(vararg kinds: PackKind): List<Pack> =
  Pack.entries.filter {
    it in this && !it.included &&
      it.kind in kinds
  }

/**
 * Offers Own the Store once enough packs are listed for it to be a deal.
 */
internal fun Set<Pack>.offersTheStore(): Boolean = count { !it.included } >= Pack.FewestForOwnTheStore

/**
 * Offers a kind's bundle while more than one pack of the kind is sold and the customer lacks one of them.
 */
internal fun Set<Pack>.offersBundle(
  kind: PackKind,
  ownership: Ownership,
): Boolean = sold(kind).let { it.size >= Pack.FewestForBundle && !it.all(ownership::owns) }

internal fun Set<Pack>.sellsAny(
  kind: PackKind,
  ownership: Ownership,
): Boolean = sold(kind).any { !ownership.owns(it) }
