package com.pocketvcr.feature.membership.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.feature.membership.ui.ItemStanding
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_in_use
import com.pocketvcr.resources.pack_included
import com.pocketvcr.resources.store_card_loading
import com.pocketvcr.resources.store_card_not_sold
import com.pocketvcr.resources.store_card_on_hold
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.ui.store.PriceTag
import com.pocketvcr.ui.store.StandingTag
import org.jetbrains.compose.resources.stringResource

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

private class ItemTagProvider : PreviewParameterProvider<ItemStanding> {
  override val values =
    sequenceOf(
      ItemStanding.Price(previewPrice()),
      ItemStanding.Included,
      ItemStanding.Yours,
      ItemStanding.InUse,
      ItemStanding.OnHold,
      ItemStanding.Loading,
      ItemStanding.NotSold,
    )
}

@Preview
@Composable
private fun ItemTagPreview(
  @PreviewParameter(ItemTagProvider::class) standing: ItemStanding,
) {
  PreviewTheme(Ground.Till, fillWindow = false) { ItemTag(standing) }
}

@LargeTextPreview
@Composable
private fun ItemTagLargeTextPreview() {
  PreviewTheme(Ground.Till, fillWindow = false) { ItemTag(ItemStanding.NotSold) }
}
