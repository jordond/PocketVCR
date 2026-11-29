package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.config.DisplayFacts
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.PlacementShown
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.StoreDisplay
import com.pocketvcr.core.model.config.item
import com.pocketvcr.core.model.config.onShelfButton
import com.pocketvcr.core.model.config.shown

@Immutable
internal data class ShelfStore(
  val button: StoreButton?,
  val flyer: PromoFlyer?,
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
    (shown(Placement.ShelfFlyer, facts) as? PlacementShown.Promoted)?.let {
      PromoFlyer(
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
