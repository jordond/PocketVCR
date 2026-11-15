package com.pocketvcr.feature.membership.ui

import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_buy
import com.pocketvcr.resources.card_buy_loading
import com.pocketvcr.resources.card_buying
import com.pocketvcr.resources.card_caption_buying
import com.pocketvcr.resources.card_caption_loading
import com.pocketvcr.resources.card_caption_not_on_sale
import com.pocketvcr.resources.card_caption_offline
import com.pocketvcr.resources.card_caption_pending
import com.pocketvcr.resources.own_buy
import com.pocketvcr.resources.own_buy_loading
import com.pocketvcr.resources.own_buying
import com.pocketvcr.resources.pack_buy
import com.pocketvcr.resources.pack_buy_loading
import com.pocketvcr.resources.pack_buying
import com.pocketvcr.resources.sale_caption_not_on_sale
import com.pocketvcr.resources.sale_caption_pending
import org.jetbrains.compose.resources.StringResource

/** The words of a buy button and of the line under it that are about the thing being sold. */
internal enum class SaleCopy(
  /** Takes the price. */
  val buy: StringResource,
  val loading: StringResource,
  val buying: StringResource,
  val notOnSale: StringResource,
  val onHold: StringResource,
) {
  Card(
    buy = Res.string.card_buy,
    loading = Res.string.card_buy_loading,
    buying = Res.string.card_buying,
    notOnSale = Res.string.card_caption_not_on_sale,
    onHold = Res.string.card_caption_pending,
  ),
  Pack(
    buy = Res.string.pack_buy,
    loading = Res.string.pack_buy_loading,
    buying = Res.string.pack_buying,
    notOnSale = Res.string.sale_caption_not_on_sale,
    onHold = Res.string.sale_caption_pending,
  ),
  OwnTheStore(
    buy = Res.string.own_buy,
    loading = Res.string.own_buy_loading,
    buying = Res.string.own_buying,
    notOnSale = Res.string.sale_caption_not_on_sale,
    onHold = Res.string.sale_caption_pending,
  ),
}

/** The line under the buy button, or null once the thing is owned, when there is no button. [buy] is the line of an offer. */
internal fun Offer.caption(
  copy: SaleCopy,
  buy: StringResource,
): StringResource? =
  when (this) {
    Offer.Owned -> null
    is Offer.Buy -> buy
    Offer.Loading -> Res.string.card_caption_loading
    Offer.Offline -> Res.string.card_caption_offline
    Offer.NotOnSale -> copy.notOnSale
    Offer.Buying -> Res.string.card_caption_buying
    Offer.OnHold -> copy.onHold
  }
