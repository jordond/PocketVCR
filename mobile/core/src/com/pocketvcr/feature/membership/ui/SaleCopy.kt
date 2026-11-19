package com.pocketvcr.feature.membership.ui

import com.pocketvcr.resources.Res
import com.pocketvcr.resources.bundle_buy_decks
import com.pocketvcr.resources.bundle_buy_formats
import com.pocketvcr.resources.bundle_buy_sleeves
import com.pocketvcr.resources.bundle_buy_sounds
import com.pocketvcr.resources.bundle_buying_decks
import com.pocketvcr.resources.bundle_buying_formats
import com.pocketvcr.resources.bundle_buying_sleeves
import com.pocketvcr.resources.bundle_buying_sounds
import com.pocketvcr.resources.bundle_loading_decks
import com.pocketvcr.resources.bundle_loading_formats
import com.pocketvcr.resources.bundle_loading_sleeves
import com.pocketvcr.resources.bundle_loading_sounds
import com.pocketvcr.resources.card_buy
import com.pocketvcr.resources.card_buy_loading
import com.pocketvcr.resources.card_buying
import com.pocketvcr.resources.own_buy
import com.pocketvcr.resources.own_buy_loading
import com.pocketvcr.resources.own_buying
import com.pocketvcr.resources.pack_buy
import com.pocketvcr.resources.pack_buy_loading
import com.pocketvcr.resources.pack_buying
import org.jetbrains.compose.resources.StringResource

/** The words of a buy button that name the thing being sold. */
internal enum class SaleCopy(
  /** Takes the price. */
  val buy: StringResource,
  val loading: StringResource,
  val buying: StringResource,
) {
  Card(
    buy = Res.string.card_buy,
    loading = Res.string.card_buy_loading,
    buying = Res.string.card_buying,
  ),
  Pack(
    buy = Res.string.pack_buy,
    loading = Res.string.pack_buy_loading,
    buying = Res.string.pack_buying,
  ),
  OwnTheStore(
    buy = Res.string.own_buy,
    loading = Res.string.own_buy_loading,
    buying = Res.string.own_buying,
  ),
  DecksBundle(
    buy = Res.string.bundle_buy_decks,
    loading = Res.string.bundle_loading_decks,
    buying = Res.string.bundle_buying_decks,
  ),
  FormatsBundle(
    buy = Res.string.bundle_buy_formats,
    loading = Res.string.bundle_loading_formats,
    buying = Res.string.bundle_buying_formats,
  ),
  SleevesBundle(
    buy = Res.string.bundle_buy_sleeves,
    loading = Res.string.bundle_loading_sleeves,
    buying = Res.string.bundle_buying_sleeves,
  ),
  SoundsBundle(
    buy = Res.string.bundle_buy_sounds,
    loading = Res.string.bundle_loading_sounds,
    buying = Res.string.bundle_buying_sounds,
  ),
}
