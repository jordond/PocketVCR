package com.pocketvcr.core.domain.config

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.store.offersBundle
import com.pocketvcr.core.domain.store.offersTheStore
import com.pocketvcr.core.domain.store.sellsAny
import com.pocketvcr.core.domain.store.sold
import kotlin.time.Instant

/**
 * What the device knows that a document cannot: a config can never make the app offer what it
 * cannot sell, nor what the store has no price for once it has answered.
 */
@Immutable
data class DisplayFacts(
  val storeOpen: Boolean,
  val standing: Standing,
  val stocked: Set<Pack>,
  val now: Instant,
  /** Promo ids that were put away or followed. */
  val dismissed: Set<PromoId>,
  /** The store's prices, null until it has answered once. */
  val prices: StorePrices? = null,
)

/** What a placement shows. */
@Immutable
sealed interface Shown {
  val target: StoreTarget

  /**
   * [promo] is its id. On [Placement.ShelfButton] the button still opens the store, and the
   * promo only puts its tag on it.
   */
  data class Promoted(
    val promo: PromoId,
    override val target: StoreTarget,
    val tag: PromoTag,
    val dismissible: Boolean,
    val keepAfterTap: Boolean = false,
  ) : Shown

  /** The placement's own content, with no promo. */
  data class BuiltIn(
    override val target: StoreTarget,
  ) : Shown
}

/**
 * What [placement] shows, or null when it shows nothing. Nothing where the store is closed
 * or the placement is switched off; else the first promo on it that this customer can be sold
 * now; else the placement's built-in content.
 */
fun StoreDisplay.shown(
  placement: Placement,
  facts: DisplayFacts,
): Shown? {
  if (!facts.storeOpen || !enabled(placement)) return null
  val promo =
    promos
      .asSequence()
      .filter { it.on(placement) && it.id !in facts.dismissed }
      .mapNotNull { it.read() }
      .firstOrNull { it.passes(facts) }
  if (promo != null) {
    return Shown.Promoted(promo.promo.id, promo.target, promo.tag, promo.promo.dismissible, promo.promo.keepAfterTap)
  }
  return builtIn(placement, facts.standing)?.takeIf { it.priced(facts) }?.let(Shown::BuiltIn)
}

/** The promo whose tag is on the shelf's store button, or null for none. */
fun StoreDisplay.onShelfButton(facts: DisplayFacts): PromoId? =
  (shown(Placement.ShelfButton, facts) as? Shown.Promoted)?.promo

private fun builtIn(
  placement: Placement,
  standing: Standing,
): StoreTarget? =
  when (placement) {
    Placement.ShelfButton -> StoreTarget.Store
    Placement.ShelfFlyer -> null
    Placement.CopyReady -> StoreTarget.Card.takeUnless { standing.isMember }
    Placement.StoreTop -> null
  }

private fun ReadPromo.passes(facts: DisplayFacts): Boolean =
  audience.includes(facts.standing) &&
    promo.inWindow(facts.now) &&
    target.item?.let { facts.standing.has(it) || it in facts.standing.holds } != true &&
    target.sold(facts.stocked, facts.standing) &&
    target.priced(facts)

private fun Audience.includes(standing: Standing): Boolean =
  when (this) {
    Audience.Anyone -> true
    Audience.Guest -> !standing.isMember
    Audience.Member -> standing.isMember
  }

private fun Promo.inWindow(now: Instant): Boolean = (from == null || now >= from) && (to == null || now < to)

/**
 * Whether the store offers the target, which is how the store's own screens decide it. A kind's
 * page is only worth opening while it has a pack on sale that the customer lacks.
 */
private fun StoreTarget.sold(
  stocked: Set<Pack>,
  standing: Standing,
): Boolean =
  when (this) {
    StoreTarget.Store, StoreTarget.Card -> true
    is StoreTarget.Category -> stocked.sellsAny(kind, standing)
    is StoreTarget.OfPack -> pack in stocked
    is StoreTarget.Bundle -> stocked.offersBundle(kind, standing)
    StoreTarget.OwnTheStore -> stocked.offersTheStore()
  }

/**
 * Whether the store has a price for what the target sells, so that nothing is promoted that would
 * open on "Not sold here". Until the store has answered once, every target is taken to have one.
 * A kind's page needs a pack it prices that the customer lacks.
 */
private fun StoreTarget.priced(facts: DisplayFacts): Boolean {
  val prices = facts.prices ?: return true
  return when (this) {
    StoreTarget.Store -> {
      true
    }
    is StoreTarget.Category -> {
      facts.stocked.sold(kind).any { !facts.standing.owns(it) && prices[StoreItem.OfPack(it)] != null }
    }
    StoreTarget.Card, StoreTarget.OwnTheStore, is StoreTarget.Bundle, is StoreTarget.OfPack -> {
      item?.let { prices[it] } != null
    }
  }
}
