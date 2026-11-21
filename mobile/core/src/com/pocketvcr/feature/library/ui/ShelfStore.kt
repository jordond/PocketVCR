package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.config.DisplayFacts
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.PromoTag
import com.pocketvcr.core.domain.config.Shown
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.config.item
import com.pocketvcr.core.domain.config.onShelfButton
import com.pocketvcr.core.domain.config.shown
import com.pocketvcr.core.domain.store.DisplayPrice

/**
 * The round store button at the end of the shelf's foot. It always opens the store; a [promo] on
 * it puts "New" on it, which is [fresh] until the store has been opened.
 */
@Immutable
internal data class StoreButton(
  val promo: PromoId? = null,
  val fresh: Boolean = false,
)

/** The flyer over the shelf's tapes, for one [promo]. [price] is absent until the store has given one. */
@Immutable
internal data class Flyer(
  val promo: PromoId,
  val target: StoreTarget,
  val tag: PromoTag,
  val price: DisplayPrice?,
  val dismissible: Boolean,
  val keepAfterTap: Boolean,
)

/** What the store puts on the shelf: its button and its flyer, each absent where the config shows nothing. */
@Immutable
internal data class ShelfStore(
  val button: StoreButton?,
  val flyer: Flyer?,
)

internal fun StoreDisplay.onShelf(
  facts: DisplayFacts,
  seen: Set<PromoId>,
): ShelfStore {
  val button =
    shown(Placement.ShelfButton, facts)?.let {
      val promo = onShelfButton(facts)
      StoreButton(promo, fresh = promo != null && promo !in seen)
    }
  // Only a promo makes a flyer: the placement has no content of its own.
  val flyer =
    (shown(Placement.ShelfFlyer, facts) as? Shown.Promoted)?.let {
      Flyer(
        promo = it.promo,
        target = it.target,
        tag = it.tag,
        price = it.target.item?.let { item -> facts.prices?.get(item) },
        dismissible = it.dismissible,
        keepAfterTap = it.keepAfterTap,
      )
    }
  return ShelfStore(button, flyer)
}
