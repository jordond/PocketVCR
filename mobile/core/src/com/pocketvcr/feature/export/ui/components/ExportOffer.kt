package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.feature.export.ui.CopyOffer
import com.pocketvcr.feature.membership.ui.components.StoreTargetArt
import com.pocketvcr.feature.membership.ui.components.artWidth
import com.pocketvcr.feature.membership.ui.components.storeLine
import com.pocketvcr.feature.membership.ui.components.storeName
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_offer_card_line
import com.pocketvcr.resources.export_offer_card_title
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.StoreRow
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/**
 * The offer under the save buttons: a store row on the highlight, with the ground's outline and
 * shadow. The card speaks to the copy just made, so it has its own words; any other target is
 * named as the store names it.
 */
@Composable
internal fun CopyOfferRow(
  offer: CopyOffer,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val target = offer.target
  // The card speaks to the copy just made, in its own words.
  val card = target == StoreTarget.Card
  StoreRow(
    name = stringResource(if (card) Res.string.export_offer_card_title else target.storeName),
    line = stringResource(if (card) Res.string.export_offer_card_line else target.storeLine(offer.member)),
    onClick = onClick,
    // The shadow hangs past the row's end, so the row leaves it room.
    modifier = modifier.fillMaxWidth().padding(end = Theme.elevation.md),
    thumbnailWidth = target.artWidth,
    color = Theme.colors.highlight,
    tag = offer.price?.let { price -> { PriceTag(price.formatted, color = Theme.colors.surface) } },
  ) {
    StoreTargetArt(target)
  }
}
