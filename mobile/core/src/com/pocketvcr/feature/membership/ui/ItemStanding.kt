package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.store.item
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.store_count_all
import com.pocketvcr.resources.store_count_none
import com.pocketvcr.resources.store_count_packs
import com.pocketvcr.resources.store_count_some
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the tag at the end of an item's row says. */
@Immutable
internal sealed interface ItemStanding {
  /** A pack that comes with the app. */
  data object Included : ItemStanding

  data object Yours : ItemStanding

  /** A pack the customer has, which is the one chosen now. */
  data object InUse : ItemStanding

  data object OnHold : ItemStanding

  data object Loading : ItemStanding

  data object NotSold : ItemStanding

  data class Price(
    val price: DisplayPrice,
  ) : ItemStanding
}

/** Null while the store has not answered, when there is nothing to say. */
internal fun itemStanding(
  item: StoreItem,
  standing: Standing,
  prices: Prices,
): ItemStanding? =
  when {
    standing.has(item) -> {
      ItemStanding.Yours
    }
    item in standing.holds -> {
      ItemStanding.OnHold
    }
    else -> {
      when (prices) {
        Prices.Loading -> ItemStanding.Loading
        Prices.Unavailable -> null
        is Prices.Loaded -> prices.prices[item]?.let(ItemStanding::Price) ?: ItemStanding.NotSold
      }
    }
  }

/** [inUse] is the packs chosen now: the deck and the sounds, which are app-wide. */
internal fun packStanding(
  pack: Pack,
  standing: Standing,
  prices: Prices,
  inUse: Set<Pack> = emptySet(),
): ItemStanding? {
  if (pack in inUse) return ItemStanding.InUse
  val item = pack.item ?: return ItemStanding.Included
  return itemStanding(item, standing, prices)
}

/** How many of a kind's packs are sold and how many of them the customer has. */
@Immutable
internal sealed interface PackCount {
  /** Nothing of the kind is sold yet. */
  data object ComingSoon : PackCount

  data class Packs(
    val count: Int,
  ) : PackCount

  data class Some(
    val owned: Int,
    val of: Int,
  ) : PackCount

  data object AllYours : PackCount
}

/** The packs of [kinds] that are sold and listed, in the order the catalog has them. */
internal fun Set<Pack>.sold(vararg kinds: PackKind): List<Pack> =
  Pack.entries.filter { it in this && !it.included && it.kind in kinds }

internal fun packCount(
  sold: List<Pack>,
  standing: Standing,
): PackCount {
  val owned = sold.count(standing::owns)
  return when {
    sold.isEmpty() -> PackCount.ComingSoon
    owned == sold.size -> PackCount.AllYours
    owned == 0 -> PackCount.Packs(sold.size)
    else -> PackCount.Some(owned, sold.size)
  }
}

@Composable
internal fun PackCount.text(): String =
  when (this) {
    PackCount.ComingSoon -> stringResource(Res.string.store_count_none)
    is PackCount.Packs -> pluralStringResource(Res.plurals.store_count_packs, count, count)
    is PackCount.Some -> stringResource(Res.string.store_count_some, owned, of)
    PackCount.AllYours -> stringResource(Res.string.store_count_all)
  }

/** Own the Store is offered once enough packs are listed for it to be a deal. */
internal fun Set<Pack>.offersTheStore(): Boolean = count { !it.included } >= Pack.FewestForOwnTheStore
