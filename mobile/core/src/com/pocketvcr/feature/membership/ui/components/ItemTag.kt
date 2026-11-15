package com.pocketvcr.feature.membership.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pocketvcr.feature.membership.ui.ItemStanding
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_in_use
import com.pocketvcr.resources.pack_included
import com.pocketvcr.resources.store_card_loading
import com.pocketvcr.resources.store_card_not_sold
import com.pocketvcr.resources.store_card_on_hold
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.StandingTag
import org.jetbrains.compose.resources.stringResource

/** The tag at the end of an item's row: its price, or how it stands for this customer. */
@Composable
internal fun ItemTag(
  standing: ItemStanding?,
  modifier: Modifier = Modifier,
) {
  when (standing) {
    null -> Unit
    ItemStanding.Included -> StandingTag(stringResource(Res.string.pack_included), modifier)
    ItemStanding.Yours -> StandingTag(stringResource(Res.string.store_card_yours), modifier)
    ItemStanding.InUse -> StandingTag(stringResource(Res.string.pack_in_use), modifier)
    ItemStanding.OnHold -> StandingTag(stringResource(Res.string.store_card_on_hold), modifier)
    ItemStanding.NotSold -> StandingTag(stringResource(Res.string.store_card_not_sold), modifier)
    ItemStanding.Loading -> PriceTag(stringResource(Res.string.store_card_loading), modifier)
    is ItemStanding.Price -> PriceTag(standing.price.formatted, modifier)
  }
}
