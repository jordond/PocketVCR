package com.pocketvcr.feature.membership.ui.own

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.store.sold
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.components.SalePage
import com.pocketvcr.feature.membership.ui.packCount
import com.pocketvcr.feature.membership.ui.rememberSaleDispatcher
import com.pocketvcr.feature.membership.ui.text
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.resources.own_body_fresh
import com.pocketvcr.resources.own_body_owned
import com.pocketvcr.resources.own_body_some
import com.pocketvcr.resources.own_line_card
import com.pocketvcr.resources.own_line_decks
import com.pocketvcr.resources.own_line_formats
import com.pocketvcr.resources.own_line_later
import com.pocketvcr.resources.own_line_sleeves_sounds
import com.pocketvcr.resources.own_sticker
import com.pocketvcr.resources.own_total
import com.pocketvcr.resources.pack_included
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.resources.store_member
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.resources.store_title
import com.pocketvcr.ui.components.Barcode
import com.pocketvcr.ui.components.Receipt
import com.pocketvcr.ui.components.ReceiptRule
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val MemberTagTilt = 4f
private const val StickerTilt = 12f

@Composable
internal fun OwnStoreScreen(model: OwnStoreModel = metroViewModel()) {
  val state by model.collectAsState()
  OwnStoreScreen(
    standing = state.standing,
    stocked = model.stocked,
    offer = state.offer,
    purchase = state.purchase,
    checkingHold = state.checkingHold,
    dispatcher = rememberSaleDispatcher(model, state.offer),
  )
}

/**
 * Own the Store's page: what it holds and what the customer already has of it, as a till receipt
 * with one total.
 */
@Composable
internal fun OwnStoreScreen(
  standing: Standing,
  stocked: Set<Pack>,
  offer: Offer,
  purchase: Purchase,
  checkingHold: Boolean,
  dispatcher: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
) {
  val sold = stocked.sold(*PackKind.entries.toTypedArray())
  val hasSome = standing.isMember || sold.any(standing::owns)
  SalePage(
    offer = offer,
    copy = SaleCopy.OwnTheStore,
    purchase = purchase,
    checkingHold = checkingHold,
    dispatcher = dispatcher,
    modifier = modifier,
    headerEnd = {
      if (standing.isMember) Tag(Res.string.store_member, color = Theme.colors.surface, tiltDegrees = MemberTagTilt)
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      ScreenTitle(Res.string.store_own_title)
      Text(
        text =
          when {
            standing.ownership.ownsTheStore -> stringResource(Res.string.own_body_owned)
            hasSome -> stringResource(Res.string.own_body_some)
            else -> stringResource(Res.string.own_body_fresh, sold.size)
          },
        color = Theme.colors.contentMuted,
        style = Theme.typography.body,
      )
    }
    // The sticker stands up past the receipt's top, and the receipt's shadow past its right edge.
    Box(
      Modifier
        .align(Alignment.CenterHorizontally)
        .padding(top = Theme.spacing.lg, bottom = Theme.spacing.md)
        .widthIn(max = Theme.sizes.receiptMax)
        .fillMaxWidth(),
    ) {
      Receipt(Modifier.fillMaxWidth().padding(end = Theme.elevation.md)) {
        // The head and the total are the shop's print: the title and the button say both.
        Column(
          Modifier.fillMaxWidth().clearAndSetSemantics {},
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(Res.string.hardware_brand, style = Theme.typography.cardTitle)
          Text(Res.string.store_title, color = Theme.colors.contentMuted, style = Theme.typography.caption)
        }
        ReceiptRule(Modifier.padding(vertical = Theme.spacing.sm))
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          val yours = stringResource(Res.string.store_card_yours)
          val included = stringResource(Res.string.pack_included)
          StoreLine(Res.string.own_line_card, if (standing.isMember) yours else included)
          StoreLine(Res.string.own_line_decks, packCount(stocked.sold(PackKind.Decks), standing).text())
          StoreLine(Res.string.own_line_formats, packCount(stocked.sold(PackKind.Formats), standing).text())
          StoreLine(
            Res.string.own_line_sleeves_sounds,
            packCount(stocked.sold(PackKind.Sleeves, PackKind.Sounds), standing).text(),
          )
          StoreLine(Res.string.own_line_later, included)
        }
        ReceiptRule(Modifier.padding(vertical = Theme.spacing.sm))
        // There is a total only while there is a price; otherwise the button says how the sale stands.
        if (offer is Offer.Buy) {
          FlowRow(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(Res.string.own_total, style = Theme.typography.button)
            Text(offer.price.formatted, style = Theme.typography.button)
          }
        }
        Barcode(Modifier.align(Alignment.CenterHorizontally).padding(top = Theme.spacing.sm))
      }
      Sticker(
        text = stringResource(Res.string.own_sticker),
        color = Theme.colors.primary,
        modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.md, y = -Theme.spacing.xl),
        tiltDegrees = StickerTilt,
        elevation = Theme.elevation.sm,
      )
    }
  }
}

/** One line of the receipt: what is in the store, and what the customer has of it. */
@Composable
private fun StoreLine(
  name: StringResource,
  note: String,
) {
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(name, modifier = Modifier.weight(1f), style = Theme.typography.body)
    Text(note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

private class OwnStoreBoard(
  val standing: Standing = Standing(),
  val offer: Offer = Offer.Buy(DisplayPrice("USD 14.99")),
)

/** The two boards, fresh and with some of it owned, and the page once the store is owned. */
private class OwnStoreBoardProvider : PreviewParameterProvider<OwnStoreBoard> {
  override val values =
    sequenceOf(
      OwnStoreBoard(),
      OwnStoreBoard(
        Standing(
          hasCard = true,
          memberSince = LocalDate(2026, 11, 14),
          ownership = Ownership(packs = setOf(Pack.Combo)),
        ),
      ),
      OwnStoreBoard(
        Standing(memberSince = LocalDate(2026, 11, 14), ownership = Ownership(ownsTheStore = true)),
        Offer.Owned,
      ),
      OwnStoreBoard(Standing(holds = setOf(StoreItem.OwnTheStore)), Offer.OnHold),
    )
}

@Preview
@Composable
private fun OwnStoreScreenPreview(
  @PreviewParameter(OwnStoreBoardProvider::class) board: OwnStoreBoard,
) {
  Theme {
    OwnStoreScreen(
      standing = board.standing,
      stocked = Pack.entries.toSet(),
      offer = board.offer,
      purchase = Purchase.Idle,
      checkingHold = false,
      dispatcher = {},
    )
  }
}
