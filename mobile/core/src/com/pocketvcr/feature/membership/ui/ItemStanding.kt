package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.item
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.store_count_all
import com.pocketvcr.resources.store_count_none
import com.pocketvcr.resources.store_count_packs
import com.pocketvcr.resources.store_count_some
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal sealed interface ItemStanding {
  data object Included : ItemStanding

  data object Yours : ItemStanding

  data object InUse : ItemStanding

  data object OnHold : ItemStanding

  data object Loading : ItemStanding

  data object NotSold : ItemStanding

  data class Price(
    val price: DisplayPrice,
  ) : ItemStanding
}

/**
 * Null while the store has not answered, when there is nothing to say.
 */
internal fun itemStanding(
  item: StoreItem,
  standing: Standing,
  prices: PricesState,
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
        PricesState.Loading -> ItemStanding.Loading
        PricesState.Unavailable -> null
        is PricesState.Loaded -> prices.prices[item]?.let(ItemStanding::Price) ?: ItemStanding.NotSold
      }
    }
  }

/**
 * [inUse] holds the packs chosen now: the deck and the sounds, which are app-wide.
 */
internal fun packStanding(
  pack: Pack,
  standing: Standing,
  prices: PricesState,
  inUse: Set<Pack> = emptySet(),
): ItemStanding? {
  if (pack in inUse) return ItemStanding.InUse
  val item = pack.item ?: return ItemStanding.Included
  return itemStanding(item, standing, prices)
}

@Immutable
internal sealed interface PackCount {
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
