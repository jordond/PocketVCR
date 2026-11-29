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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.sold
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.BuyingBackHandler
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.components.SalePage
import com.pocketvcr.feature.membership.ui.packCount
import com.pocketvcr.feature.membership.ui.previewMember
import com.pocketvcr.feature.membership.ui.previewOwner
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.feature.membership.ui.previewSomePacks
import com.pocketvcr.feature.membership.ui.text
import com.pocketvcr.navigation.AppNavigator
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
import com.pocketvcr.ui.store.ReceiptBarcode
import com.pocketvcr.ui.store.ReceiptRule
import com.pocketvcr.ui.store.TillReceipt
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val MemberTagTilt = 4f
private const val StickerTilt = 12f

@Composable
internal fun OwnStoreScreen(
  navigator: AppNavigator,
  model: OwnStoreModel = metroViewModel(),
) {
  val state by model.collectAsState()
  HandleEvents(model) { event ->
    when (event) {
      OwnStoreModel.Event.Bought -> navigator.toJoined(StoreItem.OwnTheStore)
    }
  }
  BuyingBackHandler(state.offer)
  val buying = state.offer == ItemOffer.Buying
  val dispatcher =
    rememberDispatcher<SaleAction> { action ->
      when (action) {
        SaleAction.Back -> if (!buying) navigator.back()
        SaleAction.RetryPrice -> model.loadPrices()
        SaleAction.Buy -> model.buy()
        SaleAction.CheckHold -> model.checkHold()
        SaleAction.DismissNotice -> model.dismissNotice()
        SaleAction.BuyAgain -> model.buyAgain()
      }
    }
  OwnStoreScreen(
    standing = state.standing,
    stocked = state.stocked,
    offer = state.offer,
    purchase = state.sale.purchase,
    checkingHold = state.sale.checkingHold,
    dispatcher = dispatcher,
  )
}

@Composable
internal fun OwnStoreScreen(
  standing: Standing,
  stocked: Set<Pack>,
  offer: ItemOffer,
  purchase: PurchaseState,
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
      TillReceipt(Modifier.fillMaxWidth().padding(end = Theme.elevation.md)) {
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
        // A total only while there is a price. Otherwise the button says how the sale stands.
        if (offer is ItemOffer.Buy) {
          FlowRow(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(Res.string.own_total, style = Theme.typography.button)
            Text(offer.price.formatted, style = Theme.typography.button)
          }
        }
        ReceiptBarcode(Modifier.align(Alignment.CenterHorizontally).padding(top = Theme.spacing.sm))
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

private class PreviewOwnStoreScreen(
  val standing: Standing = Standing(),
  val offer: ItemOffer = ItemOffer.Buy(previewPrice(StoreItem.OwnTheStore)),
)

private class OwnStoreScreenProvider : PreviewParameterProvider<PreviewOwnStoreScreen> {
  override val values =
    sequenceOf(
      PreviewOwnStoreScreen(),
      PreviewOwnStoreScreen(previewMember(previewSomePacks())),
      PreviewOwnStoreScreen(offer = ItemOffer.Loading),
      PreviewOwnStoreScreen(offer = ItemOffer.Offline),
      PreviewOwnStoreScreen(previewOwner(), ItemOffer.Owned),
      PreviewOwnStoreScreen(Standing(holds = setOf(StoreItem.OwnTheStore)), ItemOffer.OnHold),
    )
}

@Composable
private fun OwnStoreScreenOf(page: PreviewOwnStoreScreen) {
  PreviewTheme(Ground.Till) {
    OwnStoreScreen(
      standing = page.standing,
      stocked = Pack.entries.toSet(),
      offer = page.offer,
      purchase = PurchaseState.Idle,
      checkingHold = false,
      dispatcher = {},
    )
  }
}

@WindowPreviews
@Composable
private fun OwnStoreScreenPreview(
  @PreviewParameter(OwnStoreScreenProvider::class) page: PreviewOwnStoreScreen,
) {
  OwnStoreScreenOf(page)
}

@LargeTextPreview
@Composable
private fun OwnStoreScreenLargeTextPreview() {
  OwnStoreScreenOf(PreviewOwnStoreScreen(previewMember(previewSomePacks())))
}
