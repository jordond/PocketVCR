package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.offersBundle
import com.pocketvcr.core.model.store.offersTheStore
import com.pocketvcr.core.model.store.sellsAny
import com.pocketvcr.core.model.store.sold
import kotlin.time.Instant

@Immutable
internal sealed interface PlacementShown {
  val target: StoreTarget

  /**
   * On [Placement.ShelfButton] the button still opens the store, and the promo only puts its tag on it.
   */
  data class Promoted(
    val promo: PromoId,
    override val target: StoreTarget,
    val tag: PromoTag,
    val dismissible: Boolean,
    val keepAfterTap: Boolean = false,
  ) : PlacementShown

  data class BuiltIn(
    override val target: StoreTarget,
  ) : PlacementShown
}

/**
 * Gives null where the store is closed or [placement] is switched off. Otherwise gives the first promo on
 * it that this customer can be sold now, or else the placement's built-in content.
 */
internal fun StoreDisplay.shown(
  placement: Placement,
  facts: DisplayFacts,
): PlacementShown? {
  if (!facts.storeOpen || !enabled(placement)) return null
  val promo =
    promos
      .asSequence()
      .filter { it.on(placement) && it.id !in facts.dismissed }
      .mapNotNull { it.read() }
      .firstOrNull { it.passes(facts) }
  if (promo != null) {
    return PlacementShown.Promoted(
      promo.promo.id,
      promo.target,
      promo.tag,
      promo.promo.dismissible,
      promo.promo.keepAfterTap,
    )
  }
  return builtIn(placement, facts.standing)?.takeIf { it.priced(facts) }?.let(PlacementShown::BuiltIn)
}

internal fun StoreDisplay.onShelfButton(facts: DisplayFacts): PromoId? =
  (shown(Placement.ShelfButton, facts) as? PlacementShown.Promoted)?.promo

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
 * Decides as the store's own screens do. A kind's page is worth opening only while it has a pack on sale
 * that the customer lacks.
 */
private fun StoreTarget.sold(
  stocked: Set<Pack>,
  standing: Standing,
): Boolean =
  when (this) {
    StoreTarget.Store, StoreTarget.Card -> true
    is StoreTarget.Category -> stocked.sellsAny(kind, standing.ownership)
    is StoreTarget.OfPack -> pack in stocked
    is StoreTarget.Bundle -> stocked.offersBundle(kind, standing.ownership)
    StoreTarget.OwnTheStore -> stocked.offersTheStore()
  }

/**
 * Keeps a promo from opening on "Not sold here". Until the store has answered once, every target counts as
 * priced. A kind's page needs a pack it prices that the customer lacks.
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
